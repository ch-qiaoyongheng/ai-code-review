package plus.gaga.middleware.sdk.analyzer;

import com.alibaba.fastjson2.JSON;
import plus.gaga.middleware.sdk.analyzer.model.*;

import java.util.List;
import java.util.concurrent.*;

/**
 * 代码分析器 - 核心协调器，协调各个分析模块
 */
public class CodeAnalyzer {

    private final AiClient aiClient;
    private final ChangeSummarizer changeSummarizer;
    private final RiskDetector riskDetector;
    private final ReviewSuggester reviewSuggester;

    // 专用线程池，避免使用 ForkJoinPool.commonPool()
    private static final ExecutorService EXECUTOR = new ThreadPoolExecutor(
            6, 12, 60L, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(50),
            new ThreadPoolExecutor.CallerRunsPolicy()
    );

    public CodeAnalyzer(String apiKeySecret) {
        this.aiClient = new AiClient(apiKeySecret);
        this.changeSummarizer = new ChangeSummarizer(aiClient);
        this.riskDetector = new RiskDetector(aiClient);
        this.reviewSuggester = new ReviewSuggester(aiClient);
    }

    public CodeAnalysisResult analyze(String prUrl, String prTitle, String prAuthor,
                                       String prContext, String diffContent) throws Exception {
        long startTime = System.currentTimeMillis();
        System.out.println("[AI] 开始智能分析（CompletableFuture 并行），输入长度: " + diffContent.length() + " 字符");

        // 三个独立任务并行提交
        CompletableFuture<ChangeSummary> summaryFuture = CompletableFuture.supplyAsync(() -> {
            try {
                long t = System.currentTimeMillis();
                System.out.println("[AI] 变更总结 API 调用开始...");
                ChangeSummary result = changeSummarizer.summarize(prContext, diffContent);
                System.out.println("[AI] 变更总结 API 调用完成，耗时: " + (System.currentTimeMillis() - t) + "ms");
                return result;
            } catch (Exception e) {
                throw new CompletionException(e);
            }
        }, EXECUTOR);

        CompletableFuture<List<RiskItem>> riskFuture = CompletableFuture.supplyAsync(() -> {
            try {
                long t = System.currentTimeMillis();
                System.out.println("[AI] 风险检测 API 调用开始...");
                List<RiskItem> result = riskDetector.detect(prContext, diffContent);
                System.out.println("[AI] 风险检测 API 调用完成，耗时: " + (System.currentTimeMillis() - t) + "ms");
                return result;
            } catch (Exception e) {
                throw new CompletionException(e);
            }
        }, EXECUTOR);

        CompletableFuture<List<ReviewSuggestion>> suggestFuture = CompletableFuture.supplyAsync(() -> {
            try {
                long t = System.currentTimeMillis();
                System.out.println("[AI] 生成建议 API 调用开始...");
                List<ReviewSuggestion> result = reviewSuggester.suggest(prContext, diffContent);
                System.out.println("[AI] 生成建议 API 调用完成，耗时: " + (System.currentTimeMillis() - t) + "ms");
                return result;
            } catch (Exception e) {
                throw new CompletionException(e);
            }
        }, EXECUTOR);

        // 等待全部完成，统一异常处理
        try {
            CompletableFuture.allOf(summaryFuture, riskFuture, suggestFuture)
                    .get(120, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            throw new RuntimeException("AI 分析超时（120秒）", e);
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException) {
                throw (RuntimeException) cause;
            }
            throw new RuntimeException("AI 分析失败", cause);
        }

        long endTime = System.currentTimeMillis();
        System.out.println("[AI] 三项分析全部完成，总耗时: " + (endTime - startTime) + "ms（取最慢的 API 调用）");

        CodeAnalysisResult result = new CodeAnalysisResult();
        result.setPrUrl(prUrl);
        result.setPrTitle(prTitle);
        result.setPrAuthor(prAuthor);
        result.setChangeSummary(summaryFuture.get());
        result.setRisks(riskFuture.get());
        result.setSuggestions(suggestFuture.get());
        result.setAnalysisTime(endTime - startTime);
        return result;
    }

