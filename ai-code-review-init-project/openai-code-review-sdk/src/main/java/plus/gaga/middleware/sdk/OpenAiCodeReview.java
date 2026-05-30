package plus.gaga.middleware.sdk;

import com.alibaba.fastjson2.JSON;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.transport.UsernamePasswordCredentialsProvider;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import plus.gaga.middleware.sdk.analyzer.HierarchicalAnalyzer;
import plus.gaga.middleware.sdk.context.ContextCollector;
import plus.gaga.middleware.sdk.domain.model.Message;
import plus.gaga.middleware.sdk.github.GitHubApiClient;
import plus.gaga.middleware.sdk.types.utils.WXAccessTokenUtils;

import plus.gaga.middleware.sdk.server.ReviewServer;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Random;
import java.util.Scanner;

@SpringBootApplication
public class OpenAiCodeReview {

    private static String loadEnvVariable(String key) {
        String value = System.getenv(key);
        if (value != null && !value.isEmpty()) {
            return value;
        }
        if ("ZHIPU_API_KEY_SECRET".equals(key)) {
            return "9692fb889a474cd4ad932ad9b7f70a40.1OoXr35iIhbfvHsK";
        }
        return null;
    }

    public static void main(String[] args) throws Exception {
        String token = loadEnvVariable("CODE_TOKEN");
        String zhipuApiKey = loadEnvVariable("ZHIPU_API_KEY_SECRET");

        // 检查是否启动服务模式
        boolean serverMode = false;
        int port = 8080;

        for (String arg : args) {
            if ("--server".equals(arg) || "-s".equals(arg)) {
                serverMode = true;
            }
            if (arg.startsWith("--port=")) {
                port = Integer.parseInt(arg.substring(7));
            }
        }

        // 也支持环境变量配置服务模式
        if ("true".equals(System.getenv("SERVER_MODE"))) {
            serverMode = true;
            String portEnv = System.getenv("SERVER_PORT");
            if (portEnv != null && !portEnv.isEmpty()) {
                port = Integer.parseInt(portEnv);
            }
        }

        if (serverMode) {
            // 服务模式
            startServer(port, zhipuApiKey, token);
        } else {
            // 命令行模式
            startCommandLine(args, token, zhipuApiKey);
        }
    }

