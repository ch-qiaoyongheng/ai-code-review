package plus.gaga.middleware.sdk.service.impl;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import plus.gaga.middleware.sdk.domain.github.FileChange;
import plus.gaga.middleware.sdk.domain.github.GitHubApiClient;
import plus.gaga.middleware.sdk.domain.github.PullRequestInfo;
import plus.gaga.middleware.sdk.service.PRService;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class PRServiceImpl implements PRService {

    private static final Pattern REPO_URL_PATTERN = Pattern.compile(
            "https://github\\.com/([^/]+)/([^/]+?)(?:\\.git)?$");

    @Value("${review.code-token:}")
    private String codeToken;

    @Override
    public List<Map<String, Object>> listPullRequests(String repoUrl) {
        String[] parts = parseRepoUrl(repoUrl);
        String owner = parts[0];
        String repo = parts[1];

        GitHubApiClient client = new GitHubApiClient(codeToken);

        try {
            List<PullRequestInfo> prList = client.listPullRequests(owner, repo, "all", 1, 100);

            List<Map<String, Object>> result = new ArrayList<>();
            for (PullRequestInfo pr : prList) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("number", pr.getNumber());
                item.put("title", pr.getTitle());
                item.put("state", pr.getState());
                item.put("user", pr.getUser() != null ? Collections.singletonMap("login", pr.getUser().getLogin()) : null);
                item.put("createdAt", pr.getCreatedAt());
                item.put("updatedAt", pr.getUpdatedAt());
                item.put("htmlUrl", pr.getHtmlUrl());
                result.add(item);
            }
            return result;
        } catch (Exception e) {
            throw new RuntimeException("获取 PR 列表失败: " + e.getMessage(), e);
        }
    }

    @Override
    public Map<String, Object> getPRDetails(String repoUrl, int prNumber) {
        String[] parts = parseRepoUrl(repoUrl);
        String owner = parts[0];
        String repo = parts[1];

        GitHubApiClient client = new GitHubApiClient(codeToken);

        try {
            // 获取 PR 基本信息
            PullRequestInfo prInfo = client.getPullRequest(owner, repo, prNumber);

            // 获取文件变更
            List<FileChange> fileChanges = client.getPRFiles(owner, repo, prNumber);

            // 组装返回数据
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("number", prInfo.getNumber());
            result.put("title", prInfo.getTitle());
            result.put("state", prInfo.getState());
            result.put("user", prInfo.getUser() != null ? Collections.singletonMap("login", prInfo.getUser().getLogin()) : null);
            result.put("createdAt", prInfo.getCreatedAt());
            result.put("htmlUrl", prInfo.getHtmlUrl());

            // 文件变更列表
            List<Map<String, Object>> files = new ArrayList<>();
            for (FileChange fc : fileChanges) {
                Map<String, Object> fileItem = new LinkedHashMap<>();
                fileItem.put("filename", fc.getFilename());
                fileItem.put("status", fc.getStatus());
                fileItem.put("additions", fc.getAdditions());
                fileItem.put("deletions", fc.getDeletions());
                fileItem.put("changes", fc.getChanges());
                fileItem.put("patch", fc.getPatch());
                files.add(fileItem);
            }
            result.put("files", files);

            return result;
        } catch (Exception e) {
            throw new RuntimeException("获取 PR 详情失败: " + e.getMessage(), e);
        }
    }

    @Override
    public Map<String, Object> getPRChanges(String repoUrl, int prNumber) {
        String[] parts = parseRepoUrl(repoUrl);
        String owner = parts[0];
        String repo = parts[1];

        GitHubApiClient client = new GitHubApiClient(codeToken);

        try {
            // 获取 PR 基本信息
            PullRequestInfo prInfo = client.getPullRequest(owner, repo, prNumber);

            // 获取文件变更
            List<FileChange> fileChanges = client.getPRFiles(owner, repo, prNumber);

            // 组装返回数据
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("prNumber", prInfo.getNumber());
            result.put("title", prInfo.getTitle());
            result.put("state", prInfo.getState());
            result.put("author", prInfo.getUser() != null ? prInfo.getUser().getLogin() : null);
            result.put("createdAt", prInfo.getCreatedAt());
            result.put("htmlUrl", prInfo.getHtmlUrl());

            // 文件变更列表
            List<Map<String, Object>> files = new ArrayList<>();
            int totalAdditions = 0;
            int totalDeletions = 0;

            for (FileChange fc : fileChanges) {
                Map<String, Object> fileItem = new LinkedHashMap<>();
                fileItem.put("filename", fc.getFilename());
                fileItem.put("status", fc.getStatus());
                fileItem.put("additions", fc.getAdditions());
                fileItem.put("deletions", fc.getDeletions());
                fileItem.put("changes", fc.getChanges());
                fileItem.put("patch", fc.getPatch());
                files.add(fileItem);

                totalAdditions += fc.getAdditions();
                totalDeletions += fc.getDeletions();
            }

            result.put("files", files);
            result.put("totalFiles", files.size());
            result.put("totalAdditions", totalAdditions);
            result.put("totalDeletions", totalDeletions);

            return result;
        } catch (Exception e) {
            throw new RuntimeException("获取 PR 代码变更失败: " + e.getMessage(), e);
        }
    }

    /**
     * 解析仓库 URL，返回 [owner, repo]
     */
    private String[] parseRepoUrl(String repoUrl) {
        if (repoUrl == null || repoUrl.isEmpty()) {
            throw new IllegalArgumentException("仓库地址不能为空");
        }
        Matcher matcher = REPO_URL_PATTERN.matcher(repoUrl);
        if (!matcher.find()) {
            throw new IllegalArgumentException("无效的 GitHub 仓库地址: " + repoUrl);
        }
        return new String[]{matcher.group(1), matcher.group(2)};
    }
}
