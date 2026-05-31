package plus.gaga.middleware.sdk.service.impl;

import com.alibaba.fastjson2.JSON;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import plus.gaga.middleware.sdk.OpenAiCodeReview;
import plus.gaga.middleware.sdk.analyzer.HierarchicalAnalyzer;
import plus.gaga.middleware.sdk.context.ContextCollector;
import plus.gaga.middleware.sdk.domain.model.Message;
import plus.gaga.middleware.sdk.service.ReviewRecordService;
import plus.gaga.middleware.sdk.service.ReviewTaskManager;
import plus.gaga.middleware.sdk.types.utils.WXAccessTokenUtils;

import javax.annotation.PreDestroy;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Scanner;
import java.util.concurrent.*;

@Service
public class ReviewTaskManagerImpl implements ReviewTaskManager {

    private final ExecutorService executor;
    private final Map<String, ReviewTask> taskMap;
    private final String codeToken;

    @Autowired(required = false)
    private ReviewRecordService reviewRecordService;

    public ReviewTaskManagerImpl(@Value("${review.code-token:}") String codeToken) {
        this.executor = Executors.newFixedThreadPool(3);
        this.taskMap = new ConcurrentHashMap<>();
        this.codeToken = codeToken;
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
                if (reviewRecordService != null) {
                    try {
                        reviewRecordService.updateStatus(taskId, "running");
                    } catch (Exception e) {
                        System.err.println("更新数据库状态失败: " + e.getMessage());
                    }
                }

                // 收集上下文
                ContextCollector.FullContext context = contextCollector.collect();

                // 执行分析
                HierarchicalAnalyzer.LayeredAnalysisResult result = analyzer.analyzeSmart(context);

                task.setContext(context);
                task.setResult(result);
                task.setStatus(TaskStatus.COMPLETED);
                task.setEndTime(System.currentTimeMillis());

                // 更新数据库状态
                if (reviewRecordService != null) {
                    try {
                        reviewRecordService.updateStatus(taskId, "completed");
                    } catch (Exception e) {
                        System.err.println("更新数据库状态失败: " + e.getMessage());
                    }
                }

                // 写入日志
                try {
                    String markdown = result.toMarkdown();
                    String logUrl = OpenAiCodeReview.writeLog(codeToken, markdown);
                    task.setLogUrl(logUrl);
                    System.out.println("日志已保存: " + logUrl);

                    // 推送微信通知
                    try {
                        String projectName = repoOwner + "/" + repoName;
                        pushMessage(projectName, logUrl);
                        System.out.println("微信通知已发送");
                    } catch (Exception e) {
                        System.err.println("微信通知发送失败: " + e.getMessage());
                    }
                } catch (Exception e) {
                    System.err.println("写入日志失败: " + e.getMessage());
                }

            } catch (Exception e) {
                task.setStatus(TaskStatus.FAILED);
                task.setErrorMessage(e.getMessage());
                task.setEndTime(System.currentTimeMillis());

                // 更新数据库状态
                if (reviewRecordService != null) {
                    try {
                        reviewRecordService.updateStatus(taskId, "failed");
                    } catch (Exception ex) {
                        System.err.println("更新数据库状态失败: " + ex.getMessage());
                    }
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
        String accessToken = WXAccessTokenUtils.getAccessToken();
        if (accessToken == null) {
            System.err.println("获取微信 access_token 失败，跳过推送");
            return;
        }

        Message message = new Message();
        message.put("project", projectName);
        message.put("review", logUrl);
        message.setUrl(logUrl);
        message.setTemplate_id("RRK7Jh1jF5iN5dlVfk-WqXQORVsbqumsQEabQhGaIws");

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
}
