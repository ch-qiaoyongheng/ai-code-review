package plus.gaga.middleware.sdk.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import plus.gaga.middleware.sdk.service.PRService;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
public class PRController {

    private final PRService prService;

    public PRController(PRService prService) {
        this.prService = prService;
    }

    /**
     * 获取仓库的 PR 列表
     */
    @GetMapping("/api/prs")
    public Map<String, Object> listPullRequests(@RequestParam String repoUrl) {
        Map<String, Object> result = new HashMap<>();
        try {
            List<Map<String, Object>> prList = prService.listPullRequests(repoUrl);
            result.put("code", 200);
            result.put("data", prList);
        } catch (Exception e) {
            result.put("code", 500);
            result.put("message", e.getMessage());
        }
        return result;
    }

    /**
     * 获取 PR 的代码变更详情
     */
    @GetMapping("/api/pr/details")
    public Map<String, Object> getPRDetails(@RequestParam String repoUrl,
                                            @RequestParam int prNumber) {
        Map<String, Object> result = new HashMap<>();
        try {
            Map<String, Object> details = prService.getPRDetails(repoUrl, prNumber);
            result.put("code", 200);
            result.put("data", details);
        } catch (Exception e) {
            result.put("code", 500);
            result.put("message", e.getMessage());
        }
        return result;
    }

    /**
     * 获取 PR 的代码变更（用于前端展示）
     */
    @GetMapping("/api/pr/changes")
    public Map<String, Object> getPRChanges(@RequestParam String repoUrl,
                                            @RequestParam int prNumber) {
        Map<String, Object> result = new HashMap<>();
        try {
            Map<String, Object> changes = prService.getPRChanges(repoUrl, prNumber);
            result.put("code", 200);
            result.put("data", changes);
        } catch (Exception e) {
            result.put("code", 500);
            result.put("message", e.getMessage());
        }
        return result;
    }
}
