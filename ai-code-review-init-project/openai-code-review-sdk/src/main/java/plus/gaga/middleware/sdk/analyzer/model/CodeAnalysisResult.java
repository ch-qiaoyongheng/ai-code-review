package plus.gaga.middleware.sdk.analyzer.model;

import java.util.List;

/**
 * 综合代码分析结果
 */
public class CodeAnalysisResult {

    private String prUrl;                    // PR 地址
    private String prTitle;                  // PR 标题
    private String prAuthor;                 // PR 作者
    private ChangeSummary changeSummary;     // 变更总结
    private List<RiskItem> risks;            // 风险列表
    private List<ReviewSuggestion> suggestions;  // 建议列表
    private long analysisTime;               // 分析耗时（毫秒）

    public CodeAnalysisResult() {
    }

    public String getPrUrl() {
        return prUrl;
    }

    public void setPrUrl(String prUrl) {
        this.prUrl = prUrl;
    }

    public String getPrTitle() {
        return prTitle;
    }

    public void setPrTitle(String prTitle) {
        this.prTitle = prTitle;
    }

    public String getPrAuthor() {
        return prAuthor;
    }

    public void setPrAuthor(String prAuthor) {
        this.prAuthor = prAuthor;
    }

    public ChangeSummary getChangeSummary() {
        return changeSummary;
    }

    public void setChangeSummary(ChangeSummary changeSummary) {
        this.changeSummary = changeSummary;
    }

    public List<RiskItem> getRisks() {
        return risks;
    }

    public void setRisks(List<RiskItem> risks) {
        this.risks = risks;
    }

    public List<ReviewSuggestion> getSuggestions() {
        return suggestions;
    }

    public void setSuggestions(List<ReviewSuggestion> suggestions) {
        this.suggestions = suggestions;
    }

    public long getAnalysisTime() {
        return analysisTime;
    }

    public void setAnalysisTime(long analysisTime) {
        this.analysisTime = analysisTime;
    }

    /**
     * 获取风险统计
     */
    public String getRiskSummary() {
        if (risks == null || risks.isEmpty()) {
            return "未发现风险";
        }
        long high = risks.stream().filter(r -> "high".equals(r.getLevel())).count();
        long medium = risks.stream().filter(r -> "medium".equals(r.getLevel())).count();
        long low = risks.stream().filter(r -> "low".equals(r.getLevel())).count();

        StringBuilder sb = new StringBuilder();
        if (high > 0) sb.append("高风险:").append(high).append(" ");
        if (medium > 0) sb.append("中风险:").append(medium).append(" ");
        if (low > 0) sb.append("低风险:").append(low);
        return sb.toString().trim();
    }

    @Override
    public String toString() {
        return "CodeAnalysisResult{" +
                "prUrl='" + prUrl + '\'' +
                ", prTitle='" + prTitle + '\'' +
                ", prAuthor='" + prAuthor + '\'' +
                ", changeSummary=" + changeSummary +
                ", risks=" + risks +
                ", suggestions=" + suggestions +
                ", analysisTime=" + analysisTime +
                '}';
    }
}
