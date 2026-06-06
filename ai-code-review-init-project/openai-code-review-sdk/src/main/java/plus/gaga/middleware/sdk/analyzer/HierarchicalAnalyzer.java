package plus.gaga.middleware.sdk.analyzer;

import plus.gaga.middleware.sdk.analyzer.model.CodeAnalysisResult;
import plus.gaga.middleware.sdk.analyzer.model.ChangeSummary;
import plus.gaga.middleware.sdk.analyzer.model.RiskItem;
import plus.gaga.middleware.sdk.analyzer.model.ReviewSuggestion;
import plus.gaga.middleware.sdk.domain.context.ContextCollector.FullContext;
import plus.gaga.middleware.sdk.domain.context.FileContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;

/**
 * 分层分析器 - 支持多层次代码分析
 * 1. 单文件分析：分析每个文件的变更
 * 2. 模块分析：分析相关文件的关联影响
 * 3. 全局分析：分析整个 PR 的架构影响
 */
public class HierarchicalAnalyzer {

    private static final ExecutorService CODE_ANALYZER_EXECUTOR = new ThreadPoolExecutor(
            6, 12, 60L, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(50),
            new ThreadPoolExecutor.CallerRunsPolicy()
    );

    private final CodeAnalyzer codeAnalyzer;

    public HierarchicalAnalyzer(String apiKeySecret) {
        this.codeAnalyzer = new CodeAnalyzer(apiKeySecret);
    }

    /**
     * 执行智能分析（自动选择策略）
     */
    public LayeredAnalysisResult analyzeSmart(FullContext context) throws Exception {
        int fileCount = context.getFileContexts() != null ? context.getFileContexts().size() : 0;
        System.out.println("[分析] PR 包含 " + fileCount + " 个文件，使用快速模式");
        return analyzeQuick(context);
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

        // 构建 diff
        long diffStart = System.currentTimeMillis();
        String fullDiff = buildFullDiff(context);
        long diffEnd = System.currentTimeMillis();
        System.out.println("[快速模式] Diff 构建完成，耗时: " + (diffEnd - diffStart) + "ms，diff 长度: " + fullDiff.length() + " 字符");

        // 全局分析
        System.out.println("[快速模式] 开始全局分析...");
        CodeAnalysisResult globalResult = codeAnalyzer.analyze(prUrl, prTitle, prAuthor, prContext, fullDiff);
        result.setGlobalResult(globalResult);
        result.setFileResults(new ArrayList<>());
        result.setModuleResults(new ArrayList<>());

        long endTime = System.currentTimeMillis();
        result.setTotalAnalysisTime(endTime - startTime);
        System.out.println("[快速模式] 全部完成，总耗时: " + (endTime - startTime) + "ms");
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
            // 并行提交第一层和第三层
            Future<List<FileAnalysisResult>> fileFuture = executor.submit(() -> {
                System.out.println("=== [第一层] 单文件分析 开始 ===");
                long layerStart = System.currentTimeMillis();
                List<FileAnalysisResult> r = analyzeFiles(context, prContext);
                System.out.println("=== [第一层] 单文件分析 完成，耗时: " + (System.currentTimeMillis() - layerStart) + "ms ===");
                return r;
            });

            Future<CodeAnalysisResult> globalFuture = executor.submit(() -> {
                System.out.println("=== [第三层] 全局分析 开始 ===");
                long layerStart = System.currentTimeMillis();

                long diffStart = System.currentTimeMillis();
                String fullDiff = buildFullDiff(context);
                System.out.println("[第三层] Diff 构建完成，耗时: " + (System.currentTimeMillis() - diffStart) + "ms，diff 长度: " + fullDiff.length() + " 字符");

                CodeAnalysisResult r = codeAnalyzer.analyze(prUrl, prTitle, prAuthor, prContext, fullDiff);
                System.out.println("=== [第三层] 全局分析 完成，耗时: " + (System.currentTimeMillis() - layerStart) + "ms ===");
                return r;
            });

            // 等待第一层完成
            System.out.println("[调度] 等待第一层完成...");
            long waitFileStart = System.currentTimeMillis();
            try {
                List<FileAnalysisResult> fileResults = fileFuture.get(300, TimeUnit.SECONDS);
                result.setFileResults(fileResults);
                System.out.println("[调度] 第一层完成，等待耗时: " + (System.currentTimeMillis() - waitFileStart) + "ms");
            } catch (TimeoutException e) {
                System.out.println("[调度] 文件分析超时，跳过");
            }

            // 第二层：模块分析（依赖第一层）
            List<FileAnalysisResult> fileResults = result.getFileResults();
            if (fileResults != null && !fileResults.isEmpty()) {
                System.out.println("=== [第二层] 模块分析 开始 ===");
                long moduleStart = System.currentTimeMillis();
                List<ModuleAnalysisResult> moduleResults = analyzeModules(context, prContext, fileResults);
                result.setModuleResults(moduleResults);
                System.out.println("=== [第二层] 模块分析 完成，耗时: " + (System.currentTimeMillis() - moduleStart) + "ms ===");
            }

            // 等待第三层完成
            System.out.println("[调度] 等待第三层完成...");
            long waitGlobalStart = System.currentTimeMillis();
            try {
                CodeAnalysisResult globalResult = globalFuture.get(300, TimeUnit.SECONDS);
                result.setGlobalResult(globalResult);
                System.out.println("[调度] 第三层完成，等待耗时: " + (System.currentTimeMillis() - waitGlobalStart) + "ms");
            } catch (TimeoutException e) {
                System.out.println("[调度] 全局分析超时，跳过");
            }

        } finally {
            executor.shutdown();
        }

