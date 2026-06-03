package plus.gaga.middleware.sdk.service.impl;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import plus.gaga.middleware.sdk.analyzer.HierarchicalAnalyzer;
import plus.gaga.middleware.sdk.analyzer.model.ChangeSummary;
import plus.gaga.middleware.sdk.analyzer.model.CodeAnalysisResult;
import plus.gaga.middleware.sdk.analyzer.model.ReviewSuggestion;
import plus.gaga.middleware.sdk.analyzer.model.RiskItem;
import plus.gaga.middleware.sdk.domain.context.ContextCollector;
import plus.gaga.middleware.sdk.domain.context.FileContext;
import plus.gaga.middleware.sdk.domain.github.GitHubApiClient;
import plus.gaga.middleware.sdk.service.ReviewRecordService;
import plus.gaga.middleware.sdk.service.ReviewService;
import plus.gaga.middleware.sdk.service.ReviewTaskManager;
import plus.gaga.middleware.sdk.utils.DistributedLockUtil;

import javax.annotation.PostConstruct;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class ReviewServiceImpl implements ReviewService {

    private static final String LOG_REPO_URL = "https://github.com/Qiao0019/openAI-code-review-log.git";
    private static final String INDEX_FILE = "review-index.json";

    private final ReviewTaskManager taskManager;
    private final Map<String, String> reviewHistoryMap = new ConcurrentHashMap<>();

    @Autowired
    private ReviewRecordService reviewRecordService;

    @Autowired
    private DistributedLockUtil distributedLockUtil;

    @Value("${review.zhipu-api-key:}")
    private String zhipuApiKey;

    @Value("${review.code-token:}")
    private String codeToken;

    public ReviewServiceImpl(ReviewTaskManager taskManager) {
        this.taskManager = taskManager;
    }

    /**
     * 服务启动时从日志仓库加载审查索引
     */
    @PostConstruct
    public void init() {
        loadIndexFromRepo();
        // 注册回调：任务完成后自动更新索引
        taskManager.setOnTaskComplete(this::saveIndexToRepo);
    }

    @Override
    public String startReview(String repoUrl, int prNumber) {
        // 解析仓库地址
        String[] parts = parseRepoUrl(repoUrl);
        String owner = parts[0];
        String repo = parts[1];

        // 创建分析组件
        GitHubApiClient gitHubClient = new GitHubApiClient(codeToken);
        ContextCollector contextCollector = new ContextCollector(gitHubClient, owner, repo, prNumber);
        HierarchicalAnalyzer analyzer = new HierarchicalAnalyzer(zhipuApiKey);

        // 提交任务
        String taskId = taskManager.submitTask(owner, repo, prNumber, contextCollector, analyzer);

        // 保存审查记录到内存
        String historyKey = buildHistoryKey(repoUrl, prNumber);
        reviewHistoryMap.put(historyKey, taskId);

        // 保存审查记录到数据库
        try {
            String prTitle = owner + "/" + repo + " PR #" + prNumber;
            reviewRecordService.saveRecord(repoUrl, prNumber, prTitle, taskId);
        } catch (Exception e) {
            System.out.println("保存审查记录到数据库失败: " + e.getMessage());
        }

        // 异步保存索引到日志仓库
        new Thread(this::saveIndexToRepo).start();

        return taskId;
    }

    @Override
    public Map<String, Object> getReviewHistory(String repoUrl, int prNumber) {
        Map<String, Object> result = new LinkedHashMap<>();

        // 优先从数据库查询
        try {
            Map<String, Object> dbRecord = reviewRecordService.getRecord(repoUrl, prNumber);
            if (dbRecord != null && "completed".equals(dbRecord.get("status"))) {
                result.put("hasHistory", true);
                result.put("taskId", dbRecord.get("taskId"));
                return result;
            }
        } catch (Exception e) {
            System.out.println("从数据库查询历史记录失败: " + e.getMessage());
        }

        // 降级到内存查询
        String historyKey = buildHistoryKey(repoUrl, prNumber);
        String taskId = reviewHistoryMap.get(historyKey);

        if (taskId == null) {
            result.put("hasHistory", false);
            return result;
        }

        ReviewTaskManager.ReviewTask task = taskManager.getTask(taskId);
        if (task == null || task.getStatus() != ReviewTaskManager.TaskStatus.COMPLETED) {
            result.put("hasHistory", false);
            return result;
        }

        result.put("hasHistory", true);
        result.put("taskId", taskId);
        return result;
    }

    private String buildHistoryKey(String repoUrl, int prNumber) {
        return repoUrl + "#" + prNumber;
    }

    @Override
    public Map<String, Object> getReviewResult(String taskId) {
        // 优先从数据库查询已保存的结果
        try {
            Map<String, Object> dbRecord = reviewRecordService.getRecordByTaskId(taskId);
            if (dbRecord != null && "completed".equals(dbRecord.get("status")) && dbRecord.get("resultJson") != null) {
                Map<String, Object> result = JSON.parseObject((String) dbRecord.get("resultJson"), Map.class);

                // 如果数据库中没有 jsonUrl 字段，尝试从内存任务获取
                if (result.get("jsonUrl") == null) {
                    ReviewTaskManager.ReviewTask task = taskManager.getTask(taskId);
                    if (task != null) {
                        if (task.getJsonUrl() != null) {
                            result.put("jsonUrl", task.getJsonUrl());
                        }
                        if (task.getLogUrl() != null) {
                            result.put("logUrl", task.getLogUrl());
                        }

                        // 更新数据库中的结果
                        if (result.get("jsonUrl") != null || result.get("logUrl") != null) {
                            try {
                                reviewRecordService.updateResult(taskId, JSON.toJSONString(result));
                            } catch (Exception e) {
                                System.out.println("更新数据库中的 URL 失败: " + e.getMessage());
                            }
                        }
                    }
                }

                return result;
            }
        } catch (Exception e) {
            System.out.println("从数据库查询审查结果失败: " + e.getMessage());
        }

        // 从内存任务获取结果
        ReviewTaskManager.ReviewTask task = taskManager.getTask(taskId);
        if (task == null) {
            throw new RuntimeException("任务不存在: " + taskId);
        }

        if (task.getStatus() != ReviewTaskManager.TaskStatus.COMPLETED) {
            throw new RuntimeException("任务未完成，当前状态: " + task.getStatus());
        }

        HierarchicalAnalyzer.LayeredAnalysisResult result = task.getResult();
        if (result == null) {
            throw new RuntimeException("任务结果为空");
        }

        Map<String, Object> frontendResult = convertToFrontendFormat(result, task.getContext());

        // 添加日志 URL
        if (task.getLogUrl() != null) {
            frontendResult.put("logUrl", task.getLogUrl());
        }
        if (task.getJsonUrl() != null) {
            frontendResult.put("jsonUrl", task.getJsonUrl());
        }

        // 保存结果到数据库
        try {
            reviewRecordService.updateResult(taskId, JSON.toJSONString(frontendResult));
        } catch (Exception e) {
            System.out.println("保存审查结果到数据库失败: " + e.getMessage());
        }

        return frontendResult;
    }

    /**
     * 将 LayeredAnalysisResult 转换为前端期望的格式
     */
    private Map<String, Object> convertToFrontendFormat(HierarchicalAnalyzer.LayeredAnalysisResult result, ContextCollector.FullContext context) {
        Map<String, Object> frontendResult = new LinkedHashMap<>();

        // 获取全局分析结果
        CodeAnalysisResult globalResult = result.getGlobalResult();

        // 1. 构建 summary
        Map<String, Object> summary = buildSummary(result, context);
        frontendResult.put("summary", summary);

        // 2. 构建 risks
        List<Map<String, Object>> risks = buildRisks(result);
        frontendResult.put("risks", risks);

        // 3. 构建 suggestions
        List<Map<String, Object>> suggestions = buildSuggestions(result);
        frontendResult.put("suggestions", suggestions);

        return frontendResult;
    }

    /**
     * 构建变更总结
     */
    private Map<String, Object> buildSummary(HierarchicalAnalyzer.LayeredAnalysisResult result, ContextCollector.FullContext context) {
        Map<String, Object> summary = new LinkedHashMap<>();
        CodeAnalysisResult globalResult = result.getGlobalResult();

        // PR 基本信息
        Map<String, Object> prInfo = new LinkedHashMap<>();
        if (globalResult != null) {
            prInfo.put("title", globalResult.getPrTitle());
            prInfo.put("author", globalResult.getPrAuthor());
            prInfo.put("url", globalResult.getPrUrl());
        }

        // 从 context 中获取 PR 创建时间
        if (context != null && context.getPrInfo() != null) {
            prInfo.put("createdAt", context.getPrInfo().getCreatedAt());
            prInfo.put("number", context.getPrInfo().getNumber());
        }

        // 从 context 中计算统计数据
        int filesChanged = 0;
        int additions = 0;
        int deletions = 0;

        if (context != null && context.getFileContexts() != null) {
            filesChanged = context.getFileContexts().size();
            for (FileContext fc : context.getFileContexts()) {
                additions += fc.getAdditions();
                deletions += fc.getDeletions();
            }
        } else if (result.getFileResults() != null) {
            filesChanged = result.getFileResults().size();
        }

        prInfo.put("filesChanged", filesChanged);
        prInfo.put("additions", additions);
        prInfo.put("deletions", deletions);

        summary.put("prInfo", prInfo);

        // 变更摘要文本
        StringBuilder summaryText = new StringBuilder();
        if (globalResult != null && globalResult.getChangeSummary() != null) {
            ChangeSummary cs = globalResult.getChangeSummary();
            if (cs.getSummary() != null) {
                summaryText.append("## 变更总结\n\n").append(cs.getSummary()).append("\n\n");
            }
            if (cs.getPurpose() != null) {
                summaryText.append("### 变更目的\n\n").append(cs.getPurpose()).append("\n\n");
            }
            if (cs.getImpact() != null) {
                summaryText.append("### 影响范围\n\n").append(cs.getImpact()).append("\n\n");
            }
            if (cs.getChangeType() != null) {
                summaryText.append("### 变更类型\n\n`").append(cs.getChangeType()).append("`\n\n");
            }
        }
        summary.put("summary", summaryText.toString());

        // 文件变更列表
        List<Map<String, Object>> fileChanges = new ArrayList<>();
        if (globalResult != null && globalResult.getChangeSummary() != null
                && globalResult.getChangeSummary().getFileChanges() != null) {
            for (ChangeSummary.FileChange fc : globalResult.getChangeSummary().getFileChanges()) {
                Map<String, Object> file = new LinkedHashMap<>();
                file.put("path", fc.getFilename());
                file.put("module", fc.getModule());
                file.put("description", fc.getDescription());
                file.put("status", "modified");
                fileChanges.add(file);
            }
        }
        summary.put("fileChanges", fileChanges);

        return summary;
    }

    /**
     * 构建风险列表
     */
    private List<Map<String, Object>> buildRisks(HierarchicalAnalyzer.LayeredAnalysisResult result) {
        List<Map<String, Object>> risks = new ArrayList<>();

        // 收集所有风险项
        List<RiskItem> allRisks = new ArrayList<>();

        // 全局风险
        if (result.getGlobalResult() != null && result.getGlobalResult().getRisks() != null) {
            allRisks.addAll(result.getGlobalResult().getRisks());
        }

        // 文件级别风险
        if (result.getFileResults() != null) {
            for (HierarchicalAnalyzer.FileAnalysisResult far : result.getFileResults()) {
                if (far.getResult() != null && far.getResult().getRisks() != null) {
                    allRisks.addAll(far.getResult().getRisks());
                }
            }
        }

        // 模块级别风险
        if (result.getModuleResults() != null) {
            for (HierarchicalAnalyzer.ModuleAnalysisResult mar : result.getModuleResults()) {
                if (mar.getResult() != null && mar.getResult().getRisks() != null) {
                    allRisks.addAll(mar.getResult().getRisks());
                }
            }
        }

        // 转换为前端格式
        for (RiskItem risk : allRisks) {
            Map<String, Object> riskMap = new LinkedHashMap<>();
            riskMap.put("level", risk.getLevel());
            riskMap.put("title", risk.getType());
            riskMap.put("description", risk.getDescription());
            riskMap.put("location", buildLocation(risk.getFilename(), risk.getModule(), risk.getLocation()));
            riskMap.put("impact", risk.getModule());
            riskMap.put("suggestion", risk.getSuggestion());
            risks.add(riskMap);
        }

        return risks;
    }

    /**
     * 构建建议列表
     */
    private List<Map<String, Object>> buildSuggestions(HierarchicalAnalyzer.LayeredAnalysisResult result) {
        List<Map<String, Object>> suggestions = new ArrayList<>();

        // 收集所有建议
        List<ReviewSuggestion> allSuggestions = new ArrayList<>();

        // 全局建议
        if (result.getGlobalResult() != null && result.getGlobalResult().getSuggestions() != null) {
            allSuggestions.addAll(result.getGlobalResult().getSuggestions());
        }

        // 文件级别建议
        if (result.getFileResults() != null) {
            for (HierarchicalAnalyzer.FileAnalysisResult far : result.getFileResults()) {
                if (far.getResult() != null && far.getResult().getSuggestions() != null) {
                    allSuggestions.addAll(far.getResult().getSuggestions());
                }
            }
        }

        // 模块级别建议
        if (result.getModuleResults() != null) {
            for (HierarchicalAnalyzer.ModuleAnalysisResult mar : result.getModuleResults()) {
                if (mar.getResult() != null && mar.getResult().getSuggestions() != null) {
                    allSuggestions.addAll(mar.getResult().getSuggestions());
                }
            }
        }

        // 转换为前端格式
        for (ReviewSuggestion suggestion : allSuggestions) {
            Map<String, Object> suggestionMap = new LinkedHashMap<>();
            suggestionMap.put("priority", suggestion.getPriority());
            suggestionMap.put("category", suggestion.getCategory());
            suggestionMap.put("title", suggestion.getCategory());
            suggestionMap.put("description", suggestion.getContent());
            suggestionMap.put("file", suggestion.getFilename());
            suggestionMap.put("location", buildLocation(suggestion.getFilename(), suggestion.getModule(), suggestion.getLocation()));
            suggestionMap.put("suggestion", suggestion.getContent());
            suggestions.add(suggestionMap);
        }

        return suggestions;
    }

    /**
     * 构建位置信息
     */
    private String buildLocation(String filename, String module, String location) {
        StringBuilder sb = new StringBuilder();
        if (filename != null && !filename.isEmpty()) {
            sb.append(filename);
        }
        if (module != null && !module.isEmpty()) {
            if (sb.length() > 0) sb.append(" > ");
            sb.append(module);
        }
        if (location != null && !location.isEmpty()) {
            if (sb.length() > 0) sb.append(" - ");
            sb.append(location);
        }
        return sb.toString();
    }

    /**
     * 解析仓库 URL，返回 [owner, repo]
     */
    private String[] parseRepoUrl(String repoUrl) {
        if (repoUrl == null || repoUrl.isEmpty()) {
            throw new IllegalArgumentException("仓库地址不能为空");
        }
        // 支持多种格式
        String url = repoUrl.replace(".git", "").trim();
        String[] parts = url.split("/");
        if (parts.length < 2) {
            throw new IllegalArgumentException("无效的 GitHub 仓库地址: " + repoUrl);
        }
        return new String[]{parts[parts.length - 2], parts[parts.length - 1]};
    }

    /**
     * 从日志仓库加载审查索引（通过 GitHub API）
     */
    private void loadIndexFromRepo() {
        try {
            GitHubApiClient client = new GitHubApiClient(codeToken);
            String content = client.getFileContent("Qiao0019", "openAI-code-review-log", INDEX_FILE);

            if (content != null && !content.isEmpty()) {
                JSONArray array = JSON.parseArray(content);
                for (int i = 0; i < array.size(); i++) {
                    JSONObject obj = array.getJSONObject(i);
                    String key = buildHistoryKey(obj.getString("repoUrl"), obj.getIntValue("prNumber"));
                    reviewHistoryMap.put(key, obj.getString("taskId"));
                }
                System.out.println("已加载 " + reviewHistoryMap.size() + " 条审查记录");
            } else {
                System.out.println("审查索引文件不存在，将创建新索引");
            }
        } catch (Exception e) {
            System.out.println("加载审查索引失败: " + e.getMessage());
        }
    }

    /**
     * 从日志仓库获取历史记录（用于前端查询）
     */
    public Map<String, Object> getHistoryFromLog(String repoUrl, int prNumber) {
        Map<String, Object> result = new LinkedHashMap<>();

        try {
            GitHubApiClient client = new GitHubApiClient(codeToken);
            String content = client.getFileContent("Qiao0019", "openAI-code-review-log", INDEX_FILE);

            if (content != null && !content.isEmpty()) {
                JSONArray array = JSON.parseArray(content);
                for (int i = 0; i < array.size(); i++) {
                    JSONObject obj = array.getJSONObject(i);
                    if (repoUrl.equals(obj.getString("repoUrl")) && prNumber == obj.getIntValue("prNumber")) {
                        result.put("hasHistory", true);
                        result.put("taskId", obj.getString("taskId"));
                        result.put("jsonUrl", obj.getString("jsonUrl"));
                        result.put("logUrl", obj.getString("logUrl"));
                        return result;
                    }
                }
            }
        } catch (Exception e) {
            System.out.println("从日志仓库查询历史记录失败: " + e.getMessage());
        }

        result.put("hasHistory", false);
        return result;
    }

    @Override
    public void recordReviewTask(String repoUrl, int prNumber, String taskId) {
        // 保存审查记录到内存
        String historyKey = buildHistoryKey(repoUrl, prNumber);
        reviewHistoryMap.put(historyKey, taskId);
        System.out.println("Webhook 记录审查任务 - repoUrl: " + repoUrl + ", prNumber: " + prNumber + ", taskId: " + taskId);

        // 保存审查记录到数据库
        try {
            String[] parts = parseRepoUrl(repoUrl);
            String owner = parts[0];
            String repo = parts[1];
            String prTitle = owner + "/" + repo + " PR #" + prNumber;
            reviewRecordService.saveRecord(repoUrl, prNumber, prTitle, taskId);
            System.out.println("Webhook 审查记录已保存到数据库");
        } catch (Exception e) {
            System.out.println("Webhook 保存审查记录到数据库失败: " + e.getMessage());
        }

        // 索引更新由任务完成后的 onTaskComplete 回调负责，此处不调用
        // 因为此时 logUrl/jsonUrl 还没有值，写入的索引记录不完整
    }

    /**
     * 保存审查索引到日志仓库（通过 GitHub API）
     */
    private void saveIndexToRepo() {
        distributedLockUtil.executeWithLock("review-index-lock", () -> {
            try {
                // 构建索引数据
                JSONArray array = new JSONArray();
                for (Map.Entry<String, String> entry : reviewHistoryMap.entrySet()) {
                    String[] parts = entry.getKey().split("#");
                    if (parts.length == 2) {
                        JSONObject obj = new JSONObject();
                        obj.put("repoUrl", parts[0]);
                        obj.put("prNumber", Integer.parseInt(parts[1]));
                        obj.put("taskId", entry.getValue());

                        // 保存 logUrl 和 jsonUrl
                        String logUrl = taskManager.getLogUrl(entry.getValue());
                        String jsonUrl = taskManager.getJsonUrl(entry.getValue());
                        System.out.println("索引更新 - taskId: " + entry.getValue() + ", logUrl: " + logUrl + ", jsonUrl: " + jsonUrl);

                        if (logUrl != null) {
                            obj.put("logUrl", logUrl);
                        }
                        if (jsonUrl != null) {
                            obj.put("jsonUrl", jsonUrl);
                        }

                        array.add(obj);
                    }
                }

                GitHubApiClient client = new GitHubApiClient(codeToken);
                client.createOrUpdateFile(
                        "Qiao0019", "openAI-code-review-log", INDEX_FILE,
                        array.toJSONString(),
                        "Update review index"
                );

                System.out.println("审查索引已保存到日志仓库，共 " + array.size() + " 条记录");
            } catch (Exception e) {
                System.out.println("保存审查索引失败: " + e.getMessage());
            }
        });
    }

    /**
     * 读取文件内容
     */
    private String readFileContent(File file) throws IOException {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
        }
        return sb.toString();
    }

    /**
     * 删除目录
     */
    private void deleteDirectory(File dir) {
        if (dir.isDirectory()) {
            File[] children = dir.listFiles();
            if (children != null) {
                for (File child : children) {
                    deleteDirectory(child);
                }
            }
        }
        dir.delete();
    }
}
