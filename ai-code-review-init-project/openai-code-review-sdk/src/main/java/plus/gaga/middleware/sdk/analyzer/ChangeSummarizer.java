package plus.gaga.middleware.sdk.analyzer;

import com.alibaba.fastjson2.JSON;
import plus.gaga.middleware.sdk.analyzer.model.ChangeSummary;

/**
 * 变更总结器 - 分析代码变更的目的和影响
 */
public class ChangeSummarizer {

    private static final String SYSTEM_PROMPT = "你是一个专业的代码变更分析师。请分析代码变更，提取变更的目的、影响范围和类型。\n\n" +
            "重要：\n" +
            "1. 所有内容必须使用中文回复\n" +
            "2. 如果涉及多个文件，请逐个文件说明变更内容\n" +
            "3. 明确指出每个文件属于哪个模块\n" +
            "4. summary 字段必须至少写 3 句话，分别说明：本次变更做了什么、为什么要做这个变更、这个变更带来的主要影响或价值\n\n" +
            "请严格按以下 JSON 格式返回，不要包含其他内容：\n" +
            "{\n" +
            "  \"purpose\": \"变更的主要目的（中文）\",\n" +
            "  \"impact\": \"影响范围（如：某个模块、某个功能、整体架构等，中文）\",\n" +
            "  \"changeType\": \"变更类型（bugfix/feature/refactor/docs/config/test）\",\n" +
            "  \"summary\": \"至少3句话的详细总结(中文)\",\n" +
            "  \"fileChanges\": [\n" +
            "    {\n" +
            "      \"filename\": \"文件名\",\n" +
            "      \"module\": \"所属模块\",\n" +
            "      \"description\": \"该文件的变更描述（中文）\"\n" +
            "    }\n" +
            "  ]\n" +
            "}";

    private final AiClient aiClient;

    public ChangeSummarizer(AiClient aiClient) {
        this.aiClient = aiClient;
    }

    /**
     * 分析变更并生成总结
     *
     * @param prContext PR 上下文信息
     * @param diffContent 代码 diff 内容
     * @return 变更总结
     */
    public ChangeSummary summarize(String prContext, String diffContent) throws Exception {
        String userContent = buildUserContent(prContext, diffContent);
        String result = aiClient.analyze(SYSTEM_PROMPT, userContent);

        try {
            // 尝试提取 JSON 内容（处理可能的 markdown 代码块）
            String jsonStr = extractJson(result);
            return JSON.parseObject(jsonStr, ChangeSummary.class);
        } catch (Exception e) {
            // 解析失败时返回默认总结
            ChangeSummary fallback = new ChangeSummary();
            fallback.setPurpose("无法解析 AI 返回结果");
            fallback.setImpact("未知");
            fallback.setChangeType("unknown");
            fallback.setSummary(result.length() > 200 ? result.substring(0, 200) + "..." : result);
            return fallback;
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

        // 处理 { ... } 格式
        start = text.indexOf("{");
        int end = text.lastIndexOf("}");
        if (start >= 0 && end > start) {
            return text.substring(start, end + 1);
        }

        return text;
    }
}