    /**
     * 启动 HTTP 服务模式
     */
    private static void startServer(int port, String zhipuApiKey, String token) throws Exception {
        System.out.println("AI Code Review 服务模式启动中...");

        ReviewServer server = new ReviewServer(port, zhipuApiKey, token);
        server.start();

        // 注册关闭钩子
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                System.out.println("正在关闭服务...");
                server.stop();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }));

        // 等待服务停止
        server.join();
    }

    /**
     * 命令行模式（原有逻辑）
     */
    private static void startCommandLine(String[] args, String token, String zhipuApiKey) throws Exception {
        System.out.println("AI Code Review 命令行模式启动");

        String prUrl = loadEnvVariable("PR_URL");

        // 也支持命令行参数传入 PR URL
        if (prUrl == null && args.length > 0) {
            prUrl = args[0];
        }

        if (prUrl == null || prUrl.isEmpty()) {
            throw new RuntimeException("环境变量 PR_URL 未设置，请提供 GitHub PR 地址");
        }

        System.out.println("PR 审查：" + prUrl);

        // 解析 PR URL
        String[] parts = GitHubApiClient.parsePrUrl(prUrl);
        String owner = parts[0];
        String repo = parts[1];
        int prNumber = Integer.parseInt(parts[2]);

        // 创建 GitHub 客户端
        GitHubApiClient gitHubClient = new GitHubApiClient(token);

        // 收集上下文
        ContextCollector contextCollector = new ContextCollector(gitHubClient, owner, repo, prNumber);
        ContextCollector.FullContext context = contextCollector.collect();

        if (context.getFileContexts() == null || context.getFileContexts().isEmpty()) {
            System.out.println("没有检测到代码变更，跳过评审");
            return;
        }

        // 使用智能分析器进行代码评审
        HierarchicalAnalyzer hierarchicalAnalyzer = new HierarchicalAnalyzer(zhipuApiKey);
        HierarchicalAnalyzer.LayeredAnalysisResult analysisResult = hierarchicalAnalyzer.analyzeSmart(context);

        // 格式化为 Markdown
        String log = analysisResult.toMarkdown();
        System.out.println("code review：\n" + log);

        // 写入评审日志
        String logUrl = writeLog(token, log);
        System.out.println("writeLog：" + logUrl);

        // 消息通知
        System.out.println("pushMessage：" + logUrl);
        pushMessage(logUrl);
    }

    private static void pushMessage(String logUrl) {
        String accessToken = WXAccessTokenUtils.getAccessToken();
        System.out.println(accessToken);

        Message message = new Message();
        message.put("project", "big-market");
        message.put("review", logUrl);
        message.setUrl(logUrl);
        message.setTemplate_id("RRK7Jh1jF5iN5dlVfk-WqXQORVsbqumsQEabQhGaIws");

        String url = String.format("https://api.weixin.qq.com/cgi-bin/message/template/send?access_token=%s", accessToken);
        sendPostRequest(url, JSON.toJSONString(message));
    }

    private static void sendPostRequest(String urlString, String jsonBody) {
        try {
            URL url = new URL(urlString);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json; utf-8");
            conn.setRequestProperty("Accept", "application/json");
            conn.setDoOutput(true);

            try (OutputStream os = conn.getOutputStream()) {
                byte[] input = jsonBody.getBytes(StandardCharsets.UTF_8);
                os.write(input, 0, input.length);
            }

            try (Scanner scanner = new Scanner(conn.getInputStream(), StandardCharsets.UTF_8.name())) {
                String response = scanner.useDelimiter("\\A").next();
                System.out.println(response);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static String writeLog(String token, String log) throws Exception {
        String dateFolderName = new SimpleDateFormat("yyyy-MM-dd").format(new Date());
        String fileName = generateRandomString(12) + ".md";

        File localDir = new File("code-review-log/" + dateFolderName);
        if (!localDir.exists()) {
            localDir.mkdirs();
        }

        File localFile = new File(localDir, fileName);
        try (FileWriter writer = new FileWriter(localFile)) {
            writer.write(log);
        }
        System.out.println("评审结果已保存到本地: " + localFile.getAbsolutePath());

        try {
            File repoDir = new File("repo");
            if (repoDir.exists()) {
                deleteDirectory(repoDir);
            }

            Git git = Git.cloneRepository()
                    .setURI("https://github.com/Qiao0019/openAI-code-review-log.git")
                    .setDirectory(repoDir)
                    .setCredentialsProvider(new UsernamePasswordCredentialsProvider(token, ""))
                    .call();

            File dateFolder = new File("repo/" + dateFolderName);
            if (!dateFolder.exists()) {
                dateFolder.mkdirs();
            }

            File newFile = new File(dateFolder, fileName);
            try (FileWriter writer = new FileWriter(newFile)) {
                writer.write(log);
            }

            git.add().addFilepattern(dateFolderName + "/" + fileName).call();
            git.commit().setMessage("Add new file via GitHub Actions").call();
            git.push().setCredentialsProvider(new UsernamePasswordCredentialsProvider(token, "")).call();

            System.out.println("Changes have been pushed to the repository.");
            return "https://github.com/Qiao0019/openAI-code-review-log/blob/main/" + dateFolderName + "/" + fileName;
        } catch (Exception e) {
            System.out.println("警告：推送到 GitHub 失败，但评审结果已保存到本地。错误: " + e.getMessage());
            return localFile.getAbsolutePath();
        }
    }

    private static void deleteDirectory(File dir) {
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

    private static String generateRandomString(int length) {
        String characters = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
        Random random = new Random();
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(characters.charAt(random.nextInt(characters.length())));
        }
        return sb.toString();
    }
}
