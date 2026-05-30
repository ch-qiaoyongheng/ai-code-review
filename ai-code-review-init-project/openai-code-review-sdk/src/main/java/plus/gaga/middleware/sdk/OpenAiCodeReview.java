package plus.gaga.middleware.sdk;

import com.alibaba.fastjson2.JSON;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.transport.UsernamePasswordCredentialsProvider;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import plus.gaga.middleware.sdk.domain.model.ChatCompletionRequest;
import plus.gaga.middleware.sdk.domain.model.ChatCompletionSyncResponse;
import plus.gaga.middleware.sdk.domain.model.Message;
import plus.gaga.middleware.sdk.domain.model.Model;
import plus.gaga.middleware.sdk.github.FileChange;
import plus.gaga.middleware.sdk.github.GitHubApiClient;
import plus.gaga.middleware.sdk.github.PullRequestInfo;
import plus.gaga.middleware.sdk.types.utils.BearerTokenUtils;
import plus.gaga.middleware.sdk.types.utils.WXAccessTokenUtils;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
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
        System.out.println("AI Code Review 启动");

        String token = loadEnvVariable("CODE_TOKEN");
        String zhipuApiKey = loadEnvVariable("ZHIPU_API_KEY_SECRET");
        String prUrl = loadEnvVariable("PR_URL");

        // 也支持命令行参数传入 PR URL
        if (prUrl == null && args.length > 0) {
            prUrl = args[0];
        }

        if (prUrl == null || prUrl.isEmpty()) {
            throw new RuntimeException("环境变量 PR_URL 未设置，请提供 GitHub PR 地址");
        }

        System.out.println("PR 审查：" + prUrl);
        String diffContent = fetchPRDiff(token, prUrl);
        String prContext = buildPRContext(token, prUrl);

        if (diffContent.isEmpty()) {
            System.out.println("没有检测到代码变更，跳过评审");
            return;
        }

        // 代码评审
        String reviewPrompt = prContext.isEmpty()
                ? diffContent
                : prContext + "\n\n## 代码变更\n" + diffContent;
        String log = codeReview(reviewPrompt, zhipuApiKey);
        System.out.println("code review：" + log);

        // 写入评审日志
        String logUrl = writeLog(token, log);
        System.out.println("writeLog：" + logUrl);

        // 消息通知
        System.out.println("pushMessage：" + logUrl);
        pushMessage(logUrl);
    }

    /**
     * 通过 GitHub API 获取 PR 的 diff 内容
     */
    private static String fetchPRDiff(String token, String prUrl) throws Exception {
        String[] parts = GitHubApiClient.parsePrUrl(prUrl);
        String owner = parts[0];
        String repo = parts[1];
        int prNumber = Integer.parseInt(parts[2]);

        GitHubApiClient client = new GitHubApiClient(token);
        List<FileChange> changes = client.getPRFiles(owner, repo, prNumber);

        StringBuilder diffBuilder = new StringBuilder();
        for (FileChange change : changes) {
            diffBuilder.append("--- a/").append(change.getFilename()).append("\n");
            diffBuilder.append("+++ b/").append(change.getFilename()).append("\n");
            if (change.getPatch() != null) {
                diffBuilder.append(change.getPatch()).append("\n");
            }
            diffBuilder.append("\n");
        }
        return diffBuilder.toString().trim();
    }

    /**
     * 构建 PR 上下文信息，用于增强 AI 分析
     */
    private static String buildPRContext(String token, String prUrl) throws Exception {
        String[] parts = GitHubApiClient.parsePrUrl(prUrl);
        String owner = parts[0];
        String repo = parts[1];
        int prNumber = Integer.parseInt(parts[2]);

        GitHubApiClient client = new GitHubApiClient(token);
        PullRequestInfo prInfo = client.getPullRequest(owner, repo, prNumber);

        StringBuilder context = new StringBuilder();
        context.append("## PR 信息\n");
        context.append("- 标题：").append(prInfo.getTitle()).append("\n");
        context.append("- 作者：").append(prInfo.getUser() != null ? prInfo.getUser().getLogin() : "unknown").append("\n");
        context.append("- 仓库：").append(owner).append("/").append(repo).append("\n");
        context.append("- PR 编号：#").append(prNumber).append("\n");
        if (prInfo.getBody() != null && !prInfo.getBody().isEmpty()) {
            context.append("- 描述：").append(prInfo.getBody()).append("\n");
        }
        return context.toString();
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

    private static String codeReview(String diffCode, String apiKeySecret) throws Exception {
        if (apiKeySecret == null || apiKeySecret.isEmpty()) {
            throw new RuntimeException("环境变量 ZHIPU_API_KEY_SECRET 未设置");
        }
        String token = BearerTokenUtils.getToken(apiKeySecret);

        URL url = new URL("https://open.bigmodel.cn/api/paas/v4/chat/completions");
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();

        connection.setRequestMethod("POST");
        connection.setRequestProperty("Authorization", "Bearer " + token);
        connection.setRequestProperty("Content-Type", "application/json");
        connection.setRequestProperty("User-Agent", "Mozilla/4.0 (compatible; MSIE 5.0; Windows NT; DigExt)");
        connection.setDoOutput(true);

        ChatCompletionRequest chatCompletionRequest = new ChatCompletionRequest();
        chatCompletionRequest.setModel(Model.GLM_4_FLASH.getCode());
        chatCompletionRequest.setMessages(new ArrayList<ChatCompletionRequest.Prompt>() {
            private static final long serialVersionUID = -7988151926241837899L;

            {
                add(new ChatCompletionRequest.Prompt("user",
                        "你是一个高级编程架构师，精通各类场景方案、架构设计和编程语言。请您根据代码变更记录，对代码做出评审。请从以下几个方面分析：\n" +
                        "1. 变更总结：分析代码变更的整体目的和影响\n" +
                        "2. 风险识别：检测潜在的安全、性能、逻辑问题\n" +
                        "3. Review 建议：提供具体的改进建议\n\n" +
                        "代码变更如下:"));
                add(new ChatCompletionRequest.Prompt("user", diffCode));
            }
        });

        String jsonBody = JSON.toJSONString(chatCompletionRequest);
        System.out.println("Request JSON: " + jsonBody);

        try (OutputStream os = connection.getOutputStream()) {
            byte[] input = jsonBody.getBytes(StandardCharsets.UTF_8);
            os.write(input);
        }

        int responseCode = connection.getResponseCode();
        System.out.println("Response Code: " + responseCode);

        if (responseCode != 200) {
            BufferedReader errorReader = new BufferedReader(new InputStreamReader(connection.getErrorStream()));
            String errorLine;
            StringBuilder errorContent = new StringBuilder();
            while ((errorLine = errorReader.readLine()) != null) {
                errorContent.append(errorLine);
            }
            errorReader.close();
            System.out.println("Error Response: " + errorContent.toString());
            throw new RuntimeException("API 请求失败，状态码: " + responseCode + ", 错误信息: " + errorContent.toString());
        }

        BufferedReader in = new BufferedReader(new InputStreamReader(connection.getInputStream()));
        String inputLine;
        StringBuilder content = new StringBuilder();
        while ((inputLine = in.readLine()) != null) {
            content.append(inputLine);
        }

        in.close();
        connection.disconnect();

        System.out.println("评审结果：" + content.toString());

        ChatCompletionSyncResponse response = JSON.parseObject(content.toString(), ChatCompletionSyncResponse.class);
        return response.getChoices().get(0).getMessage().getContent();
    }

    private static String writeLog(String token, String log) throws Exception {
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
