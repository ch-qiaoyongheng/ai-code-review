package plus.gaga.middleware.sdk.service;

import java.util.Map;

/**
 * 审查服务接口
 */
public interface ReviewService {

    /**
     * 提交审查任务
     * @param repoUrl 仓库地址
     * @param prNumber PR 编号
     * @return 任务 ID
     */
    String startReview(String repoUrl, int prNumber);

    /**
     * 获取审查结果
     * @param taskId 任务 ID
     * @return 审查结果（summary、risks、suggestions）
     */
    Map<String, Object> getReviewResult(String taskId);

    /**
     * 查询 PR 的审查历史记录
     * @param repoUrl 仓库地址
     * @param prNumber PR 编号
     * @return 是否有历史记录及 taskId
     */
    Map<String, Object> getReviewHistory(String repoUrl, int prNumber);

    /**
     * 从日志仓库查询历史记录
     * @param repoUrl 仓库地址
     * @param prNumber PR 编号
     * @return 是否有历史记录及 jsonUrl
     */
    Map<String, Object> getHistoryFromLog(String repoUrl, int prNumber);

    /**
     * 记录审查任务（用于 Webhook 触发的场景）
     * @param repoUrl 仓库地址
     * @param prNumber PR 编号
     * @param taskId 任务 ID
     */
    void recordReviewTask(String repoUrl, int prNumber, String taskId);
}
