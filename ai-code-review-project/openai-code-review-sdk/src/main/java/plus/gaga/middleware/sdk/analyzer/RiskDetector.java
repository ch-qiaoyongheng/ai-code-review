package plus.gaga.middleware.sdk.analyzer;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import plus.gaga.middleware.sdk.analyzer.model.RiskItem;

import java.util.ArrayList;
import java.util.List;

/**
 * 风险检测器 - 检测代码中的潜在风险
 */
public class RiskDetector {

    private static final String SYSTEM_PROMPT = "你是一个资深的安全和性能专家。请分析代码变更，识别潜在的风险问题。\n\n" +
            "重要：\n" +
            "1. 所有内容必须使用中文回复\n" +
            "2. 必须明确指出风险所在的文件名\n" +
            "3. 如果涉及多个文件，逐个文件分析风险\n\n" +
            "风险类型包括：\n" +
            "- security：安全风险（SQL注入、XSS、敏感信息泄露等）\n" +
            "- performance：性能风险（N+1查询、内存泄漏、死循环等）\n" +
            "- logic：逻辑风险（空指针、边界条件、并发问题等）\n" +
            "- concurrency：并发风险（竞态条件、死锁等）\n\n" +
            "风险等级：\n" +
            "- high：可能导致生产事故\n" +
            "- medium：可能导致功能异常\n" +
            "- low：代码质量或最佳实践问题\n\n" +
            "请严格按以下 JSON 数组格式返回，不要包含其他内容：\n" +
            "[\n" +
            "  {\n" +
            "    \"type\": \"security\",\n" +
            "    \"level\": \"high\",\n" +
            "    \"description\": \"风险描述（中文）\",\n" +
            "    \"filename\": \"文件名\",\n" +
            "    \"module\": \"所属模块\",\n" +
            "    \"location\": \"具体位置（如：第X行、方法名等）\",\n" +
            "    \"suggestion\": \"修复建议（中文）\"\n" +
            "  }\n" +
            "]\n\n" +
            "如果没有发现风险，返回空数组：[]";

    private final AiClient aiClient;

    public RiskDetector(AiClient aiClient) {
        this.aiClient = aiClient;
    }

    /**
     * 检测代码风险
     *
     * @param prContext PR 上下文信息
     * @param diffContent 代码 diff 内容
     * @return 风险列表
     */
    public List<RiskItem> detect(String prContext, String diffContent) throws Exception {
        String userContent = buildUserContent(prContext, diffContent);
        String result = aiClient.analyze(SYSTEM_PROMPT, userContent);

        try {
            String jsonStr = extractJson(result);
            JSONArray array = JSON.parseArray(jsonStr);
            List<RiskItem> risks = new ArrayList<>();
            for (int i = 0; i < array.size(); i++) {
                risks.add(array.getObject(i, RiskItem.class));
            }
            return risks;
        } catch (Exception e) {
            // 解析失败时返回单个风险项说明解析失败
            List<RiskItem> fallback = new ArrayList<>();
            RiskItem item = new RiskItem();
            item.setType("unknown");
            item.setLevel("low");
            String desc = "AI 返回结果解析失败: " + result;
            item.setDescription(desc.length() > 100 ? desc.substring(0, 100) + "..." : desc);
            item.setLocation("N/A");
            item.setSuggestion("请人工审查代码变更");
            fallback.add(item);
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

        // 处理 [ ... ] 格式
        start = text.indexOf("[");
        int end = text.lastIndexOf("]");
        if (start >= 0 && end > start) {
            return text.substring(start, end + 1);
        }

        return text;
    }
}