        long endTime = System.currentTimeMillis();
        result.setTotalAnalysisTime(endTime - startTime);
        System.out.println("[分层模式] 全部完成，总耗时: " + (endTime - startTime) + "ms");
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

        System.out.println("[第一层] 需要分析 " + filesToAnalyze.size() + " 个文件");

        // 合并所有文件的 diff
        long mergeStart = System.currentTimeMillis();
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
        long mergeEnd = System.currentTimeMillis();
        System.out.println("[第一层] Diff 合并完成，耗时: " + (mergeEnd - mergeStart) + "ms，合并后长度: " + mergedDiff.length() + " 字符");

        try {
            // 一次性分析所有文件
            System.out.println("[第一层] 开始调用 AI 分析...");
            long aiStart = System.currentTimeMillis();
            CodeAnalysisResult mergedResult = codeAnalyzer.analyze(
                    "", "多个文件变更 (" + filesToAnalyze.size() + " 个文件)", "",
                    prContext + "\n## 变更文件列表\n" + fileList.toString(),
                    mergedDiff.toString()
            );
            System.out.println("[第一层] AI 分析完成，耗时: " + (System.currentTimeMillis() - aiStart) + "ms");

            // 为每个文件创建分析结果
            for (FileContext fc : filesToAnalyze) {
                FileAnalysisResult far = new FileAnalysisResult();
                far.setFilename(fc.getFilename());
                far.setModule(fc.getModule());
                far.setResult(mergedResult);
                results.add(far);
            }

            System.out.println("[第一层] 合并分析完成: " + results.size() + " 个文件");
        } catch (Exception e) {
            System.out.println("[第一层] 合并分析失败: " + e.getMessage());
        }

