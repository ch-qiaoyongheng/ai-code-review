package plus.gaga.middleware.sdk.controller;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import plus.gaga.middleware.sdk.analyzer.HierarchicalAnalyzer;
import plus.gaga.middleware.sdk.domain.context.ContextCollector;
import plus.gaga.middleware.sdk.domain.github.GitHubApiClient;
import plus.gaga.middleware.sdk.service.ReviewService;
import plus.gaga.middleware.sdk.service.ReviewTaskManager;

import javax.servlet.http.HttpServletRequest;
import java.io.BufferedReader;
import java.io.IOException;
import java.util.*;

@RestController
public class ReviewController {

    private final ReviewTaskManager taskManager;
    private final ReviewService reviewService;

    @Value("${review.zhipu-api-key:}")
    private String zhipuApiKey;

    @Value("${review.code-token:}")
    private String codeToken;

    public ReviewController(ReviewTaskManager taskManager, ReviewService reviewService) {
        this.taskManager = taskManager;
        this.reviewService = reviewService;
    }

    /**
     * GitHub Webhook 接收接口
     */
    @PostMapping("/webhook")
    public Map<String, Object> handleWebhook(HttpServletRequest request) throws IOException {
        String body = readRequestBody(request);
        String eventType = request.getHeader("X-GitHub-Event");

        System.out.println("收到 Webhook 事件: " + eventType);

        Map<String, Object> result = new HashMap<>();

        // 处理 pull_request 事件
        if ("pull_request".equals(eventType)) {
            result = handlePullRequestEvent(body);
        } else {
            result.put("message", "Event type not handled: " + eventType);
        }

        return result;
    }

    /**
     * 服务状态接口
     */
    @GetMapping("/api/status")
    public Map<String, Object> getStatus() {
        Map<String, Object> result = new HashMap<>();
        result.put("status", "running");
        result.put("tasks", taskManager.getAllTasks().size());
        return result;
    }

    /**
     * 查询所有任务
     */
    @GetMapping("/api/task")
    public Map<String, Object> getAllTasks() {
        Map<String, Object> result = new HashMap<>();
        result.put("tasks", taskManager.getAllTasks());
        return result;
    }

    /**
     * 查询指定任务
     */
    @GetMapping("/api/task/{taskId}")
    public Map<String, Object> getTask(@PathVariable String taskId) {
        Map<String, Object> result = new HashMap<>();
        ReviewTaskManager.ReviewTask task = taskManager.getTask(taskId);
        if (task == null) {
            result.put("error", "Task not found");
            return result;
        }
        result.put("task", task);
        return result;
    }

    /**
     * 查询审查任务状态
     */
    @PostMapping("/api/review/status")
    public Map<String, Object> getReviewStatus(@RequestBody Map<String, String> body) {
        String taskId = body.get("taskId");
        Map<String, Object> result = new HashMap<>();
        try {
            ReviewTaskManager.ReviewTask task = taskManager.getTask(taskId);
            if (task == null) {
                result.put("code", 404);
                result.put("message", "任务不存在");
                return result;
            }
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("taskId", task.getTaskId());
            // 添加空值检查，避免 NullPointerException
            ReviewTaskManager.TaskStatus status = task.getStatus();
            data.put("status", status != null ? status.name() : "UNKNOWN");
            data.put("startTime", task.getStartTime());
            data.put("endTime", task.getEndTime());
            data.put("duration", task.getDuration());
            if (task.getErrorMessage() != null) {
                data.put("error", task.getErrorMessage());
            }
            result.put("code", 200);
            result.put("data", data);
        } catch (Exception e) {
            result.put("code", 500);
            result.put("message", e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName());
        }
        return result;
    }

    /**
     * 查询 PR 的审查历史记录
     */
    @PostMapping("/api/review/history")
    public Map<String, Object> getReviewHistory(@RequestBody Map<String, Object> body) {
        Map<String, Object> result = new HashMap<>();
        try {
            String repoUrl = (String) body.get("repoUrl");
            int prNumber = (int) body.get("prNumber");

            Map<String, Object> history = reviewService.getReviewHistory(repoUrl, prNumber);

            result.put("code", 200);
            result.put("data", history);
        } catch (Exception e) {
            result.put("code", 500);
            result.put("message", e.getMessage());
        }
        return result;
    }

