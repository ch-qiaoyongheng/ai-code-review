package plus.gaga.middleware.sdk.domain.context;

/**
 * 文件上下文 - 包含文件的完整信息
 */
public class FileContext {

    private String filename;           // 文件名
    private String fileType;           // 文件类型（java/python/js/config等）
    private String content;            // 文件完整内容
    private String patch;              // diff 补丁
    private String changeType;         // 变更类型（added/modified/deleted/renamed）
    private int additions;             // 新增行数
    private int deletions;             // 删除行数
    private String module;             // 所属模块/包

    public FileContext() {
    }

    public FileContext(String filename, String patch, String changeType) {
        this.filename = filename;
        this.patch = patch;
        this.changeType = changeType;
        this.fileType = detectFileType(filename);
        this.module = detectModule(filename);
    }

    public String getFilename() {
        return filename;
    }

    public void setFilename(String filename) {
        this.filename = filename;
    }

    public String getFileType() {
        return fileType;
    }

    public void setFileType(String fileType) {
        this.fileType = fileType;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getPatch() {
        return patch;
    }

    public void setPatch(String patch) {
        this.patch = patch;
    }

    public String getChangeType() {
        return changeType;
    }

    public void setChangeType(String changeType) {
        this.changeType = changeType;
    }

    public int getAdditions() {
        return additions;
    }

    public void setAdditions(int additions) {
        this.additions = additions;
    }

    public int getDeletions() {
        return deletions;
    }

    public void setDeletions(int deletions) {
        this.deletions = deletions;
    }

    public String getModule() {
        return module;
    }

    public void setModule(String module) {
        this.module = module;
    }

    /**
     * 检测文件类型
     */
    private String detectFileType(String filename) {
        if (filename == null) return "unknown";
        String lower = filename.toLowerCase();
        if (lower.endsWith(".java")) return "java";
        if (lower.endsWith(".py")) return "python";
        if (lower.endsWith(".js") || lower.endsWith(".ts")) return "javascript";
        if (lower.endsWith(".jsx") || lower.endsWith(".tsx")) return "react";
        if (lower.endsWith(".vue")) return "vue";
        if (lower.endsWith(".xml")) return "xml";
        if (lower.endsWith(".yml") || lower.endsWith(".yaml")) return "yaml";
        if (lower.endsWith(".json")) return "json";
        if (lower.endsWith(".properties")) return "properties";
        if (lower.endsWith(".md")) return "markdown";
        if (lower.endsWith(".sql")) return "sql";
        if (lower.endsWith(".html")) return "html";
        if (lower.endsWith(".css")) return "css";
        return "other";
    }

    /**
     * 检测所属模块
     */
    private String detectModule(String filename) {
        if (filename == null) return "root";
        String[] parts = filename.split("/");
        if (parts.length > 1) {
            // 返回第一个目录作为模块名
            return parts[0];
        }
        return "root";
    }

    @Override
    public String toString() {
        return "FileContext{" +
                "filename='" + filename + '\'' +
                ", fileType='" + fileType + '\'' +
                ", changeType='" + changeType + '\'' +
                ", module='" + module + '\'' +
                '}';
    }
}
