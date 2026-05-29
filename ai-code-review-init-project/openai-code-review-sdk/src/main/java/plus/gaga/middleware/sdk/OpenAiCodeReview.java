package plus.gaga.middleware.sdk;

import com.alibaba.fastjson2.JSON;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.eclipse.jgit.transport.UsernamePasswordCredentialsProvider;
import plus.gaga.middleware.sdk.domain.model.ChatCompletionRequest;
import plus.gaga.middleware.sdk.domain.model.ChatCompletionSyncResponse;
import plus.gaga.middleware.sdk.domain.model.Message;
import plus.gaga.middleware.sdk.domain.model.Model;
import plus.gaga.middleware.sdk.types.utils.BearerTokenUtils;
import plus.gaga.middleware.sdk.types.utils.WXAccessTokenUtils;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.ProtocolException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Properties;
import java.util.Random;
import java.util.Scanner;


public class OpenAiCodeReview {

    private static String loadEnvVariable(String key) {
        // 首先尝试从系统环境变量读取
        String value = System.getenv(key);
        if (value != null && !value.isEmpty()) {
            return value;
        }
        // 临时硬编码用于测试（完成后请删除）
        if ("ZHIPU_API_KEY_SECRET".equals(key)) {
            return "9692fb889a474cd4ad932ad9b7f70a40.1OoXr35iIhbfvHsK";
        }
        return null;
    }

    public static void main(String[] args) throws Exception {
        System.out.println("测试执行");
        // 分别读取两个不同用途的token
        String token = loadEnvVariable("CODE_TOKEN");
        String zhipuApiKey = loadEnvVariable("ZHIPU_API_KEY_SECRET");

        // 1. 代码检出
    ProcessBuilder processBuilder = new ProcessBuilder("git", "diff", "HEAD~1", "HEAD");
        processBuilder.directory(new File("."));

    Process process = processBuilder.start();

    BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
    String line;

    StringBuilder diffCode = new StringBuilder();
        while ((line = reader.readLine()) != null) {
        diffCode.append(line);//
    }

    int exitCode = process.waitFor();
        System.out.println("Exited with code:" + exitCode);

        String diffContent = diffCode.toString().trim();
        System.out.println("diff code：" + diffContent);

        // 检查是否有代码变更
        if (diffContent.isEmpty()) {
            System.out.println("没有检测到代码变更，跳过评审");
            return;
        }

    // 2. chatglm 代码评审
    String log = codeReview(diffContent, zhipuApiKey);
        System.out.println("code review：" + log);
        // 3. 写入评审日志
        String logUrl = writeLog(token, log);
        System.out.println("writeLog：" + logUrl);

        // 4. 消息通知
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
            add(new ChatCompletionRequest.Prompt("user", "你是一个高级编程架构师，精通各类场景方案、架构设计和编程语言请，请您根据git diff记录，对代码做出评审。代码如下:"));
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
        // 读取错误信息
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
        // 先保存到本地文件
        String dateFolderName = new SimpleDateFormat("yyyy-MM-dd").format(new Date());
        String fileName = generateRandomString(12) + ".md";

        // 创建本地目录
        File localDir = new File("code-review-log/" + dateFolderName);
        if (!localDir.exists()) {
            localDir.mkdirs();
        }

        // 写入本地文件
        File localFile = new File(localDir, fileName);
        try (FileWriter writer = new FileWriter(localFile)) {
            writer.write(log);
        }
        System.out.println("评审结果已保存到本地: " + localFile.getAbsolutePath());

        // 尝试推送到 GitHub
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
