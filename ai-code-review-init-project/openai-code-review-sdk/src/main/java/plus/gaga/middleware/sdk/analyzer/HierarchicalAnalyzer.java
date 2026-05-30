package plus.gaga.middleware.sdk.analyzer;

import plus.gaga.middleware.sdk.analyzer.model.CodeAnalysisResult;
import plus.gaga.middleware.sdk.analyzer.model.ChangeSummary;
import plus.gaga.middleware.sdk.analyzer.model.RiskItem;
import plus.gaga.middleware.sdk.analyzer.model.ReviewSuggestion;
import plus.gaga.middleware.sdk.context.ContextCollector.FullContext;
import plus.gaga.middleware.sdk.context.FileContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;
import java.util.stream.Collectors;

/**
 * 分层分析器 - 支持多层次代码分析
 * 1. 单文件分析：分析每个文件的变更
 * 2. 模块分析：分析相关文件的关联影响
 * 3. 全局分析：分析整个 PR 的架构影响
 */
public class HierarchicalAnalyzer {

    private final CodeAnalyzer codeAnalyzer;

    public HierarchicalAnalyzer(String apiKeySecret) {
        this.codeAnalyzer = new CodeAnalyzer(apiKeySecret);
    }

    /**
     * 执行智能分析（自动选择策略）
     * - 小 PR（<=3个文件）：直接全局分析，速度快
     * - 大 PR（>3个文件）：分层分析，更全面
     */
    public LayeredAnalysisResult analyzeSmart(FullContext context) throws Exception {
        int fileCount = context.getFileContexts() != null ? context.getFileContexts().size() : 0;

        if (fileCount <= 3) {
            System.out.println("小 PR 检测（" + fileCount + " 个文件），使用快速模式");
            return analyzeQuick(context);
        } else {
            System.out.println("大 PR 检测（" + fileCount + " 个文件），使用分层模式");
            return analyzeLayered(context);
        }
    }

    /**
     * 快速模式 - 只做全局分析
     */
    private LayeredAnalysisResult analyzeQuick(FullContext context) throws Exception {
        long startTime = System.currentTimeMillis();
        LayeredAnalysisResult result = new LayeredAnalysisResult();

        String prContext = context.buildSummary();
        String prUrl = context.getPrInfo() != null ? context.getPrInfo().getHtmlUrl() : "";
        String prTitle = context.getPrInfo() != null ? context.getPrInfo().getTitle() : "";
        String prAuthor = context.getPrInfo() != null && context.getPrInfo().getUser() != null
                ? context.getPrInfo().getUser().getLogin() : "unknown";

        String fullDiff = buildFullDiff(context);
        CodeAnalysisResult globalResult = codeAnalyzer.analyze(prUrl, prTitle, prAuthor, prContext, fullDiff);
        result.setGlobalResult(globalResult);
        result.setFileResults(new ArrayList<>());
        result.setModuleResults(new ArrayList<>());

        long endTime = System.currentTimeMillis();
        result.setTotalAnalysisTime(endTime - startTime);
        System.out.println("快速分析完成，耗时: " + (endTime - startTime) + "ms");
        return result;
    }

