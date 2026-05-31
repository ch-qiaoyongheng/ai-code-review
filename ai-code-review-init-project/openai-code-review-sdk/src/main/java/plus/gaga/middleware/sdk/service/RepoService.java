package plus.gaga.middleware.sdk.service;

import java.util.List;
import java.util.Map;

public interface RepoService {

    /**
     * 查询仓库列表
     */
    List<Map<String, Object>> listRepos();

    /**
     * 添加仓库
     */
    Map<String, Object> addRepo(String repoUrl);

    /**
     * 删除仓库
     */
    void deleteRepo(Long id);
}
