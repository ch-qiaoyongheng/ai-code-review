package plus.gaga.middleware.sdk.server;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import plus.gaga.middleware.sdk.analyzer.HierarchicalAnalyzer;
import plus.gaga.middleware.sdk.context.ContextCollector;
import plus.gaga.middleware.sdk.github.GitHubApiClient;

import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.BufferedReader;
import java.io.IOException;

/**
 * GitHub Webhook 处理器
 */
public class WebhookHandler extends HttpServlet {

    private final ReviewTaskManager taskManager;
    private final String zhipuApiKey;
    private final String codeToken;

    public WebhookHandler(ReviewTaskManager taskManager, String zhipuApiKey, String codeToken) {
        this.taskManager = taskManager;
        this.zhipuApiKey = zhipuApiKey;
        this.codeToken = codeToken;
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        // 读取请求体
        String body = readRequestBody(request);
        String eventType = request.getHeader("X-GitHub-Event");

        System.out.println("收到 Webhook 事件: " + eventType);

        response.setContentType("application/json;charset=UTF-8");

        try {
            // 处理 pull_request 事件
            if ("pull_request".equals(eventType)) {
                handlePullRequestEvent(body, response);
            } else {
                response.setStatus(HttpServletResponse.SC_OK);
                response.getWriter().write("{\"message\":\"Event type not handled: " + eventType + "\"}");
            }
        } catch (Exception e) {
            System.err.println("处理 Webhook 事件失败: " + e.getMessage());
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.getWriter().write("{\"error\":\"" + e.getMessage() + "\"}");
        }
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"message\":\"Webhook endpoint is running. Use POST to send GitHub events.\"}");
    }

    /**
     * 处理 pull_request 事件
     */
    private void handlePullRequestEvent(String body, HttpServletResponse response) throws IOException {
        JSONObject json = JSON.parseObject(body);
        String action = json.getString("action");

        // 只处理 opened 和 synchronize 事件
        if (!"opened".equals(action) && !"synchronize".equals(action)) {
            response.setStatus(HttpServletResponse.SC_OK);
            response.getWriter().write("{\"message\":\"PR action not handled: " + action + "\"}");
            return;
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

        response.setStatus(HttpServletResponse.SC_ACCEPTED);
        response.getWriter().write("{\"message\":\"Review task submitted\",\"taskId\":\"" + taskId + "\"}");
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
