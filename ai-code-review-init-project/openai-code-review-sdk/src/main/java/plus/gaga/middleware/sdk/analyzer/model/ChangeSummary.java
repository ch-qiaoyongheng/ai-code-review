package plus.gaga.middleware.sdk.analyzer.model;

/**
 * 变更总结
 */
public class ChangeSummary {

    private String purpose;         // 变更目的
    private String impact;          // 影响范围
    private String changeType;      // 变更类型（bugfix/feature/refactor/docs/config）
    private String summary;         // 一句话总结

    public ChangeSummary() {
    }

    public ChangeSummary(String purpose, String impact, String changeType, String summary) {
        this.purpose = purpose;
        this.impact = impact;
        this.changeType = changeType;
        this.summary = summary;
    }

    public String getPurpose() {
        return purpose;
    }

    public void setPurpose(String purpose) {
        this.purpose = purpose;
    }

    public String getImpact() {
        return impact;
    }

    public void setImpact(String impact) {
        this.impact = impact;
    }

    public String getChangeType() {
        return changeType;
    }

    public void setChangeType(String changeType) {
        this.changeType = changeType;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    @Override
    public String toString() {
        return "ChangeSummary{" +
                "purpose='" + purpose + '\'' +
                ", impact='" + impact + '\'' +
                ", changeType='" + changeType + '\'' +
                ", summary='" + summary + '\'' +
                '}';
    }
}