    /**
     * 提交审查任务
     */
    @PostMapping("/api/review/start")
    public Map<String, Object> startReview(@RequestBody Map<String, Object> body) {
        Map<String, Object> result = new HashMap<>();
        try {
            String repoUrl = (String) body.get("repoUrl");
            int prNumber = (int) body.get("prNumber");

            String taskId = reviewService.startReview(repoUrl, prNumber);

            result.put("code", 200);
            result.put("data", Collections.singletonMap("taskId", taskId));
        } catch (Exception e) {
            result.put("code", 500);
            result.put("message", e.getMessage());
        }
        return result;
    }

    /**
     * 获取审查结果
     */
    @PostMapping("/api/review/result")
    public Map<String, Object> getReviewResult(@RequestBody Map<String, String> body) {
        String taskId = body.get("taskId");
        Map<String, Object> result = new HashMap<>();
        try {
            Map<String, Object> reviewResult = reviewService.getReviewResult(taskId);
            result.put("code", 200);
            result.put("data", reviewResult);
        } catch (Exception e) {
            result.put("code", 500);
            result.put("message", e.getMessage());
        }
        return result;
    }

    /**
     * 从日志仓库查询历史记录
     */
    @PostMapping("/api/review/history-from-log")
    public Map<String, Object> getHistoryFromLog(@RequestBody Map<String, Object> body) {
        Map<String, Object> result = new HashMap<>();
        try {
            String repoUrl = (String) body.get("repoUrl");
            int prNumber = (int) body.get("prNumber");

            // 从日志仓库查询
            Map<String, Object> history = reviewService.getHistoryFromLog(repoUrl, prNumber);

            result.put("code", 200);
            result.put("data", history);
        } catch (Exception e) {
            result.put("code", 500);
            result.put("message", e.getMessage());
        }
        return result;
    }

    /**
     * 处理 pull_request 事件
     */
    private Map<String, Object> handlePullRequestEvent(String body) {
        JSONObject json = JSON.parseObject(body);
        String action = json.getString("action");

        Map<String, Object> result = new HashMap<>();

        // 只处理 opened 和 synchronize 事件
        if (!"opened".equals(action) && !"synchronize".equals(action)) {
            result.put("message", "PR action not handled: " + action);
            return result;
        }

        // 提取 PR 信息
        JSONObject pr = json.getJSONObject("pull_request");
        JSONObject repo = json.getJSONObject("repository");
        JSONObject ownerObj = repo.getJSONObject("owner");

        String repoOwner = ownerObj.getString("login");
        String repoName = repo.getString("name");
        int prNumber = pr.getIntValue("number");
        String prTitle = pr.getString("title");

        System.out.println("处理 PR: " + repoOwner + "/" + repoName + " #" + prNumber + " - " + prTitle);

        // 创建分析组件
        GitHubApiClient gitHubClient = new GitHubApiClient(codeToken);
        ContextCollector contextCollector = new ContextCollector(gitHubClient, repoOwner, repoName, prNumber);
        HierarchicalAnalyzer analyzer = new HierarchicalAnalyzer(zhipuApiKey);

        // 提交任务
        String taskId = taskManager.submitTask(repoOwner, repoName, prNumber, contextCollector, analyzer);

        // 记录审查任务到内存和数据库
        String repoUrl = "https://github.com/" + repoOwner + "/" + repoName;
        reviewService.recordReviewTask(repoUrl, prNumber, taskId);

        result.put("message", "Review task submitted");
        result.put("taskId", taskId);
        return result;
    }

    /**
     * 读取请求体
     */
    private String readRequestBody(HttpServletRequest request) throws IOException {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = request.getReader()) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
        }
        return sb.toString();
    }
}
