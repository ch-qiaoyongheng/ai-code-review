package plus.gaga.middleware.sdk.analyzer;

import com.alibaba.fastjson2.JSON;
import plus.gaga.middleware.sdk.analyzer.model.*;

import java.util.List;

/**
 * 代码分析器 - 核心协调器，协调各个分析模块
 */
public class CodeAnalyzer {

    private final AiClient aiClient;
    private final ChangeSummarizer changeSummarizer;
    private final RiskDetector riskDetector;
    private final ReviewSuggester reviewSuggester;

    public CodeAnalyzer(String apiKeySecret) {
        this.aiClient = new AiClient(apiKeySecret);
        this.changeSummarizer = new ChangeSummarizer(aiClient);
        this.riskDetector = new RiskDetector(aiClient);
        this.reviewSuggester = new ReviewSuggester(aiClient);
    }

    /**
     * 执行完整的代码分析
     *
     * @param prUrl      PR 地址
     * @param prTitle    PR 标题
     * @param prAuthor   PR 作者
     * @param prContext  PR 上下文信息
     * @param diffContent 代码 diff 内容
     * @return 分析结果
     */
    public CodeAnalysisResult analyze(String prUrl, String prTitle, String prAuthor,
                                       String prContext, String diffContent) throws Exception {
        long startTime = System.currentTimeMillis();

        System.out.println("开始智能分析...");
        System.out.println("1/3 生成变更总结...");
        ChangeSummary changeSummary = changeSummarizer.summarize(prContext, diffContent);

        System.out.println("2/3 检测风险...");
        List<RiskItem> risks = riskDetector.detect(prContext, diffContent);

        System.out.println("3/3 生成建议...");
        List<ReviewSuggestion> suggestions = reviewSuggester.suggest(prContext, diffContent);

        long endTime = System.currentTimeMillis();

        CodeAnalysisResult result = new CodeAnalysisResult();
        result.setPrUrl(prUrl);
        result.setPrTitle(prTitle);
        result.setPrAuthor(prAuthor);
        result.setChangeSummary(changeSummary);
        result.setRisks(risks);
        result.setSuggestions(suggestions);
        result.setAnalysisTime(endTime - startTime);

        System.out.println("智能分析完成，耗时: " + (endTime - startTime) + "ms");
        return result;
    }

    /**
     * 将分析结果格式化为可读的 Markdown 文本
     */
    public static String formatToMarkdown(CodeAnalysisResult result) {
        StringBuilder md = new StringBuilder();

        // 标题
        md.append("# 代码审查报告\n\n");

        // PR 信息
        md.append("## PR 信息\n");
        md.append("- **地址**: ").append(result.getPrUrl()).append("\n");
        md.append("- **标题**: ").append(result.getPrTitle()).append("\n");
        md.append("- **作者**: ").append(result.getPrAuthor()).append("\n");
        md.append("- **分析耗时**: ").append(result.getAnalysisTime()).append("ms\n\n");

        // 变更总结
        ChangeSummary summary = result.getChangeSummary();
        if (summary != null) {
            md.append("## 变更总结\n");
            md.append("- **变更类型**: ").append(summary.getChangeType()).append("\n");
            md.append("- **目的**: ").append(summary.getPurpose()).append("\n");
            md.append("- **影响范围**: ").append(summary.getImpact()).append("\n");
            md.append("- **总结**: ").append(summary.getSummary()).append("\n\n");

            // 文件变更列表
            if (summary.getFileChanges() != null && !summary.getFileChanges().isEmpty()) {
                md.append("### 文件变更详情\n");
                for (ChangeSummary.FileChange fileChange : summary.getFileChanges()) {
                    md.append("- **").append(fileChange.getFilename()).append("**");
                    if (fileChange.getModule() != null && !fileChange.getModule().isEmpty()) {
                        md.append(" (模块: ").append(fileChange.getModule()).append(")");
                    }
                    md.append("\n  ").append(fileChange.getDescription()).append("\n");
                }
                md.append("\n");
            }
        }

        // 风险分析
        md.append("## 风险分析\n");
        List<RiskItem> risks = result.getRisks();
        if (risks == null || risks.isEmpty()) {
            md.append("未发现风险\n\n");
        } else {
            md.append("共发现 ").append(risks.size()).append(" 个风险，").append(result.getRiskSummary()).append("\n\n");
            for (int i = 0; i < risks.size(); i++) {
                RiskItem risk = risks.get(i);
                md.append("### 风险 ").append(i + 1).append(": ").append(risk.getDescription()).append("\n");
                md.append("- **类型**: ").append(risk.getType()).append("\n");
                md.append("- **等级**: ").append(risk.getLevel()).append("\n");
                if (risk.getFilename() != null && !risk.getFilename().isEmpty()) {
                    md.append("- **文件**: ").append(risk.getFilename()).append("\n");
                }
                if (risk.getModule() != null && !risk.getModule().isEmpty()) {
                    md.append("- **模块**: ").append(risk.getModule()).append("\n");
                }
                md.append("- **位置**: ").append(risk.getLocation()).append("\n");
                md.append("- **建议**: ").append(risk.getSuggestion()).append("\n\n");
            }
        }

        // 改进建议
        md.append("## 改进建议\n");
        List<ReviewSuggestion> suggestions = result.getSuggestions();
        if (suggestions == null || suggestions.isEmpty()) {
            md.append("暂无改进建议\n\n");
        } else {
            for (int i = 0; i < suggestions.size(); i++) {
                ReviewSuggestion suggestion = suggestions.get(i);
                md.append("### 建议 ").append(i + 1).append("\n");
                md.append("- **分类**: ").append(suggestion.getCategory()).append("\n");
                md.append("- **优先级**: ").append(suggestion.getPriority()).append("\n");
                md.append("- **内容**: ").append(suggestion.getContent()).append("\n");
                if (suggestion.getFilename() != null && !suggestion.getFilename().isEmpty()) {
                    md.append("- **文件**: ").append(suggestion.getFilename()).append("\n");
                }
                if (suggestion.getModule() != null && !suggestion.getModule().isEmpty()) {
                    md.append("- **模块**: ").append(suggestion.getModule()).append("\n");
                }
                if (suggestion.getLocation() != null && !suggestion.getLocation().isEmpty()) {
                    md.append("- **位置**: ").append(suggestion.getLocation()).append("\n");
                }
                md.append("\n");
            }
        }

        return md.toString();
    }
}
