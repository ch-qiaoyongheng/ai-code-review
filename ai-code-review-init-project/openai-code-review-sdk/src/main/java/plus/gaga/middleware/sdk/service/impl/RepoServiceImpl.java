package plus.gaga.middleware.sdk.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import plus.gaga.middleware.sdk.domain.entity.GithubRepo;
import plus.gaga.middleware.sdk.mapper.GithubRepoMapper;
import plus.gaga.middleware.sdk.service.RepoService;

import java.util.*;
import java.util.stream.Collectors;

@Service
@ConditionalOnProperty(name = "spring.datasource.url")
public class RepoServiceImpl implements RepoService {

    @Autowired
    private GithubRepoMapper githubRepoMapper;

    @Override
    public List<Map<String, Object>> listRepos() {
        LambdaQueryWrapper<GithubRepo> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByDesc(GithubRepo::getCreateTime);
        List<GithubRepo> repos = githubRepoMapper.selectList(wrapper);

        return repos.stream().map(repo -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", repo.getId());
            map.put("repoUrl", repo.getRepoUrl());
            map.put("repoName", repo.getRepoName());
            map.put("createTime", repo.getCreateTime());
            return map;
        }).collect(Collectors.toList());
    }

    @Override
    public Map<String, Object> addRepo(String repoUrl) {
        // 检查是否已存在
        LambdaQueryWrapper<GithubRepo> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(GithubRepo::getRepoUrl, repoUrl);
        GithubRepo existing = githubRepoMapper.selectOne(wrapper);

        if (existing != null) {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("id", existing.getId());
            result.put("repoUrl", existing.getRepoUrl());
            result.put("repoName", existing.getRepoName());
            result.put("message", "仓库已存在");
            return result;
        }

        // 解析仓库名称
        String repoName = parseRepoName(repoUrl);

        // 保存新仓库
        GithubRepo repo = new GithubRepo();
        repo.setRepoUrl(repoUrl);
        repo.setRepoName(repoName);
        githubRepoMapper.insert(repo);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", repo.getId());
        result.put("repoUrl", repo.getRepoUrl());
        result.put("repoName", repo.getRepoName());
        result.put("message", "添加成功");
        return result;
    }

    @Override
    public void deleteRepo(Long id) {
        githubRepoMapper.deleteById(id);
    }

    private String parseRepoName(String repoUrl) {
        if (repoUrl == null || repoUrl.isEmpty()) {
            return "";
        }
        String url = repoUrl.replace(".git", "").trim();
        String[] parts = url.split("/");
        if (parts.length >= 2) {
            return parts[parts.length - 2] + "/" + parts[parts.length - 1];
        }
        return url;
    }
}