    /**
     * 分层模式 - 并行执行三层分析
     */
    private LayeredAnalysisResult analyzeLayered(FullContext context) throws Exception {
        long startTime = System.currentTimeMillis();
        LayeredAnalysisResult result = new LayeredAnalysisResult();

        String prContext = context.buildSummary();
        String prUrl = context.getPrInfo() != null ? context.getPrInfo().getHtmlUrl() : "";
        String prTitle = context.getPrInfo() != null ? context.getPrInfo().getTitle() : "";
        String prAuthor = context.getPrInfo() != null && context.getPrInfo().getUser() != null
                ? context.getPrInfo().getUser().getLogin() : "unknown";

        // 使用线程池并行执行
        ExecutorService executor = Executors.newFixedThreadPool(3);
        try {
            // 并行提交三个任务
            Future<List<FileAnalysisResult>> fileFuture = executor.submit(() -> {
                System.out.println("=== 第一层：单文件分析 ===");
                return analyzeFiles(context, prContext);
            });

            Future<CodeAnalysisResult> globalFuture = executor.submit(() -> {
                System.out.println("=== 第三层：全局分析 ===");
                String fullDiff = buildFullDiff(context);
                return codeAnalyzer.analyze(prUrl, prTitle, prAuthor, prContext, fullDiff);
            });

            // 等待单文件分析完成（模块分析依赖它）
            try {
                List<FileAnalysisResult> fileResults = fileFuture.get(300, TimeUnit.SECONDS);
                result.setFileResults(fileResults);
            } catch (TimeoutException e) {
                System.out.println("文件分析超时，跳过");
            }

            // 模块分析（在单文件分析之后）
            List<FileAnalysisResult> fileResults = result.getFileResults();
            if (fileResults != null && !fileResults.isEmpty()) {
                System.out.println("=== 第二层：模块分析 ===");
                List<ModuleAnalysisResult> moduleResults = analyzeModules(context, prContext, fileResults);
                result.setModuleResults(moduleResults);
            }

            // 等待全局分析完成
            try {
                CodeAnalysisResult globalResult = globalFuture.get(300, TimeUnit.SECONDS);
                result.setGlobalResult(globalResult);
            } catch (TimeoutException e) {
                System.out.println("全局分析超时，跳过");
            }

        } finally {
            executor.shutdown();
        }

        long endTime = System.currentTimeMillis();
        result.setTotalAnalysisTime(endTime - startTime);
        System.out.println("分层分析完成，总耗时: " + (endTime - startTime) + "ms");
        return result;
    }

    /**
     * 文件分析（合并分析，减少 API 调用次数）
     */
    private List<FileAnalysisResult> analyzeFiles(FullContext context, String prContext) throws Exception {
        List<FileAnalysisResult> results = new ArrayList<>();
        List<FileContext> files = context.getFileContexts();

        if (files == null || files.isEmpty()) {
            return results;
        }

        // 过滤出有 patch 的文件
        List<FileContext> filesToAnalyze = new ArrayList<>();
        for (FileContext fc : files) {
            if (fc.getPatch() != null && !fc.getPatch().isEmpty()) {
                filesToAnalyze.add(fc);
            }
        }

        if (filesToAnalyze.isEmpty()) {
            return results;
        }

        System.out.println("  合并分析 " + filesToAnalyze.size() + " 个文件...");

        // 合并所有文件的 diff
        StringBuilder mergedDiff = new StringBuilder();
        for (FileContext fc : filesToAnalyze) {
            mergedDiff.append("--- a/").append(fc.getFilename()).append("\n");
            mergedDiff.append("+++ b/").append(fc.getFilename()).append("\n");
            mergedDiff.append(fc.getPatch()).append("\n\n");
        }

        // 构建文件列表信息
        StringBuilder fileList = new StringBuilder();
        for (int i = 0; i < filesToAnalyze.size(); i++) {
            fileList.append(i + 1).append(". ").append(filesToAnalyze.get(i).getFilename());
            if (i < filesToAnalyze.size() - 1) {
                fileList.append("\n");
            }
        }

        try {
            // 一次性分析所有文件
            CodeAnalysisResult mergedResult = codeAnalyzer.analyze(
                    "", "多个文件变更 (" + filesToAnalyze.size() + " 个文件)", "",
                    prContext + "\n## 变更文件列表\n" + fileList.toString(),
                    mergedDiff.toString()
            );

            // 为每个文件创建分析结果
            for (FileContext fc : filesToAnalyze) {
                FileAnalysisResult far = new FileAnalysisResult();
                far.setFilename(fc.getFilename());
                far.setModule(fc.getModule());
                far.setResult(mergedResult);
                results.add(far);
            }

            System.out.println("  合并分析完成: " + results.size() + " 个文件");
        } catch (Exception e) {
            System.out.println("  合并分析失败: " + e.getMessage());
        }

        return results;
    }

