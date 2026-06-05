package plus.gaga.middleware.sdk.service.impl;

import com.alibaba.fastjson2.JSON;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import plus.gaga.middleware.sdk.OpenAiCodeReview;
import plus.gaga.middleware.sdk.analyzer.HierarchicalAnalyzer;
import plus.gaga.middleware.sdk.analyzer.model.ReviewSuggestion;
import plus.gaga.middleware.sdk.analyzer.model.RiskItem;
import plus.gaga.middleware.sdk.domain.context.ContextCollector;
import plus.gaga.middleware.sdk.domain.context.FileContext;
import plus.gaga.middleware.sdk.domain.model.Message;
import plus.gaga.middleware.sdk.service.ReviewRecordService;
import plus.gaga.middleware.sdk.service.ReviewTaskManager;
import plus.gaga.middleware.sdk.service.WeChatConfigService;
import plus.gaga.middleware.sdk.utils.WXAccessTokenUtils;

import javax.annotation.PreDestroy;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;

@Service
public class ReviewTaskManagerImpl implements ReviewTaskManager {

    private final ExecutorService executor;
    private final Map<String, ReviewTask> taskMap;
    private final Map<String, String> logUrlMap; // taskId -> logUrl
    private final Map<String, String> jsonUrlMap; // taskId -> jsonUrl
    private final String codeToken;
    private Runnable onTaskComplete;

    @Autowired
    private ReviewRecordService reviewRecordService;

    @Autowired
    private WeChatConfigService weChatConfigService;

    public ReviewTaskManagerImpl(@Value("${review.code-token:}") String codeToken) {
        this.executor = Executors.newFixedThreadPool(3);
        this.taskMap = new ConcurrentHashMap<>();
        this.logUrlMap = new ConcurrentHashMap<>();
        this.jsonUrlMap = new ConcurrentHashMap<>();
        this.codeToken = codeToken;
    }

    @Override
    public String getLogUrl(String taskId) {
        return logUrlMap.get(taskId);
    }

    @Override
    public String getJsonUrl(String taskId) {
        return jsonUrlMap.get(taskId);
    }

    @Override
    public void setOnTaskComplete(Runnable callback) {
        this.onTaskComplete = callback;
    }

    @Override
    public String submitTask(String repoOwner, String repoName, int prNumber,
                             ContextCollector contextCollector,
                             HierarchicalAnalyzer analyzer) {
        String taskId = generateTaskId(repoOwner, repoName, prNumber);
        ReviewTask task = new ReviewTask(taskId, repoOwner, repoName, prNumber);
        task.setStatus(TaskStatus.PENDING);
        taskMap.put(taskId, task);

        executor.submit(() -> {
            try {
                task.setStatus(TaskStatus.RUNNING);
                task.setStartTime(System.currentTimeMillis());

                // 更新数据库状态
                try {
                    reviewRecordService.updateStatus(taskId, "running");
                } catch (Exception e) {
                    System.err.println("更新数据库状态失败: " + e.getMessage());
                }

                // 收集上下文
                ContextCollector.FullContext context = contextCollector.collect();

                // 执行分析
                HierarchicalAnalyzer.LayeredAnalysisResult result = analyzer.analyzeSmart(context);

                task.setContext(context);
                task.setResult(result);

                // 写入日志
                String logUrl = null;
                try {
                    String markdown = result.toMarkdown();
                    String jsonData = convertToJson(taskId, repoOwner, repoName, prNumber, result, context);

                    if (jsonData != null && !jsonData.isEmpty()) {
                        System.out.println("JSON 数据生成成功，长度: " + jsonData.length());
                    } else {
                        System.err.println("警告：JSON 数据生成失败或为空");
                    }

                    logUrl = OpenAiCodeReview.writeLogWithJson(codeToken, markdown, jsonData);
                    String jsonUrl = logUrl != null ? logUrl.replace(".md", ".json") : null;

                    task.setLogUrl(logUrl);
                    task.setJsonUrl(jsonUrl);
                    logUrlMap.put(taskId, logUrl);
                    jsonUrlMap.put(taskId, jsonUrl);
                    System.out.println("日志已保存: " + logUrl);
                    System.out.println("JSON 文件 URL: " + jsonUrl);

                    // 触发回调，更新 review-index.json
                    if (onTaskComplete != null) {
                        try {
                            onTaskComplete.run();
                        } catch (Exception ex) {
                            System.err.println("任务完成回调失败: " + ex.getMessage());
                        }
                    }
                } catch (Exception e) {
                    System.err.println("写入日志失败: " + e.getMessage());
                    e.printStackTrace();
                }

                // 所有操作完成后，再设置任务状态为 COMPLETED
                task.setStatus(TaskStatus.COMPLETED);
                task.setEndTime(System.currentTimeMillis());

                // 更新数据库状态
                try {
                    reviewRecordService.updateStatus(taskId, "completed");
                } catch (Exception e) {
                    System.err.println("更新数据库状态失败: " + e.getMessage());
                }

                // 推送微信通知
                if (logUrl != null) {
                    try {
                        String projectName = repoOwner + "/" + repoName;
                        pushMessage(projectName, logUrl);
                        System.out.println("微信通知已发送");
                    } catch (Exception e) {
                        System.err.println("微信通知发送失败: " + e.getMessage());
                    }
                }

            } catch (Exception e) {
                task.setStatus(TaskStatus.FAILED);
                task.setErrorMessage(e.getMessage());
                task.setEndTime(System.currentTimeMillis());

                // 更新数据库状态
                try {
                    reviewRecordService.updateStatus(taskId, "failed");
                } catch (Exception ex) {
                    System.err.println("更新数据库状态失败: " + ex.getMessage());
                }
            }
        });

        return taskId;
    }

