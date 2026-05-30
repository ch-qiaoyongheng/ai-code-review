package plus.gaga.middleware.sdk.analyzer.model;

/**
 * 风险项
 */
public class RiskItem {

    private String type;            // 风险类型（security/performance/logic/concurrency）
    private String level;           // 风险等级（high/medium/low）
    private String description;     // 风险描述
    private String location;        // 风险位置（文件名或代码行）
    private String suggestion;      // 修复建议

    public RiskItem() {
    }

    public RiskItem(String type, String level, String description, String location, String suggestion) {
        this.type = type;
        this.level = level;
        this.description = description;
        this.location = location;
        this.suggestion = suggestion;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getLevel() {
        return level;
    }

    public void setLevel(String level) {
        this.level = level;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public String getSuggestion() {
        return suggestion;
    }

    public void setSuggestion(String suggestion) {
        this.suggestion = suggestion;
    }

    @Override
    public String toString() {
        return "RiskItem{" +
                "type='" + type + '\'' +
                ", level='" + level + '\'' +
                ", description='" + description + '\'' +
                ", location='" + location + '\'' +
                ", suggestion='" + suggestion + '\'' +
                '}';
    }
}
