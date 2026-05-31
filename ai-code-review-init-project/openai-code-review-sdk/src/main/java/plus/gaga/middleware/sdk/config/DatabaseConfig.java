package plus.gaga.middleware.sdk.config;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;

/**
 * 数据库配置类
 * 仅当配置了 spring.datasource.url 时才启用 MyBatis Mapper 扫描
 */
@Configuration
@ConditionalOnProperty(name = "spring.datasource.url")
@MapperScan("plus.gaga.middleware.sdk.mapper")
public class DatabaseConfig {
}
