package plus.gaga.middleware.sdk.server;

import plus.gaga.middleware.sdk.analyzer.HierarchicalAnalyzer;
import plus.gaga.middleware.sdk.analyzer.model.CodeAnalysisResult;
import plus.gaga.middleware.sdk.context.ContextCollector;
import plus.gaga.middleware.sdk.OpenAiCodeReview;

import java.util.Map;
import java.util.concurrent.*;

/**
 * 审查任务管理器 - 管理异步审查任务
 */
public class ReviewTaskManager {

    private final ExecutorService executor;
    private final Map<String, ReviewTask> taskMap;
    private final String codeToken;

    public ReviewTaskManager(String codeToken) {
        this.executor = Executors.newFixedThreadPool(3);
        this.taskMap = new ConcurrentHashMap<>();
        this.codeToken = codeToken;
    }

    public ReviewTaskManager(int poolSize, String codeToken) {
        this.executor = Executors.newFixedThreadPool(poolSize);
        this.taskMap = new ConcurrentHashMap<>();
        this.codeToken = codeToken;
    }

    /**
     * 提交审查任务
     */
    public String submitTask(String repoOwner, String repoName, int prNumber,
                             ContextCollector contextCollector,
                             HierarchicalAnalyzer analyzer) {
        String taskId = generateTaskId(repoOwner, repoName, prNumber);
        ReviewTask task = new ReviewTask(taskId, repoOwner, repoName, prNumber);
        task.setStatus(TaskStatus.PENDING);
        taskMap.put(taskId, task);

        executor.submit(() -> {
            try {
                task.setStatus(TaskStatus.RUNNING);
                task.setStartTime(System.currentTimeMillis());

                // 收集上下文
                ContextCollector.FullContext context = contextCollector.collect();

                // 执行分析
                HierarchicalAnalyzer.LayeredAnalysisResult result = analyzer.analyzeSmart(context);

                task.setResult(result);
                task.setStatus(TaskStatus.COMPLETED);
                task.setEndTime(System.currentTimeMillis());

                // 写入日志
                try {
                    String markdown = result.toMarkdown();
                    String logUrl = OpenAiCodeReview.writeLog(codeToken, markdown);
                    task.setLogUrl(logUrl);
                    System.out.println("日志已保存: " + logUrl);
                } catch (Exception e) {
                    System.err.println("写入日志失败: " + e.getMessage());
                }

            } catch (Exception e) {
                task.setStatus(TaskStatus.FAILED);
                task.setErrorMessage(e.getMessage());
                task.setEndTime(System.currentTimeMillis());
            }
        });

        return taskId;
    }

    /**
     * 获取任务状态
     */
    public ReviewTask getTask(String taskId) {
        return taskMap.get(taskId);
    }

    /**
     * 获取所有任务
     */
    public Map<String, ReviewTask> getAllTasks() {
        return taskMap;
    }

    /**
     * 生成任务ID
     */
    private String generateTaskId(String owner, String repo, int prNumber) {
        return owner + "/" + repo + "/pr/" + prNumber + "/" + System.currentTimeMillis();
    }

    /**
     * 关闭任务管理器
     */
    public void shutdown() {
        executor.shutdown();
    }

    /**
     * 任务状态枚举
     */
    public enum TaskStatus {
        PENDING, RUNNING, COMPLETED, FAILED
    }

    /**
     * 审查任务
     */
    public static class ReviewTask {
        private String taskId;
        private String repoOwner;
        private String repoName;
        private int prNumber;
        private TaskStatus status;
        private HierarchicalAnalyzer.LayeredAnalysisResult result;
        private String logUrl;
        private String errorMessage;
        private long startTime;
        private long endTime;

        public ReviewTask(String taskId, String repoOwner, String repoName, int prNumber) {
            this.taskId = taskId;
            this.repoOwner = repoOwner;
            this.repoName = repoName;
            this.prNumber = prNumber;
        }

        public String getTaskId() {
            return taskId;
        }

        public String getRepoOwner() {
            return repoOwner;
        }

        public String getRepoName() {
            return repoName;
        }

        public int getPrNumber() {
            return prNumber;
        }

        public TaskStatus getStatus() {
            return status;
        }

        public void setStatus(TaskStatus status) {
            this.status = status;
        }

        public HierarchicalAnalyzer.LayeredAnalysisResult getResult() {
            return result;
        }

        public void setResult(HierarchicalAnalyzer.LayeredAnalysisResult result) {
            this.result = result;
        }

        public String getErrorMessage() {
            return errorMessage;
        }

        public void setErrorMessage(String errorMessage) {
            this.errorMessage = errorMessage;
        }

        public long getStartTime() {
            return startTime;
        }

        public void setStartTime(long startTime) {
            this.startTime = startTime;
        }

        public long getEndTime() {
            return endTime;
        }

        public void setEndTime(long endTime) {
            this.endTime = endTime;
        }

        public long getDuration() {
            if (startTime == 0) return 0;
            long end = endTime > 0 ? endTime : System.currentTimeMillis();
            return end - startTime;
        }

        public String getLogUrl() {
            return logUrl;
        }

        public void setLogUrl(String logUrl) {
            this.logUrl = logUrl;
        }
    }
}
