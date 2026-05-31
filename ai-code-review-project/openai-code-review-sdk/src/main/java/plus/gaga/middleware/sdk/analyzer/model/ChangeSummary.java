package plus.gaga.middleware.sdk.analyzer.model;

import java.util.List;

/**
 * 变更总结
 */
public class ChangeSummary {

    private String purpose;         // 变更目的
    private String impact;          // 影响范围
    private String changeType;      // 变更类型（bugfix/feature/refactor/docs/config）
    private String summary;         // 一句话总结
    private List<FileChange> fileChanges;  // 文件变更列表

    public ChangeSummary() {
    }

    public ChangeSummary(String purpose, String impact, String changeType, String summary, List<FileChange> fileChanges) {
        this.purpose = purpose;
        this.impact = impact;
        this.changeType = changeType;
        this.summary = summary;
        this.fileChanges = fileChanges;
    }

    /**
     * 文件变更信息
     */
    public static class FileChange {
        private String filename;    // 文件名
        private String module;      // 所属模块
        private String description; // 变更描述

        public FileChange() {
        }

        public FileChange(String filename, String module, String description) {
            this.filename = filename;
            this.module = module;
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

        public String getDescription() {
            return description;
        }

        public void setDescription(String description) {
            this.description = description;
        }

        @Override
        public String toString() {
            return "FileChange{" +
                    "filename='" + filename + '\'' +
                    ", module='" + module + '\'' +
                    ", description='" + description + '\'' +
                    '}';
        }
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

    public List<FileChange> getFileChanges() {
        return fileChanges;
    }

    public void setFileChanges(List<FileChange> fileChanges) {
        this.fileChanges = fileChanges;
    }

    @Override
    public String toString() {
        return "ChangeSummary{" +
                "purpose='" + purpose + '\'' +
                ", impact='" + impact + '\'' +
                ", changeType='" + changeType + '\'' +
                ", summary='" + summary + '\'' +
                ", fileChanges=" + fileChanges +
                '}';
    }
}