    /**
     * 模块分析
     */
    private List<ModuleAnalysisResult> analyzeModules(FullContext context, String prContext,
                                                       List<FileAnalysisResult> fileResults) throws Exception {
        List<ModuleAnalysisResult> results = new ArrayList<>();
        Map<String, List<FileContext>> moduleFiles = context.getModuleFiles();

        if (moduleFiles == null || moduleFiles.isEmpty()) {
            return results;
        }

        for (Map.Entry<String, List<FileContext>> entry : moduleFiles.entrySet()) {
            String moduleName = entry.getKey();
            List<FileContext> files = entry.getValue();

            // 只分析有多个文件变更的模块
            if (files.size() < 2) {
                System.out.println("  跳过模块 " + moduleName + "（只有 1 个文件变更）");
                continue;
            }

            System.out.println("  分析模块: " + moduleName + " (" + files.size() + " 个文件)");

            // 合并模块内所有文件的 diff
            StringBuilder moduleDiff = new StringBuilder();
            for (FileContext fc : files) {
                if (fc.getPatch() != null && !fc.getPatch().isEmpty()) {
                    moduleDiff.append("--- a/").append(fc.getFilename()).append("\n");
                    moduleDiff.append("+++ b/").append(fc.getFilename()).append("\n");
                    moduleDiff.append(fc.getPatch()).append("\n\n");
                }
            }

            try {
                String moduleContext = prContext + "\n## 当前分析模块\n- 模块名: " + moduleName
                        + "\n- 变更文件数: " + files.size() + "\n";

                CodeAnalysisResult moduleResult = codeAnalyzer.analyze(
                        "", "模块: " + moduleName, "",
                        moduleContext, moduleDiff.toString()
                );

                ModuleAnalysisResult mar = new ModuleAnalysisResult();
                mar.setModuleName(moduleName);
                mar.setFileCount(files.size());
                mar.setResult(moduleResult);
                results.add(mar);
            } catch (Exception e) {
                System.out.println("  模块分析失败: " + e.getMessage());
            }
        }

        return results;
    }

    /**
     * 构建完整 diff
     */
    private String buildFullDiff(FullContext context) {
        StringBuilder diff = new StringBuilder();
        if (context.getFileContexts() != null) {
            for (FileContext fc : context.getFileContexts()) {
                diff.append("--- a/").append(fc.getFilename()).append("\n");
                diff.append("+++ b/").append(fc.getFilename()).append("\n");
                if (fc.getPatch() != null) {
                    diff.append(fc.getPatch()).append("\n");
                }
                diff.append("\n");
            }
        }
        return diff.toString().trim();
    }

    /**
     * 分层分析结果
     */
    public static class LayeredAnalysisResult {
        private List<FileAnalysisResult> fileResults;     // 单文件分析结果
        private List<ModuleAnalysisResult> moduleResults; // 模块分析结果
        private CodeAnalysisResult globalResult;          // 全局分析结果
        private long totalAnalysisTime;

        public List<FileAnalysisResult> getFileResults() {
            return fileResults;
        }

        public void setFileResults(List<FileAnalysisResult> fileResults) {
            this.fileResults = fileResults;
        }

        public List<ModuleAnalysisResult> getModuleResults() {
            return moduleResults;
        }

        public void setModuleResults(List<ModuleAnalysisResult> moduleResults) {
            this.moduleResults = moduleResults;
        }

        public CodeAnalysisResult getGlobalResult() {
            return globalResult;
        }

        public void setGlobalResult(CodeAnalysisResult globalResult) {
            this.globalResult = globalResult;
        }

        public long getTotalAnalysisTime() {
            return totalAnalysisTime;
        }