        return results;
    }

    /**
     * 模块分析（并行分析所有模块，跳过与第一层重复的模块）
     */
    private List<ModuleAnalysisResult> analyzeModules(FullContext context, String prContext,
                                                       List<FileAnalysisResult> fileResults) throws Exception {
        Map<String, List<FileContext>> moduleFiles = context.getModuleFiles();
        if (moduleFiles == null || moduleFiles.isEmpty()) {
            return new ArrayList<>();
        }

        // 收集第一层分析的文件名集合，用于去重
        java.util.Set<String> firstLayerFilenames = new java.util.HashSet<>();
        if (fileResults != null) {
            for (FileAnalysisResult far : fileResults) {
                firstLayerFilenames.add(far.getFilename());
            }
        }

        // 收集需要分析的模块，跳过与第一层完全重复的
        List<Map.Entry<String, List<FileContext>>> modulesToAnalyze = new ArrayList<>();
        List<ModuleAnalysisResult> reusedResults = new ArrayList<>();
        for (Map.Entry<String, List<FileContext>> entry : moduleFiles.entrySet()) {
            if (entry.getValue().size() < 2) {
                System.out.println("[第二层] 跳过模块 " + entry.getKey() + "（只有 1 个文件变更）");
                continue;
            }

            // 检查模块文件是否与第一层完全一样
            java.util.Set<String> moduleFilenames = new java.util.HashSet<>();
            for (FileContext fc : entry.getValue()) {
                moduleFilenames.add(fc.getFilename());
            }

            if (moduleFilenames.equals(firstLayerFilenames)) {
                System.out.println("[第二层] 模块 " + entry.getKey() + " 文件与第一层完全一致，复用结果（省去 1 次 AI 调用）");
                ModuleAnalysisResult reused = new ModuleAnalysisResult();
                reused.setModuleName(entry.getKey());
                reused.setFileCount(entry.getValue().size());
                // 复用第一层的结果（取第一个文件的结果，它们共享同一个分析结果）
                reused.setResult(fileResults.get(0).getResult());
                reusedResults.add(reused);
            } else {
                modulesToAnalyze.add(entry);
            }
        }

        List<ModuleAnalysisResult> results = new ArrayList<>(reusedResults);

        if (modulesToAnalyze.isEmpty()) {
            System.out.println("[第二层] 所有模块均与第一层重复，无需额外分析");
            return results;
        }

        System.out.println("[第二层] 需要额外分析 " + modulesToAnalyze.size() + " 个模块（已复用 " + reusedResults.size() + " 个）...");

        // 并行提交所有模块分析
        List<CompletableFuture<ModuleAnalysisResult>> futures = new ArrayList<>();
        for (Map.Entry<String, List<FileContext>> entry : modulesToAnalyze) {
            String moduleName = entry.getKey();
            List<FileContext> files = entry.getValue();

            CompletableFuture<ModuleAnalysisResult> future = CompletableFuture.supplyAsync(() -> {
                try {
                    long moduleStart = System.currentTimeMillis();
                    System.out.println("[第二层] 开始分析模块: " + moduleName + " (" + files.size() + " 个文件)");

                    long diffStart = System.currentTimeMillis();
                    StringBuilder moduleDiff = new StringBuilder();
                    for (FileContext fc : files) {
                        if (fc.getPatch() != null && !fc.getPatch().isEmpty()) {
                            moduleDiff.append("--- a/").append(fc.getFilename()).append("\n");
                            moduleDiff.append("+++ b/").append(fc.getFilename()).append("\n");
                            moduleDiff.append(fc.getPatch()).append("\n\n");
                        }
                    }
                    System.out.println("[第二层] 模块 " + moduleName + " Diff 合并完成，耗时: " + (System.currentTimeMillis() - diffStart) + "ms，长度: " + moduleDiff.length() + " 字符");

                    String moduleContext = prContext + "\n## 当前分析模块\n- 模块名: " + moduleName
                            + "\n- 变更文件数: " + files.size() + "\n";

                    long aiStart = System.currentTimeMillis();
                    CodeAnalysisResult moduleResult = codeAnalyzer.analyze(
                            "", "模块: " + moduleName, "", moduleContext, moduleDiff.toString());
                    System.out.println("[第二层] 模块 " + moduleName + " AI 分析完成，耗时: " + (System.currentTimeMillis() - aiStart) + "ms");

                    ModuleAnalysisResult mar = new ModuleAnalysisResult();
                    mar.setModuleName(moduleName);
                    mar.setFileCount(files.size());
                    mar.setResult(moduleResult);

                    System.out.println("[第二层] 模块 " + moduleName + " 全部完成，总耗时: " + (System.currentTimeMillis() - moduleStart) + "ms");
                    return mar;
                } catch (Exception e) {
                    throw new CompletionException(e);
                }
            }, CODE_ANALYZER_EXECUTOR);
            futures.add(future);
        }

        // 等待全部完成
        for (CompletableFuture<ModuleAnalysisResult> future : futures) {
            try {
                results.add(future.get(180, TimeUnit.SECONDS));
            } catch (Exception e) {
                System.out.println("[第二层] 模块分析失败: " + e.getMessage());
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
        private List<FileAnalysisResult> fileResults;
        private List<ModuleAnalysisResult> moduleResults;
        private CodeAnalysisResult globalResult;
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

        public String toMarkdown() {
            StringBuilder md = new StringBuilder();

            md.append("# 代码审查报告（分层分析）\n\n");
            md.append("总分析耗时: ").append(totalAnalysisTime).append("ms\n\n");

            boolean hasContent = false;

            if (globalResult != null) {
                md.append("---\n\n");
                md.append(CodeAnalyzer.formatToMarkdown(globalResult));
                hasContent = true;
            }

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

            ChangeSummary summary = result.getChangeSummary();
            if (summary != null) {
                sb.append("**变更总结**: ").append(summary.getSummary()).append("\n\n");
            }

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
