package plus.gaga.middleware.sdk.service.impl;

import org.springframework.stereotype.Service;
import plus.gaga.middleware.sdk.service.WeChatConfigService;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class WeChatConfigServiceImpl implements WeChatConfigService {

    private static final String DEFAULT_APP_ID = "wx57683ec896c40e71";
    private static final String DEFAULT_SECRET = "975acfc460a96eaaabaf03b45ba2c3da";
    private static final String DEFAULT_TO_USER = "oia6s2BIDhd78JioVHzCNwzMspl0";
    private static final String DEFAULT_TEMPLATE_ID = "RRK7Jh1jF5iN5dlVfk-WqXQORVsbqumsQEabQhGaIws";

    private volatile String appId = DEFAULT_APP_ID;
    private volatile String secret = DEFAULT_SECRET;
    private volatile String toUser = DEFAULT_TO_USER;
    private volatile String templateId = DEFAULT_TEMPLATE_ID;

    @Override
    public Map<String, String> getConfig() {
        Map<String, String> config = new LinkedHashMap<>();
        config.put("appId", appId);
        config.put("secret", secret);
        config.put("toUser", toUser);
        config.put("templateId", templateId);
        return config;
    }

    @Override
    public void updateConfig(String appId, String secret, String toUser, String templateId) {
        if (appId != null && !appId.isEmpty()) {
            this.appId = appId;
        }
        if (secret != null && !secret.isEmpty()) {
            this.secret = secret;
        }
        if (toUser != null && !toUser.isEmpty()) {
            this.toUser = toUser;
        }
        if (templateId != null && !templateId.isEmpty()) {
            this.templateId = templateId;
        }
    }

    @Override
    public String getAppId() {
        return appId;
    }

    @Override
    public String getSecret() {
        return secret;
    }

    @Override
    public String getToUser() {
        return toUser;
    }

    @Override
    public String getTemplateId() {
        return templateId;
    }
}
