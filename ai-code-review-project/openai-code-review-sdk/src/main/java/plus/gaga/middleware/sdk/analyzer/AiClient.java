package plus.gaga.middleware.sdk.analyzer;

import com.alibaba.fastjson2.JSON;
import plus.gaga.middleware.sdk.domain.model.ChatCompletionRequest;
import plus.gaga.middleware.sdk.domain.model.ChatCompletionSyncResponse;
import plus.gaga.middleware.sdk.domain.model.Model;
import plus.gaga.middleware.sdk.types.utils.BearerTokenUtils;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

/**
 * AI API 客户端，封装智谱 AI 调用
 */
public class AiClient {

    private static final String API_URL = "https://open.bigmodel.cn/api/paas/v4/chat/completions";
    private final String apiKeySecret;

    public AiClient(String apiKeySecret) {
        this.apiKeySecret = apiKeySecret;
    }

    /**
     * 调用 AI 进行分析
     *
     * @param systemPrompt 系统提示词
     * @param userContent  用户内容
     * @return AI 返回的文本
     */
    public String analyze(String systemPrompt, String userContent) throws Exception {
        if (apiKeySecret == null || apiKeySecret.isEmpty()) {
            throw new RuntimeException("ZHIPU_API_KEY_SECRET 未设置");
        }

        String token = BearerTokenUtils.getToken(apiKeySecret);
        URL url = new URL(API_URL);
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();

        connection.setRequestMethod("POST");
        connection.setRequestProperty("Authorization", "Bearer " + token);
        connection.setRequestProperty("Content-Type", "application/json");
        connection.setRequestProperty("User-Agent", "OpenAI-Code-Review");
        connection.setDoOutput(true);

        ChatCompletionRequest request = new ChatCompletionRequest();
        request.setModel(Model.GLM_4_FLASH.getCode());
        request.setMessages(new ArrayList<ChatCompletionRequest.Prompt>() {
            private static final long serialVersionUID = 1L;

            {
                add(new ChatCompletionRequest.Prompt("system", systemPrompt));
                add(new ChatCompletionRequest.Prompt("user", userContent));
            }
        });

        String jsonBody = JSON.toJSONString(request);

        try (OutputStream os = connection.getOutputStream()) {
            os.write(jsonBody.getBytes(StandardCharsets.UTF_8));
        }

        int responseCode = connection.getResponseCode();
        if (responseCode != 200) {
            try (BufferedReader errorReader = new BufferedReader(new InputStreamReader(connection.getErrorStream()))) {
                StringBuilder errorContent = new StringBuilder();
                String line;
                while ((line = errorReader.readLine()) != null) {
                    errorContent.append(line);
                }
                throw new RuntimeException("AI API 请求失败，状态码: " + responseCode + ", 错误: " + errorContent.toString());
            }
        }

        try (BufferedReader in = new BufferedReader(new InputStreamReader(connection.getInputStream()))) {
            StringBuilder content = new StringBuilder();
            String inputLine;
            while ((inputLine = in.readLine()) != null) {
                content.append(inputLine);
            }

            ChatCompletionSyncResponse response = JSON.parseObject(content.toString(), ChatCompletionSyncResponse.class);
            return response.getChoices().get(0).getMessage().getContent();
        }
    }
}
