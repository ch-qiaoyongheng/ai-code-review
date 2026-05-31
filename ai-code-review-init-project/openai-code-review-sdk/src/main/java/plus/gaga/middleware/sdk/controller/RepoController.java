package plus.gaga.middleware.sdk.controller;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;
import plus.gaga.middleware.sdk.service.RepoService;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/repo")
@ConditionalOnProperty(name = "spring.datasource.url")
public class RepoController {

    private final RepoService repoService;

    public RepoController(RepoService repoService) {
        this.repoService = repoService;
    }

    /**
     * 查询仓库列表
     */
    @GetMapping("/list")
    public Map<String, Object> listRepos() {
        Map<String, Object> result = new HashMap<>();
        try {
            List<Map<String, Object>> repos = repoService.listRepos();
            result.put("code", 200);
            result.put("data", repos);
        } catch (Exception e) {
            result.put("code", 500);
            result.put("message", e.getMessage());
        }
        return result;
    }

    /**
     * 添加仓库
     */
    @PostMapping("/add")
    public Map<String, Object> addRepo(@RequestBody Map<String, String> params) {
        Map<String, Object> result = new HashMap<>();
        try {
            String repoUrl = params.get("repoUrl");
            if (repoUrl == null || repoUrl.isEmpty()) {
                result.put("code", 400);
                result.put("message", "仓库地址不能为空");
                return result;
            }
            Map<String, Object> repo = repoService.addRepo(repoUrl);
            result.put("code", 200);
            result.put("data", repo);
        } catch (Exception e) {
            result.put("code", 500);
            result.put("message", e.getMessage());
        }
        return result;
    }

    /**
     * 删除仓库
     */
    @DeleteMapping("/delete/{id}")
    public Map<String, Object> deleteRepo(@PathVariable Long id) {
        Map<String, Object> result = new HashMap<>();
        try {
            repoService.deleteRepo(id);
            result.put("code", 200);
            result.put("message", "删除成功");
        } catch (Exception e) {
            result.put("code", 500);
            result.put("message", e.getMessage());
        }
        return result;
    }
}
