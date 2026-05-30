package plus.gaga.middleware.sdk;

import com.alibaba.fastjson2.JSON;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.transport.UsernamePasswordCredentialsProvider;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import plus.gaga.middleware.sdk.analyzer.CodeAnalyzer;
import plus.gaga.middleware.sdk.analyzer.model.CodeAnalysisResult;
import plus.gaga.middleware.sdk.domain.model.Message;
import plus.gaga.middleware.sdk.github.FileChange;
import plus.gaga.middleware.sdk.github.GitHubApiClient;
import plus.gaga.middleware.sdk.github.PullRequestInfo;
import plus.gaga.middleware.sdk.types.utils.WXAccessTokenUtils;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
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

        // 获取 PR 信息
        String[] parts = GitHubApiClient.parsePrUrl(prUrl);
        String owner = parts[0];
        String repo = parts[1];
        int prNumber = Integer.parseInt(parts[2]);

        GitHubApiClient client = new GitHubApiClient(token);
        PullRequestInfo prInfo = client.getPullRequest(owner, repo, prNumber);
        String diffContent = fetchPRDiff(token, prUrl);
        String prContext = buildPRContext(token, prUrl);

        if (diffContent.isEmpty()) {
            System.out.println("没有检测到代码变更，跳过评审");
            return;
        }

        // 使用智能分析引擎进行代码评审
        CodeAnalyzer analyzer = new CodeAnalyzer(zhipuApiKey);
        String prTitle = prInfo.getTitle();
        String prAuthor = prInfo.getUser() != null ? prInfo.getUser().getLogin() : "unknown";

        CodeAnalysisResult analysisResult = analyzer.analyze(prUrl, prTitle, prAuthor, prContext, diffContent);

        // 格式化为 Markdown
        String log = CodeAnalyzer.formatToMarkdown(analysisResult);
        System.out.println("code review：\n" + log);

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
