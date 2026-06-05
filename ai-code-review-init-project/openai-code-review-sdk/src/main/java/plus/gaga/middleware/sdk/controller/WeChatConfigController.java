package plus.gaga.middleware.sdk.controller;

import org.springframework.web.bind.annotation.*;
import plus.gaga.middleware.sdk.service.WeChatConfigService;

import java.util.HashMap;
import java.util.Map;

@RestController
public class WeChatConfigController {

    private final WeChatConfigService weChatConfigService;

    public WeChatConfigController(WeChatConfigService weChatConfigService) {
        this.weChatConfigService = weChatConfigService;
    }

    @GetMapping("/api/config/wechat")
    public Map<String, Object> getConfig() {
        Map<String, Object> result = new HashMap<>();
        result.put("code", 200);
        result.put("data", weChatConfigService.getConfig());
        return result;
    }

    @PostMapping("/api/config/wechat")
    public Map<String, Object> updateConfig(@RequestBody Map<String, String> body) {
        Map<String, Object> result = new HashMap<>();
        try {
            weChatConfigService.updateConfig(
                    body.get("appId"),
                    body.get("secret"),
                    body.get("toUser"),
                    body.get("templateId")
            );
            result.put("code", 200);
            result.put("message", "配置已更新");
        } catch (Exception e) {
            result.put("code", 500);
            result.put("message", e.getMessage());
        }
        return result;
    }
}
