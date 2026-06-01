package plus.gaga.middleware.sdk.domain.context;

import java.util.List;
import java.util.Map;

/**
 * 项目上下文 - 包含项目级别的信息
 */
public class ProjectContext {

    private String projectName;           // 项目名称
    private String projectDescription;    // 项目描述
    private String language;              // 主要编程语言
    private String framework;             // 使用的框架
    private List<String> dependencies;    // 依赖列表
    private Map<String, String> configs;  // 配置信息
    private String readme;                // README 内容
    private String codingStandards;       // 编码规范

    public ProjectContext() {
    }

    public String getProjectName() {
        return projectName;
    }

    public void setProjectName(String projectName) {
        this.projectName = projectName;
    }

    public String getProjectDescription() {
        return projectDescription;
    }

    public void setProjectDescription(String projectDescription) {
        this.projectDescription = projectDescription;
    }

    public String getLanguage() {
        return language;
    }

    public void setLanguage(String language) {
        this.language = language;
    }

    public String getFramework() {
        return framework;
    }

    public void setFramework(String framework) {
        this.framework = framework;
    }

    public List<String> getDependencies() {
        return dependencies;
    }

    public void setDependencies(List<String> dependencies) {
        this.dependencies = dependencies;
    }

    public Map<String, String> getConfigs() {
        return configs;
    }

    public void setConfigs(Map<String, String> configs) {
        this.configs = configs;
    }

    public String getReadme() {
        return readme;
    }

    public void setReadme(String readme) {
        this.readme = readme;
    }

    public String getCodingStandards() {
        return codingStandards;
    }

    public void setCodingStandards(String codingStandards) {
        this.codingStandards = codingStandards;
    }

    /**
     * 获取项目摘要信息
     */
    public String getSummary() {
        StringBuilder sb = new StringBuilder();
        if (projectName != null) {
            sb.append("项目: ").append(projectName).append("\n");
        }
        if (language != null) {
            sb.append("语言: ").append(language).append("\n");
        }
        if (framework != null) {
            sb.append("框架: ").append(framework).append("\n");
        }
        if (projectDescription != null) {
            sb.append("描述: ").append(projectDescription).append("\n");
        }
        return sb.toString();
    }

    @Override
    public String toString() {
        return "ProjectContext{" +
                "projectName='" + projectName + '\'' +
                ", language='" + language + '\'' +
                ", framework='" + framework + '\'' +
                '}';
    }
}
