package plus.gaga.middleware.sdk.server;

import com.alibaba.fastjson2.JSON;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.servlet.ServletContextHandler;
import org.eclipse.jetty.servlet.ServletHolder;

import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * 代码审查 HTTP 服务
 * 提供 GitHub Webhook 接收和 API 接口
 */
public class ReviewServer {

    private final int port;
    private final String zhipuApiKey;
    private final String codeToken;
    private Server server;
    private ReviewTaskManager taskManager;

    public ReviewServer(int port, String zhipuApiKey, String codeToken) {
        this.port = port;
        this.zhipuApiKey = zhipuApiKey;
        this.codeToken = codeToken;
    }

    /**
     * 启动服务
     */
    public void start() throws Exception {
        server = new Server(port);

        // 创建任务管理器
        taskManager = new ReviewTaskManager(codeToken);

        // 创建 Webhook 处理器
        WebhookHandler webhookHandler = new WebhookHandler(taskManager, zhipuApiKey, codeToken);

        // 配置上下文
        ServletContextHandler context = new ServletContextHandler(ServletContextHandler.SESSIONS);
        context.setContextPath("/");

        // 注册 Webhook 处理器
        ServletHolder webhookHolder = new ServletHolder("webhook", webhookHandler);
        context.addServlet(webhookHolder, "/webhook");

        // 注册状态 API
        ServletHolder statusHolder = new ServletHolder("status", new StatusServlet(taskManager));
        context.addServlet(statusHolder, "/api/status");

        // 注册任务查询 API
        ServletHolder taskHolder = new ServletHolder("task", new TaskServlet(taskManager));
        context.addServlet(taskHolder, "/api/task/*");

        server.setHandler(context);
        server.start();

        System.out.println("========================================");
        System.out.println("  AI Code Review 服务已启动");
        System.out.println("  端口: " + port);
        System.out.println("  Webhook: http://localhost:" + port + "/webhook");
        System.out.println("  状态: http://localhost:" + port + "/api/status");
        System.out.println("========================================");
    }

    /**
     * 停止服务
     */
    public void stop() throws Exception {
        if (taskManager != null) {
            taskManager.shutdown();
        }
        if (server != null) {
            server.stop();
        }
    }

    /**
     * 等待服务停止
     */
    public void join() throws InterruptedException {
        if (server != null) {
            server.join();
        }
    }

    /**
     * 状态 API Servlet
     */
    private static class StatusServlet extends HttpServlet {
        private final ReviewTaskManager taskManager;

        public StatusServlet(ReviewTaskManager taskManager) {
            this.taskManager = taskManager;
        }

        @Override
        protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"status\":\"running\",\"tasks\":" + taskManager.getAllTasks().size() + "}");
        }
    }

    /**
     * 任务查询 API Servlet
     */
    private static class TaskServlet extends HttpServlet {
        private final ReviewTaskManager taskManager;

        public TaskServlet(ReviewTaskManager taskManager) {
            this.taskManager = taskManager;
        }

        @Override
        protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
            response.setContentType("application/json;charset=UTF-8");

            String pathInfo = request.getPathInfo();
            if (pathInfo == null || pathInfo.length() <= 1) {
                // 返回所有任务
                response.getWriter().write("{\"tasks\":" + JSON.toJSONString(taskManager.getAllTasks()) + "}");
                return;
            }

            // 获取指定任务
            String taskId = pathInfo.substring(1);
            ReviewTaskManager.ReviewTask task = taskManager.getTask(taskId);
            if (task == null) {
                response.setStatus(HttpServletResponse.SC_NOT_FOUND);
                response.getWriter().write("{\"error\":\"Task not found\"}");
                return;
            }

            response.getWriter().write("{\"task\":" + JSON.toJSONString(task) + "}");
        }
    }

    public ReviewTaskManager getTaskManager() {
        return taskManager;
    }

    public int getPort() {
        return port;
    }
}
