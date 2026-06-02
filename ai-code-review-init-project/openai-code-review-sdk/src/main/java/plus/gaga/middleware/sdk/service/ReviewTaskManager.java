package plus.gaga.middleware.sdk.service;

import plus.gaga.middleware.sdk.analyzer.HierarchicalAnalyzer;
import plus.gaga.middleware.sdk.domain.context.ContextCollector;

import java.util.Map;

/**
 * 审查任务管理器接口
 */
public interface ReviewTaskManager {

    /**
     * 提交审查任务
     */
    String submitTask(String repoOwner, String repoName, int prNumber,
                      ContextCollector contextCollector,
                      HierarchicalAnalyzer analyzer);

    /**
     * 获取任务状态
     */
    ReviewTask getTask(String taskId);

    /**
     * 获取任务的日志 URL
     */
    String getLogUrl(String taskId);

    /**
     * 获取任务的 JSON URL
     */
    String getJsonUrl(String taskId);

    /**
     * 获取所有任务
     */
    Map<String, ReviewTask> getAllTasks();

    /**
     * 设置任务完成回调
     */
    void setOnTaskComplete(Runnable callback);

    /**
     * 关闭任务管理器
     */
    void shutdown();

    /**
     * 任务状态枚举
     */
    enum TaskStatus {
        PENDING, RUNNING, COMPLETED, FAILED
    }

    /**
     * 审查任务
     */
    class ReviewTask {
        private String taskId;
        private String repoOwner;
        private String repoName;
        private int prNumber;
        private TaskStatus status;
        private HierarchicalAnalyzer.LayeredAnalysisResult result;
        private ContextCollector.FullContext context;
        private String logUrl;
        private String jsonUrl;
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

        public ContextCollector.FullContext getContext() {
            return context;
        }

        public void setContext(ContextCollector.FullContext context) {
            this.context = context;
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

        public String getJsonUrl() {
            return jsonUrl;
        }

        public void setJsonUrl(String jsonUrl) {
            this.jsonUrl = jsonUrl;
        }
    }
}
