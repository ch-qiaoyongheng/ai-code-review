package plus.gaga.middleware.sdk.analyzer.model;

/**
 * 风险项
 */
public class RiskItem {

    private String type;            // 风险类型（security/performance/logic/concurrency）
    private String level;           // 风险等级（high/medium/low）
    private String description;     // 风险描述
    private String filename;        // 文件名
    private String module;          // 所属模块
    private String location;        // 具体位置（如：第X行、方法名等）
    private String suggestion;      // 修复建议

    public RiskItem() {
    }

    public RiskItem(String type, String level, String description, String filename, String module, String location, String suggestion) {
        this.type = type;
        this.level = level;
        this.description = description;
        this.filename = filename;
        this.module = module;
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

    public String getFilename() {
        return filename;
    }

    public void setFilename(String filename) {
        this.filename = filename;
    }

    public String getModule() {
        return module;
    }

    public void setModule(String module) {
        this.module = module;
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
                ", filename='" + filename + '\'' +
                ", module='" + module + '\'' +
                ", location='" + location + '\'' +
                ", suggestion='" + suggestion + '\'' +
                '}';
    }
}
