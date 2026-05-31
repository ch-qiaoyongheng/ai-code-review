package plus.gaga.middleware.sdk.service;

import java.util.Map;

public interface ReviewRecordService {

    /**
     * 保存审查记录
     */
    void saveRecord(String repoUrl, int prNumber, String prTitle, String taskId);

    /**
     * 更新审查记录状态
     */
    void updateStatus(String taskId, String status);

    /**
     * 更新审查结果
     */
    void updateResult(String taskId, String resultJson);

    /**
     * 查询审查记录（根据仓库和PR）
     */
    Map<String, Object> getRecord(String repoUrl, int prNumber);

    /**
     * 根据 taskId 查询记录
     */
    Map<String, Object> getRecordByTaskId(String taskId);
}
