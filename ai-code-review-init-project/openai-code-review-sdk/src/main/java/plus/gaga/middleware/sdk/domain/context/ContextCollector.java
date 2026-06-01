package plus.gaga.middleware.sdk.domain.context;

import plus.gaga.middleware.sdk.domain.github.FileChange;
import plus.gaga.middleware.sdk.domain.github.GitHubApiClient;
import plus.gaga.middleware.sdk.domain.github.PullRequestInfo;
import plus.gaga.middleware.sdk.domain.github.ReviewComment;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 上下文收集器 - 收集 PR 相关的完整上下文信息
 */
public class ContextCollector {

    private final GitHubApiClient gitHubClient;
    private final String owner;
    private final String repo;
    private final int prNumber;

    public ContextCollector(GitHubApiClient gitHubClient, String owner, String repo, int prNumber) {
        this.gitHubClient = gitHubClient;
        this.owner = owner;
        this.repo = repo;
        this.prNumber = prNumber;
    }

    /**
     * 收集完整的上下文信息
     */
    public FullContext collect() throws Exception {
        FullContext context = new FullContext();

        System.out.println("收集上下文信息...");

        // 1. 获取 PR 基本信息
        System.out.println("  获取 PR 信息...");
        PullRequestInfo prInfo = gitHubClient.getPullRequest(owner, repo, prNumber);
        context.setPrInfo(prInfo);

        // 2. 获取文件变更
        System.out.println("  获取文件变更...");
        List<FileChange> fileChanges = gitHubClient.getPRFiles(owner, repo, prNumber);
        List<FileContext> fileContexts = fileChanges.stream()
                .map(this::convertToFileContext)
                .collect(Collectors.toList());
        context.setFileContexts(fileContexts);

        // 3. 获取评审评论
        System.out.println("  获取评审评论...");
        List<ReviewComment> comments = gitHubClient.getPRComments(owner, repo, prNumber);
        context.setComments(comments);

        // 4. 构建项目上下文（基于文件变更推断）
        ProjectContext projectContext = buildProjectContext(fileChanges);
        context.setProjectContext(projectContext);

        // 5. 按模块分组文件
        Map<String, List<FileContext>> moduleFiles = fileContexts.stream()
                .collect(Collectors.groupingBy(FileContext::getModule));
        context.setModuleFiles(moduleFiles);

        System.out.println("  上下文收集完成");
        return context;
    }

    /**
     * 将 FileChange 转换为 FileContext
     */
    private FileContext convertToFileContext(FileChange change) {
        FileContext fc = new FileContext(change.getFilename(), change.getPatch(), change.getStatus());
        fc.setAdditions(change.getAdditions());
        fc.setDeletions(change.getDeletions());
        return fc;
    }

    /**
     * 基于文件变更构建项目上下文
     */
    private ProjectContext buildProjectContext(List<FileChange> fileChanges) {
        ProjectContext pc = new ProjectContext();
        pc.setProjectName(owner + "/" + repo);

        // 分析文件类型，推断主要语言
        Map<String, Integer> languageCount = new HashMap<>();
        for (FileChange change : fileChanges) {
            String lang = detectLanguage(change.getFilename());
            languageCount.merge(lang, 1, Integer::sum);
        }
        String primaryLanguage = languageCount.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse("unknown");
        pc.setLanguage(primaryLanguage);

        return pc;
    }

    /**
     * 检测编程语言
     */
    private String detectLanguage(String filename) {
        if (filename == null) return "unknown";
        String lower = filename.toLowerCase();
        if (lower.endsWith(".java")) return "Java";
        if (lower.endsWith(".py")) return "Python";
        if (lower.endsWith(".js")) return "JavaScript";
        if (lower.endsWith(".ts")) return "TypeScript";
        if (lower.endsWith(".go")) return "Go";
        if (lower.endsWith(".rs")) return "Rust";
        if (lower.endsWith(".cpp") || lower.endsWith(".c")) return "C/C++";
        if (lower.endsWith(".rb")) return "Ruby";
        if (lower.endsWith(".php")) return "PHP";
        if (lower.endsWith(".swift")) return "Swift";
        if (lower.endsWith(".kt")) return "Kotlin";
        return "other";
    }

    /**
     * 完整上下文信息
     */
    public static class FullContext {
        private PullRequestInfo prInfo;
        private List<FileContext> fileContexts;
        private List<ReviewComment> comments;
        private ProjectContext projectContext;
        private Map<String, List<FileContext>> moduleFiles;

        public PullRequestInfo getPrInfo() {
            return prInfo;
        }

        public void setPrInfo(PullRequestInfo prInfo) {
            this.prInfo = prInfo;
        }

        public List<FileContext> getFileContexts() {
            return fileContexts;
        }

        public void setFileContexts(List<FileContext> fileContexts) {
            this.fileContexts = fileContexts;
        }

        public List<ReviewComment> getComments() {
            return comments;
        }

        public void setComments(List<ReviewComment> comments) {
            this.comments = comments;
        }

        public ProjectContext getProjectContext() {
            return projectContext;
        }

        public void setProjectContext(ProjectContext projectContext) {
            this.projectContext = projectContext;
        }

        public Map<String, List<FileContext>> getModuleFiles() {
            return moduleFiles;
        }

        public void setModuleFiles(Map<String, List<FileContext>> moduleFiles) {
            this.moduleFiles = moduleFiles;
        }

        /**
         * 获取变更文件数量
         */
        public int getChangedFileCount() {
            return fileContexts != null ? fileContexts.size() : 0;
        }

        /**
         * 获取变更模块列表
         */
        public List<String> getChangedModules() {
            return moduleFiles != null ? new ArrayList<>(moduleFiles.keySet()) : new ArrayList<>();
        }

        /**
         * 构建上下文摘要（用于 AI 分析）
         */
        public String buildSummary() {
            StringBuilder sb = new StringBuilder();

            // PR 信息
            if (prInfo != null) {
                sb.append("## PR 信息\n");
                sb.append("- 地址: ").append(prInfo.getHtmlUrl() != null ? prInfo.getHtmlUrl() : "unknown").append("\n");
                sb.append("- 标题: ").append(prInfo.getTitle()).append("\n");
                sb.append("- 作者: ").append(prInfo.getUser() != null ? prInfo.getUser().getLogin() : "unknown").append("\n");
                if (prInfo.getBody() != null && !prInfo.getBody().isEmpty()) {
                    sb.append("- 描述: ").append(prInfo.getBody()).append("\n");
                }
                sb.append("\n");
            }

            // 项目信息
            if (projectContext != null) {
                sb.append("## 项目信息\n");
                sb.append(projectContext.getSummary());
                sb.append("\n");
            }

            // 变更统计
            sb.append("## 变更统计\n");
            sb.append("- 变更文件数: ").append(getChangedFileCount()).append("\n");
            sb.append("- 涉及模块: ").append(String.join(", ", getChangedModules())).append("\n\n");

            // 文件列表
            sb.append("## 变更文件\n");
            if (fileContexts != null) {
                for (FileContext fc : fileContexts) {
                    sb.append("- ").append(fc.getFilename())
                            .append(" (").append(fc.getChangeType()).append(")")
                            .append(" +").append(fc.getAdditions())
                            .append(" -").append(fc.getDeletions())
                            .append("\n");
                }
            }

            return sb.toString();
        }
    }
}
