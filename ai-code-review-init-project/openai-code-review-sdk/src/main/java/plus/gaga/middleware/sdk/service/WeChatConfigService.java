package plus.gaga.middleware.sdk.service;

import java.util.Map;

public interface WeChatConfigService {

    /**
     * 获取当前微信公众号配置
     */
    Map<String, String> getConfig();

    /**
     * 更新微信公众号配置
     */
    void updateConfig(String appId, String secret, String toUser, String templateId);

    String getAppId();

    String getSecret();

    String getToUser();

    String getTemplateId();
}