    /**
     * 将分析结果格式化为可读的 Markdown 文本
     */
    public static String formatToMarkdown(CodeAnalysisResult result) {
        StringBuilder md = new StringBuilder();

        // 标题
        md.append("# 代码审查报告\n\n");

        // PR 信息
        md.append("## PR 信息\n");
        md.append("- **地址**: ").append(result.getPrUrl()).append("\n");
        md.append("- **标题**: ").append(result.getPrTitle()).append("\n");
        md.append("- **作者**: ").append(result.getPrAuthor()).append("\n");
        md.append("- **分析耗时**: ").append(result.getAnalysisTime()).append("ms\n\n");

        // 变更总结
        ChangeSummary summary = result.getChangeSummary();
        if (summary != null) {
            md.append("## 变更总结\n");
            md.append("- **变更类型**: ").append(summary.getChangeType()).append("\n");
            md.append("- **目的**: ").append(summary.getPurpose()).append("\n");
            md.append("- **影响范围**: ").append(summary.getImpact()).append("\n");
            md.append("- **总结**: ").append(summary.getSummary()).append("\n\n");

            // 文件变更列表
            if (summary.getFileChanges() != null && !summary.getFileChanges().isEmpty()) {
                md.append("### 文件变更详情\n");
                for (ChangeSummary.FileChange fileChange : summary.getFileChanges()) {
                    md.append("- **").append(fileChange.getFilename()).append("**");
                    if (fileChange.getModule() != null && !fileChange.getModule().isEmpty()) {
                        md.append(" (模块: ").append(fileChange.getModule()).append(")");
                    }
                    md.append("\n  ").append(fileChange.getDescription()).append("\n");
                }
                md.append("\n");
            }
        }

        // 风险分析
        md.append("## 风险分析\n");
        List<RiskItem> risks = result.getRisks();
        if (risks == null || risks.isEmpty()) {
            md.append("未发现风险\n\n");
        } else {
            md.append("共发现 ").append(risks.size()).append(" 个风险，").append(result.getRiskSummary()).append("\n\n");
            for (int i = 0; i < risks.size(); i++) {
                RiskItem risk = risks.get(i);
                md.append("### 风险 ").append(i + 1).append(": ").append(risk.getDescription()).append("\n");
                md.append("- **类型**: ").append(risk.getType()).append("\n");
                md.append("- **等级**: ").append(risk.getLevel()).append("\n");
                if (risk.getFilename() != null && !risk.getFilename().isEmpty()) {
                    md.append("- **文件**: ").append(risk.getFilename()).append("\n");
                }
                if (risk.getModule() != null && !risk.getModule().isEmpty()) {
                    md.append("- **模块**: ").append(risk.getModule()).append("\n");
                }
                md.append("- **位置**: ").append(risk.getLocation()).append("\n");
                md.append("- **建议**: ").append(risk.getSuggestion()).append("\n\n");
            }
        }

        // 改进建议
        md.append("## 改进建议\n");
        List<ReviewSuggestion> suggestions = result.getSuggestions();
        if (suggestions == null || suggestions.isEmpty()) {
            md.append("暂无改进建议\n\n");
        } else {
            for (int i = 0; i < suggestions.size(); i++) {
                ReviewSuggestion suggestion = suggestions.get(i);
                md.append("### 建议 ").append(i + 1).append("\n");
                md.append("- **分类**: ").append(suggestion.getCategory()).append("\n");
                md.append("- **优先级**: ").append(suggestion.getPriority()).append("\n");
                md.append("- **内容**: ").append(suggestion.getContent()).append("\n");
                if (suggestion.getFilename() != null && !suggestion.getFilename().isEmpty()) {
                    md.append("- **文件**: ").append(suggestion.getFilename()).append("\n");
                }
                if (suggestion.getModule() != null && !suggestion.getModule().isEmpty()) {
                    md.append("- **模块**: ").append(suggestion.getModule()).append("\n");
                }
                if (suggestion.getLocation() != null && !suggestion.getLocation().isEmpty()) {
                    md.append("- **位置**: ").append(suggestion.getLocation()).append("\n");
                }
                md.append("\n");
            }
        }

        return md.toString();
    }
}
