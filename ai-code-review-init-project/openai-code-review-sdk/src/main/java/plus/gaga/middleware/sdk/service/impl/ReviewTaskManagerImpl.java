package plus.gaga.middleware.sdk.service.impl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import plus.gaga.middleware.sdk.OpenAiCodeReview;
import plus.gaga.middleware.sdk.analyzer.HierarchicalAnalyzer;
import plus.gaga.middleware.sdk.context.ContextCollector;
import plus.gaga.middleware.sdk.service.ReviewRecordService;
import plus.gaga.middleware.sdk.service.ReviewTaskManager;

import javax.annotation.PreDestroy;
import java.util.Map;
import java.util.concurrent.*;

@Service
public class ReviewTaskManagerImpl implements ReviewTaskManager {

    private final ExecutorService executor;
    private final Map<String, ReviewTask> taskMap;
    private final String codeToken;

    @Autowired
    private ReviewRecordService reviewRecordService;

    public ReviewTaskManagerImpl(@Value("${review.code-token:}") String codeToken) {
        this.executor = Executors.newFixedThreadPool(3);
        this.taskMap = new ConcurrentHashMap<>();
        this.codeToken = codeToken;
    }

    @Override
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

                // 更新数据库状态
                try {
                    reviewRecordService.updateStatus(taskId, "running");
                } catch (Exception e) {
                    System.err.println("更新数据库状态失败: " + e.getMessage());
                }

                // 收集上下文
                ContextCollector.FullContext context = contextCollector.collect();

                // 执行分析
                HierarchicalAnalyzer.LayeredAnalysisResult result = analyzer.analyzeSmart(context);

                task.setContext(context);
                task.setResult(result);
                task.setStatus(TaskStatus.COMPLETED);
                task.setEndTime(System.currentTimeMillis());

                // 更新数据库状态
                try {
                    reviewRecordService.updateStatus(taskId, "completed");
                } catch (Exception e) {
                    System.err.println("更新数据库状态失败: " + e.getMessage());
                }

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

                // 更新数据库状态
                try {
                    reviewRecordService.updateStatus(taskId, "failed");
                } catch (Exception ex) {
                    System.err.println("更新数据库状态失败: " + ex.getMessage());
                }
            }
        });

        return taskId;
    }

    @Override
    public ReviewTask getTask(String taskId) {
        return taskMap.get(taskId);
    }

    @Override
    public Map<String, ReviewTask> getAllTasks() {
        return taskMap;
    }

    @PreDestroy
    @Override
    public void shutdown() {
        executor.shutdown();
    }

    private String generateTaskId(String owner, String repo, int prNumber) {
        return owner + "/" + repo + "/pr/" + prNumber + "/" + System.currentTimeMillis();
    }
}
