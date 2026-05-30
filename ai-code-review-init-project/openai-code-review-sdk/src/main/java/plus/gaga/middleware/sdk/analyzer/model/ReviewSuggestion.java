package plus.gaga.middleware.sdk.analyzer.model;

/**
 * 审查建议
 */
public class ReviewSuggestion {

    private String category;        // 建议分类（code_quality/architecture/testing/documentation）
    private String priority;        // 优先级（high/medium/low）
    private String content;         // 建议内容
    private String location;        // 相关位置

    public ReviewSuggestion() {
    }

    public ReviewSuggestion(String category, String priority, String content, String location) {
        this.category = category;
        this.priority = priority;
        this.content = content;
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
                ", location='" + location + '\'' +
                '}';
    }
}
