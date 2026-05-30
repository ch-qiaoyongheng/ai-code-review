package plus.gaga.middleware.sdk.server;

import org.junit.Test;

/**
 * ReviewServer 测试类
 */
public class ReviewServerTest {

    @Test
    public void testServerStart() throws Exception {
        // 使用测试配置启动服务
        String zhipuApiKey = "test_key";
        String codeToken = "test_token";

        ReviewServer server = new ReviewServer(8080, zhipuApiKey, codeToken);

        // 启动服务
        server.start();

        System.out.println("服务已启动，端口: 8080");
        System.out.println("Webhook: http://localhost:8080/webhook");
        System.out.println("状态: http://localhost:8080/api/status");

        // 等待 5 秒后停止
        Thread.sleep(5000);

        server.stop();
        System.out.println("服务已停止");
    }
}
