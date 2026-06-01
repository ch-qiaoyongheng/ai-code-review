package plus.gaga.middleware.sdk.domain.github;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class GitHubApiClient {

    private static final String API_BASE = "https://api.github.com";
    private static final Pattern PR_URL_PATTERN = Pattern.compile("https://github\\.com/([^/]+)/([^/]+)/pull/(\\d+)");

    private final String token;

    public GitHubApiClient(String token) {
        this.token = token;
    }

    /**
     * 解析 PR URL，提取 owner、repo、prNumber
     */
    public static String[] parsePrUrl(String prUrl) {
        Matcher matcher = PR_URL_PATTERN.matcher(prUrl);
        if (!matcher.find()) {
            throw new IllegalArgumentException("无效的 PR URL: " + prUrl);
        }
        return new String[]{matcher.group(1), matcher.group(2), matcher.group(3)};
    }

    /**
     * 获取仓库的 PR 列表
     */
    public List<PullRequestInfo> listPullRequests(String owner, String repo, String state, int page, int perPage) throws Exception {
        String urlStr = String.format("%s/repos/%s/%s/pulls?state=%s&page=%d&per_page=%d",
                API_BASE, owner, repo, state, page, perPage);
        String response = doGet(urlStr);
        JSONArray array = JSON.parseArray(response);
        List<PullRequestInfo> prList = new ArrayList<>();
        for (int i = 0; i < array.size(); i++) {
            prList.add(array.getObject(i, PullRequestInfo.class));
        }
        return prList;
    }

    /**
     * 获取仓库中的文件内容
     */
    public String getFileContent(String owner, String repo, String path) throws Exception {
        String urlStr = String.format("%s/repos/%s/%s/contents/%s", API_BASE, owner, repo, path);
        URL url = new URL(urlStr);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setRequestProperty("Authorization", "Bearer " + token);
        conn.setRequestProperty("Accept", "application/vnd.github.v3+json");
        conn.setRequestProperty("User-Agent", "OpenAI-Code-Review");

        int responseCode = conn.getResponseCode();
        if (responseCode == 404) {
            return null; // 文件不存在
        }
        if (responseCode != 200) {
            throw new RuntimeException("获取文件失败，状态码: " + responseCode);
        }

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
            StringBuilder content = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                content.append(line);
            }

            // 解析 base64 编码的内容
            JSONObject json = JSON.parseObject(content.toString());
            String encodedContent = json.getString("content");
            if (encodedContent == null || encodedContent.isEmpty()) {
                return null;
            }

            // Base64 解码
            return new String(java.util.Base64.getMimeDecoder().decode(encodedContent), StandardCharsets.UTF_8);
        }
    }

    /**
     * 创建或更新仓库中的文件
     */
    public void createOrUpdateFile(String owner, String repo, String path, String content, String message) throws Exception {
        // 先获取文件的 SHA（如果存在）
        String sha = getFileSha(owner, repo, path);

        String urlStr = String.format("%s/repos/%s/%s/contents/%s", API_BASE, owner, repo, path);
        URL url = new URL(urlStr);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("PUT");
        conn.setRequestProperty("Authorization", "Bearer " + token);
        conn.setRequestProperty("Accept", "application/vnd.github.v3+json");
        conn.setRequestProperty("Content-Type", "application/json; utf-8");
        conn.setRequestProperty("User-Agent", "OpenAI-Code-Review");
        conn.setDoOutput(true);

        // 构建请求体
        JSONObject body = new JSONObject();
        body.put("message", message);
        body.put("content", java.util.Base64.getEncoder().encodeToString(content.getBytes(StandardCharsets.UTF_8)));
        if (sha != null) {
            body.put("sha", sha);
        }

        try (java.io.OutputStream os = conn.getOutputStream()) {
            os.write(body.toJSONString().getBytes(StandardCharsets.UTF_8));
        }

        int responseCode = conn.getResponseCode();
        if (responseCode != 200 && responseCode != 201) {
            throw new RuntimeException("创建/更新文件失败，状态码: " + responseCode);
        }
    }

    /**
     * 获取文件的 SHA 值
     */
    private String getFileSha(String owner, String repo, String path) throws Exception {
        String urlStr = String.format("%s/repos/%s/%s/contents/%s", API_BASE, owner, repo, path);
        URL url = new URL(urlStr);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setRequestProperty("Authorization", "Bearer " + token);
        conn.setRequestProperty("Accept", "application/vnd.github.v3+json");
        conn.setRequestProperty("User-Agent", "OpenAI-Code-Review");

        int responseCode = conn.getResponseCode();
        if (responseCode == 404) {
            return null;
        }
        if (responseCode != 200) {
            return null;
        }

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
            StringBuilder content = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                content.append(line);
            }
            JSONObject json = JSON.parseObject(content.toString());
            return json.getString("sha");
        }
    }

    /**
     * 获取 PR 基本信息
     */
    public PullRequestInfo getPullRequest(String owner, String repo, int prNumber) throws Exception {
        String urlStr = String.format("%s/repos/%s/%s/pulls/%d", API_BASE, owner, repo, prNumber);
        String response = doGet(urlStr);
        return JSON.parseObject(response, PullRequestInfo.class);
    }

    /**
     * 获取 PR 的文件变更列表（包含 patch/diff 内容）
     */
    public List<FileChange> getPRFiles(String owner, String repo, int prNumber) throws Exception {
        String urlStr = String.format("%s/repos/%s/%s/pulls/%d/files?per_page=100", API_BASE, owner, repo, prNumber);
        String response = doGet(urlStr);
        JSONArray array = JSON.parseArray(response);
        List<FileChange> changes = new ArrayList<>();
        for (int i = 0; i < array.size(); i++) {
            changes.add(array.getObject(i, FileChange.class));
        }
        return changes;
    }

    /**
     * 获取 PR 评审评论
     */
    public List<ReviewComment> getPRComments(String owner, String repo, int prNumber) throws Exception {
        String urlStr = String.format("%s/repos/%s/%s/pulls/%d/comments?per_page=100", API_BASE, owner, repo, prNumber);
        String response = doGet(urlStr);
        JSONArray array = JSON.parseArray(response);
        List<ReviewComment> comments = new ArrayList<>();
        for (int i = 0; i < array.size(); i++) {
            comments.add(array.getObject(i, ReviewComment.class));
        }
        return comments;
    }

    /**
     * 获取 PR 的完整 diff 内容
     */
    public String getPRDiff(String owner, String repo, int prNumber) throws Exception {
        String urlStr = String.format("%s/repos/%s/%s/pulls/%d", API_BASE, owner, repo, prNumber);
        URL url = new URL(urlStr);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setRequestProperty("Authorization", "Bearer " + token);
        conn.setRequestProperty("Accept", "application/vnd.github.v3.diff");
        conn.setRequestProperty("User-Agent", "OpenAI-Code-Review");

        int responseCode = conn.getResponseCode();
        if (responseCode != 200) {
            throw new RuntimeException("获取 PR diff 失败，状态码: " + responseCode);
        }

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append("\n");
            }
            return sb.toString().trim();
        }
    }

    private String doGet(String urlStr) throws Exception {
        URL url = new URL(urlStr);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setRequestProperty("Authorization", "Bearer " + token);
        conn.setRequestProperty("Accept", "application/vnd.github.v3+json");
        conn.setRequestProperty("User-Agent", "OpenAI-Code-Review");

        int responseCode = conn.getResponseCode();
        if (responseCode != 200) {
            try (BufferedReader errorReader = new BufferedReader(new InputStreamReader(conn.getErrorStream(), StandardCharsets.UTF_8))) {
                StringBuilder errorContent = new StringBuilder();
                String line;
                while ((line = errorReader.readLine()) != null) {
                    errorContent.append(line);
                }
                throw new RuntimeException("GitHub API 请求失败，状态码: " + responseCode + ", 错误: " + errorContent.toString());
            }
        }

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
            StringBuilder content = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                content.append(line);
            }
            return content.toString();
        }
    }
}
