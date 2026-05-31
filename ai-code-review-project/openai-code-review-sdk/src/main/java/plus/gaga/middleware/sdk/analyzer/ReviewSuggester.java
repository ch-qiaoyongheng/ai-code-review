package plus.gaga.middleware.sdk.analyzer;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import plus.gaga.middleware.sdk.analyzer.model.ReviewSuggestion;

import java.util.ArrayList;
import java.util.List;

/**
 * 审查建议器 - 提供代码改进建议
 */
public class ReviewSuggester {

    private static final String SYSTEM_PROMPT = "你是一个资深的技术导师。请分析代码变更，提供有价值的改进建议。\n\n" +
            "重要：\n" +
            "1. 所有内容必须使用中文回复\n" +
            "2. 必须明确指出建议针对的文件名\n" +
            "3. 如果涉及多个文件，逐个文件提供建议\n\n" +
            "建议分类：\n" +
            "- code_quality：代码质量（命名规范、代码风格、可读性等）\n" +
            "- architecture：架构设计（模块划分、依赖关系、扩展性等）\n" +
            "- testing：测试相关（测试覆盖、测试策略等）\n" +
            "- documentation：文档相关（注释、README、API文档等）\n\n" +
            "优先级：\n" +
            "- high：强烈建议修改\n" +
            "- medium：建议修改\n" +
            "- low：可选改进\n\n" +
            "请严格按以下 JSON 数组格式返回，不要包含其他内容：\n" +
            "[\n" +
            "  {\n" +
            "    \"category\": \"code_quality\",\n" +
            "    \"priority\": \"medium\",\n" +
            "    \"content\": \"具体的建议内容（中文）\",\n" +
            "    \"filename\": \"文件名\",\n" +
            "    \"module\": \"所属模块\",\n" +
            "    \"location\": \"具体位置（如：第X行、方法名等）\"\n" +
            "  }\n" +
            "]\n\n" +
            "如果没有建议，返回空数组：[]";

    private final AiClient aiClient;

    public ReviewSuggester(AiClient aiClient) {
        this.aiClient = aiClient;
    }

    /**
     * 生成审查建议
     *
     * @param prContext PR 上下文信息
     * @param diffContent 代码 diff 内容
     * @return 建议列表
     */
    public List<ReviewSuggestion> suggest(String prContext, String diffContent) throws Exception {
        String userContent = buildUserContent(prContext, diffContent);
        String result = aiClient.analyze(SYSTEM_PROMPT, userContent);

        try {
            String jsonStr = extractJson(result);
            JSONArray array = JSON.parseArray(jsonStr);
            List<ReviewSuggestion> suggestions = new ArrayList<>();
            for (int i = 0; i < array.size(); i++) {
                suggestions.add(array.getObject(i, ReviewSuggestion.class));
            }
            return suggestions;
        } catch (Exception e) {
            // 解析失败时返回空列表
            return new ArrayList<>();
        }
    }

    private String buildUserContent(String prContext, String diffContent) {
        StringBuilder sb = new StringBuilder();
        if (prContext != null && !prContext.isEmpty()) {
            sb.append("## PR 信息\n").append(prContext).append("\n\n");
        }
        sb.append("## 代码变更\n").append(diffContent);
        return sb.toString();
    }

    private String extractJson(String text) {
        // 处理 ```json ... ``` 代码块
        int start = text.indexOf("```json");
        if (start >= 0) {
            start = text.indexOf("\n", start) + 1;
            int end = text.indexOf("```", start);
            if (end > start) {
                return text.substring(start, end).trim();
            }
        }

        // 处理 [ ... ] 格式
        start = text.indexOf("[");
        int end = text.lastIndexOf("]");
        if (start >= 0 && end > start) {
            return text.substring(start, end + 1);
        }

        return text;
    }
}
