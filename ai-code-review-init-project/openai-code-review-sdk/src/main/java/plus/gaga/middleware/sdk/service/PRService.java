package plus.gaga.middleware.sdk.service;

import java.util.List;
import java.util.Map;

/**
 * PR 查询服务接口
 */
public interface PRService {

    /**
     * 获取仓库的 PR 列表
     * @param repoUrl 仓库地址，如 https://github.com/owner/repo
     * @return PR 列表
     */
    List<Map<String, Object>> listPullRequests(String repoUrl);

    /**
     * 获取 PR 的代码变更详情
     * @param repoUrl 仓库地址
     * @param prNumber PR 编号
     * @return PR 详情（含文件变更）
     */
    Map<String, Object> getPRDetails(String repoUrl, int prNumber);

    /**
     * 获取 PR 的代码变更（用于前端展示）
     * @param repoUrl 仓库地址
     * @param prNumber PR 编号
     * @return 代码变更数据
     */
    Map<String, Object> getPRChanges(String repoUrl, int prNumber);
}