    @Override
    public ReviewTask getTask(String taskId) {
        return taskMap.get(taskId);
    }

    @Override
    public Map<String, ReviewTask> getAllTasks() {
        return taskMap;
    }

    @PreDestroy
    @Override
    public void shutdown() {
        executor.shutdown();
    }

    /**
     * 推送微信模板消息通知
     */
    private void pushMessage(String projectName, String logUrl) {
        String accessToken = WXAccessTokenUtils.getAccessToken(weChatConfigService.getAppId(), weChatConfigService.getSecret());
        if (accessToken == null) {
            System.err.println("获取微信 access_token 失败，跳过推送");
            return;
        }

        Message message = new Message();
        message.setTouser(weChatConfigService.getToUser());
        message.setTemplate_id(weChatConfigService.getTemplateId());
        message.put("project", projectName);
        message.put("review", logUrl);
        message.setUrl(logUrl);

        String url = String.format("https://api.weixin.qq.com/cgi-bin/message/template/send?access_token=%s", accessToken);
        try {
            URL requestUrl = new URL(url);
            HttpURLConnection conn = (HttpURLConnection) requestUrl.openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json; utf-8");
            conn.setRequestProperty("Accept", "application/json");
            conn.setDoOutput(true);

            try (OutputStream os = conn.getOutputStream()) {
                byte[] input = JSON.toJSONString(message).getBytes(StandardCharsets.UTF_8);
                os.write(input, 0, input.length);
            }

            try (Scanner scanner = new Scanner(conn.getInputStream(), StandardCharsets.UTF_8.name())) {
                String response = scanner.useDelimiter("\\A").next();
                System.out.println("微信推送响应: " + response);
            }
        } catch (Exception e) {
            System.err.println("微信推送请求失败: " + e.getMessage());
        }
    }

    private String generateTaskId(String owner, String repo, int prNumber) {
        return owner + "/" + repo + "/pr/" + prNumber + "/" + System.currentTimeMillis();
    }

    /**
     * 将审查结果转换为 JSON 格式
     */
    private String convertToJson(String taskId, String repoOwner, String repoName, int prNumber,
                                  HierarchicalAnalyzer.LayeredAnalysisResult result,
                                  ContextCollector.FullContext context) {
        try {
            Map<String, Object> json = new LinkedHashMap<>();
            json.put("taskId", taskId);
            json.put("repoUrl", "https://github.com/" + repoOwner + "/" + repoName);
            json.put("prNumber", prNumber);
            json.put("createdAt", new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'").format(new Date()));

            // 构建 summary
            Map<String, Object> summary = new LinkedHashMap<>();
            Map<String, Object> prInfo = new LinkedHashMap<>();
            prInfo.put("title", repoOwner + "/" + repoName + " PR #" + prNumber);
            prInfo.put("author", repoOwner);

            // 从 context 获取统计信息
            if (context != null && context.getFileContexts() != null) {
                int filesChanged = context.getFileContexts().size();
                int additions = 0;
                int deletions = 0;
                for (FileContext fc : context.getFileContexts()) {
                    additions += fc.getAdditions();
                    deletions += fc.getDeletions();
                }
                prInfo.put("filesChanged", filesChanged);
                prInfo.put("additions", additions);
                prInfo.put("deletions", deletions);
            }

            summary.put("prInfo", prInfo);

            // 从 globalResult 获取变更总结
            if (result.getGlobalResult() != null && result.getGlobalResult().getChangeSummary() != null) {
                summary.put("summary", result.getGlobalResult().getChangeSummary().getSummary());
            }

            json.put("summary", summary);

            // 构建 risks
            List<Map<String, Object>> risks = new ArrayList<>();
            if (result.getGlobalResult() != null && result.getGlobalResult().getRisks() != null) {
                for (RiskItem risk : result.getGlobalResult().getRisks()) {
                    Map<String, Object> riskMap = new LinkedHashMap<>();
                    riskMap.put("level", risk.getLevel());
                    riskMap.put("title", risk.getType());
                    riskMap.put("description", risk.getDescription());
                    riskMap.put("location", risk.getFilename());
                    riskMap.put("suggestion", risk.getSuggestion());
                    risks.add(riskMap);
                }
            }
            json.put("risks", risks);

            // 构建 suggestions
            List<Map<String, Object>> suggestions = new ArrayList<>();
            if (result.getGlobalResult() != null && result.getGlobalResult().getSuggestions() != null) {
                for (ReviewSuggestion suggestion : result.getGlobalResult().getSuggestions()) {
                    Map<String, Object> suggestionMap = new LinkedHashMap<>();
                    suggestionMap.put("priority", suggestion.getPriority());
                    suggestionMap.put("category", suggestion.getCategory());
                    suggestionMap.put("title", suggestion.getCategory());
                    suggestionMap.put("description", suggestion.getContent());
                    suggestionMap.put("file", suggestion.getFilename());
                    suggestionMap.put("suggestion", suggestion.getContent());
                    suggestions.add(suggestionMap);
                }
            }
            json.put("suggestions", suggestions);

            return JSON.toJSONString(json);
        } catch (Exception e) {
            System.err.println("转换 JSON 失败: " + e.getMessage());
            return null;
        }
    }
}