        public void setTotalAnalysisTime(long totalAnalysisTime) {
            this.totalAnalysisTime = totalAnalysisTime;
        }

        /**
         * 格式化为 Markdown
         */
        public String toMarkdown() {
            StringBuilder md = new StringBuilder();

            md.append("# 代码审查报告（分层分析）\n\n");
            md.append("总分析耗时: ").append(totalAnalysisTime).append("ms\n\n");

            boolean hasContent = false;

            // 全局分析
            if (globalResult != null) {
                md.append("---\n\n");
                md.append(CodeAnalyzer.formatToMarkdown(globalResult));
                hasContent = true;
            }

            // 模块分析
            if (moduleResults != null && !moduleResults.isEmpty()) {
                md.append("---\n\n## 模块分析\n\n");
                for (ModuleAnalysisResult mar : moduleResults) {
                    md.append("### 模块: ").append(mar.getModuleName())
                            .append(" (").append(mar.getFileCount()).append(" 个文件)\n\n");
                    md.append(formatAnalysisResult(mar.getResult()));
                    md.append("\n");
                }
                hasContent = true;
            }

            // 单文件分析
            if (fileResults != null && !fileResults.isEmpty()) {
                md.append("---\n\n## 文件分析\n\n");
                for (FileAnalysisResult far : fileResults) {
                    md.append("### 文件: ").append(far.getFilename()).append("\n\n");
                    md.append(formatAnalysisResult(far.getResult()));
                    md.append("\n");
                }
                hasContent = true;
            }

            if (!hasContent) {
                md.append("**分析超时，未获取到完整结果。请重试或减少文件数量。**\n");
            }

            return md.toString();
        }

        private String formatAnalysisResult(CodeAnalysisResult result) {
            if (result == null) return "";

            StringBuilder sb = new StringBuilder();

            // 变更总结
            ChangeSummary summary = result.getChangeSummary();
            if (summary != null) {
                sb.append("**变更总结**: ").append(summary.getSummary()).append("\n\n");
            }

            // 风险
            List<RiskItem> risks = result.getRisks();
            if (risks != null && !risks.isEmpty()) {
                sb.append("**风险**:\n");
                for (RiskItem risk : risks) {
                    sb.append("- [").append(risk.getLevel()).append("] ")
                            .append(risk.getDescription());
                    if (risk.getLocation() != null) {
                        sb.append(" (`").append(risk.getLocation()).append("`)");
                    }
                    sb.append("\n");
                }
                sb.append("\n");
            }

            // 建议
            List<ReviewSuggestion> suggestions = result.getSuggestions();
            if (suggestions != null && !suggestions.isEmpty()) {
                sb.append("**建议**:\n");
                for (ReviewSuggestion sug : suggestions) {
                    sb.append("- [").append(sug.getPriority()).append("] ")
                            .append(sug.getContent()).append("\n");
                }
                sb.append("\n");
            }

            return sb.toString();
        }
    }

    /**
     * 单文件分析结果
     */
    public static class FileAnalysisResult {
        private String filename;
        private String module;
        private CodeAnalysisResult result;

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

        public CodeAnalysisResult getResult() {
            return result;
        }

        public void setResult(CodeAnalysisResult result) {
            this.result = result;
        }
    }

    /**
     * 模块分析结果
     */
    public static class ModuleAnalysisResult {
        private String moduleName;
        private int fileCount;
        private CodeAnalysisResult result;

        public String getModuleName() {
            return moduleName;
        }

        public void setModuleName(String moduleName) {
            this.moduleName = moduleName;
        }

        public int getFileCount() {
            return fileCount;
        }

        public void setFileCount(int fileCount) {
            this.fileCount = fileCount;
        }

        public CodeAnalysisResult getResult() {
            return result;
        }

        public void setResult(CodeAnalysisResult result) {
            this.result = result;
        }
    }
}
