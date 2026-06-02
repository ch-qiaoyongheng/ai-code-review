package plus.gaga.middleware.sdk;

import com.alibaba.fastjson2.JSON;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.transport.UsernamePasswordCredentialsProvider;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import plus.gaga.middleware.sdk.analyzer.HierarchicalAnalyzer;
import plus.gaga.middleware.sdk.domain.context.ContextCollector;
import plus.gaga.middleware.sdk.domain.model.Message;
import plus.gaga.middleware.sdk.domain.github.GitHubApiClient;
import plus.gaga.middleware.sdk.utils.WXAccessTokenUtils;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Random;
import java.util.Scanner;

@SpringBootApplication
@MapperScan("plus.gaga.middleware.sdk.mapper")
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
        // 检查是否启动服务模式
        boolean serverMode = false;

        for (String arg : args) {
            if ("--server".equals(arg) || "-s".equals(arg)) {
                serverMode = true;
            }
        }

        // 也支持环境变量配置服务模式
        if ("true".equals(System.getenv("SERVER_MODE"))) {
            serverMode = true;
        }

        if (serverMode) {
            // 服务模式：启动 Spring Boot
            SpringApplication.run(OpenAiCodeReview.class, args);
        } else {
            // 命令行模式（原有逻辑）
            startCommandLine(args);
        }
    }

    /**
     * 命令行模式（原有逻辑）
     */
    private static void startCommandLine(String[] args) throws Exception {
        System.out.println("AI Code Review 命令行模式启动");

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

        // 写入评审日志（含 JSON）
        String taskId = owner + "/" + repo + "/pr/" + prNumber + "/" + System.currentTimeMillis();
        String logUrl = writeLogWithJson(token, log, convertAnalysisToJson(taskId, owner, repo, prNumber, analysisResult, context));
        String jsonUrl = logUrl != null ? logUrl.replace(".md", ".json") : null;
        System.out.println("writeLog：" + logUrl);
        System.out.println("jsonUrl：" + jsonUrl);

        // 更新 review-index.json 索引
        String repoUrl = "https://github.com/" + owner + "/" + repo;
        updateReviewIndex(token, repoUrl, prNumber, taskId, logUrl, jsonUrl);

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
        return writeLogWithJson(token, log, null);
    }

    public static String writeLogWithJson(String token, String log, String jsonData) throws Exception {
        String dateFolderName = new SimpleDateFormat("yyyy-MM-dd").format(new Date());
        String randomName = generateRandomString(12);
        String mdFileName = randomName + ".md";
        String jsonFileName = randomName + ".json";

        File localDir = new File("code-review-log/" + dateFolderName);
        if (!localDir.exists()) {
            localDir.mkdirs();
        }

        // 保存 Markdown 到本地
        File localMdFile = new File(localDir, mdFileName);
        try (FileWriter writer = new FileWriter(localMdFile)) {
            writer.write(log);
        }
        System.out.println("评审结果已保存到本地: " + localMdFile.getAbsolutePath());

        // 保存 JSON 到本地（如果有）
        if (jsonData != null && !jsonData.isEmpty()) {
            File localJsonFile = new File(localDir, jsonFileName);
            try (FileWriter writer = new FileWriter(localJsonFile)) {
                writer.write(jsonData);
            }
            System.out.println("JSON 结果已保存到本地: " + localJsonFile.getAbsolutePath());
        }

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

            // 保存 Markdown 到仓库
            File mdFile = new File(dateFolder, mdFileName);
            try (FileWriter writer = new FileWriter(mdFile)) {
                writer.write(log);
            }

            // 保存 JSON 到仓库（如果有）
            if (jsonData != null && !jsonData.isEmpty()) {
                File jsonFile = new File(dateFolder, jsonFileName);
                try (FileWriter writer = new FileWriter(jsonFile)) {
                    writer.write(jsonData);
                }
                git.add().addFilepattern(dateFolderName + "/" + jsonFileName).call();
            }

            git.add().addFilepattern(dateFolderName + "/" + mdFileName).call();
            git.commit().setMessage("Add review result via GitHub Actions").call();
            git.push().setCredentialsProvider(new UsernamePasswordCredentialsProvider(token, "")).call();

            System.out.println("Changes have been pushed to the repository.");
            return "https://github.com/Qiao0019/openAI-code-review-log/blob/main/" + dateFolderName + "/" + mdFileName;
        } catch (Exception e) {
            System.out.println("警告：推送到 GitHub 失败，但评审结果已保存到本地。错误: " + e.getMessage());
            return localMdFile.getAbsolutePath();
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

    /**
     * 将分析结果转换为 JSON 格式
     */
    private static String convertAnalysisToJson(String taskId, String owner, String repo, int prNumber,
                                                  HierarchicalAnalyzer.LayeredAnalysisResult result,
                                                  ContextCollector.FullContext context) {
        try {
            java.util.Map<String, Object> json = new java.util.LinkedHashMap<>();
            json.put("taskId", taskId);
            json.put("repoUrl", "https://github.com/" + owner + "/" + repo);
            json.put("prNumber", prNumber);
            json.put("createdAt", new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'").format(new Date()));

            // 构建 summary
            java.util.Map<String, Object> summary = new java.util.LinkedHashMap<>();
            java.util.Map<String, Object> prInfo = new java.util.LinkedHashMap<>();
            prInfo.put("title", owner + "/" + repo + " PR #" + prNumber);
            prInfo.put("author", owner);

            if (context != null && context.getFileContexts() != null) {
                int filesChanged = context.getFileContexts().size();
                int additions = 0;
                int deletions = 0;
                for (plus.gaga.middleware.sdk.domain.context.FileContext fc : context.getFileContexts()) {
                    additions += fc.getAdditions();
                    deletions += fc.getDeletions();
                }
                prInfo.put("filesChanged", filesChanged);
                prInfo.put("additions", additions);
                prInfo.put("deletions", deletions);
            }

            summary.put("prInfo", prInfo);

            if (result.getGlobalResult() != null && result.getGlobalResult().getChangeSummary() != null) {
                summary.put("summary", result.getGlobalResult().getChangeSummary().getSummary());
            }

            json.put("summary", summary);

            // 构建 risks
            java.util.List<java.util.Map<String, Object>> risks = new java.util.ArrayList<>();
            if (result.getGlobalResult() != null && result.getGlobalResult().getRisks() != null) {
                for (plus.gaga.middleware.sdk.analyzer.model.RiskItem risk : result.getGlobalResult().getRisks()) {
                    java.util.Map<String, Object> riskMap = new java.util.LinkedHashMap<>();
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
            java.util.List<java.util.Map<String, Object>> suggestions = new java.util.ArrayList<>();
            if (result.getGlobalResult() != null && result.getGlobalResult().getSuggestions() != null) {
                for (plus.gaga.middleware.sdk.analyzer.model.ReviewSuggestion suggestion : result.getGlobalResult().getSuggestions()) {
                    java.util.Map<String, Object> suggestionMap = new java.util.LinkedHashMap<>();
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

    /**
     * 更新 review-index.json 索引
     */
    private static void updateReviewIndex(String token, String repoUrl, int prNumber, String taskId, String logUrl, String jsonUrl) {
        try {
            GitHubApiClient client = new GitHubApiClient(token);
            String indexFile = "review-index.json";

            // 读取现有索引
            com.alibaba.fastjson2.JSONArray array;
            try {
                String content = client.getFileContent("Qiao0019", "openAI-code-review-log", indexFile);
                if (content != null && !content.isEmpty()) {
                    array = com.alibaba.fastjson2.JSON.parseArray(content);
                } else {
                    array = new com.alibaba.fastjson2.JSONArray();
                }
            } catch (Exception e) {
                System.out.println("读取索引文件失败，将创建新索引: " + e.getMessage());
                array = new com.alibaba.fastjson2.JSONArray();
            }

            // 查找并更新或添加记录
            boolean found = false;
            for (int i = 0; i < array.size(); i++) {
                com.alibaba.fastjson2.JSONObject obj = array.getJSONObject(i);
                if (repoUrl.equals(obj.getString("repoUrl")) && prNumber == obj.getIntValue("prNumber")) {
                    obj.put("taskId", taskId);
                    if (logUrl != null) {
                        obj.put("logUrl", logUrl);
                    }
                    if (jsonUrl != null) {
                        obj.put("jsonUrl", jsonUrl);
                    }
                    found = true;
                    break;
                }
            }

            if (!found) {
                com.alibaba.fastjson2.JSONObject obj = new com.alibaba.fastjson2.JSONObject();
                obj.put("repoUrl", repoUrl);
                obj.put("prNumber", prNumber);
                obj.put("taskId", taskId);
                if (logUrl != null) {
                    obj.put("logUrl", logUrl);
                }
                if (jsonUrl != null) {
                    obj.put("jsonUrl", jsonUrl);
                }
                array.add(obj);
            }

            // 保存索引
            client.createOrUpdateFile("Qiao0019", "openAI-code-review-log", indexFile,
                    array.toJSONString(), "Update review index via Actions");
            System.out.println("review-index.json 已更新");
        } catch (Exception e) {
            System.err.println("更新 review-index.json 失败: " + e.getMessage());
        }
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
