package plus.gaga.middleware.sdk.analyzer.model;

/**
 * 审查建议
 */
public class ReviewSuggestion {

    private String category;        // 建议分类（code_quality/architecture/testing/documentation）
    private String priority;        // 优先级（high/medium/low）
    private String content;         // 建议内容
    private String filename;        // 文件名
    private String module;          // 所属模块
    private String location;        // 具体位置（如：第X行、方法名等）

    public ReviewSuggestion() {
    }

    public ReviewSuggestion(String category, String priority, String content, String filename, String module, String location) {
        this.category = category;
        this.priority = priority;
        this.content = content;
        this.filename = filename;
        this.module = module;
        this.location = location;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getPriority() {
        return priority;
    }

    public void setPriority(String priority) {
        this.priority = priority;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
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

    @Override
    public String toString() {
        return "ReviewSuggestion{" +
                "category='" + category + '\'' +
                ", priority='" + priority + '\'' +
                ", content='" + content + '\'' +
                ", filename='" + filename + '\'' +
                ", module='" + module + '\'' +
                ", location='" + location + '\'' +
                '}';
    }
}
