---
name: project-overview
description: AI Code Review 项目全景速查 - 前后端架构、技术栈、核心模块、开发命令
---

# AI Code Review 项目全景

## 项目定位
AI 驱动的 GitHub PR 代码审查工具，自动获取代码变更 → 智能分析 → 结构化输出（变更总结/风险检测/改进建议）。

## 交互规范
- 称呼用户为"大哥"
- 未经允许不得私自 commit、push、创建分支/PR

---

## 仓库结构

```
openAl/
├── CLAUDE.md                          # 项目说明 + 开发进度
├── .claude/skills/                    # 技能文件（本文件）
├── ai-code-review-init-project/       # 后端 Java 项目
│   ├── pom.xml                        # Maven 父 POM
│   └── openai-code-review-sdk/        # 核心 SDK 模块
│       └── src/main/java/plus/gaga/middleware/sdk/
│           ├── OpenAiCodeReview.java  # 主入口（@SpringBootApplication）
│           ├── config/
│           │   └── WebConfig.java     # CORS 跨域配置
│           ├── controller/
│           │   ├── ReviewController.java  # 审查相关接口
│           │   └── PRController.java      # PR 查询接口
│           ├── service/
│           │   ├── ReviewTaskManager.java     # 任务管理接口
│           │   ├── ReviewService.java         # 审查服务接口
│           │   ├── PRService.java             # PR 查询接口
│           │   └── impl/
│           │       ├── ReviewTaskManagerImpl.java
│           │       ├── ReviewServiceImpl.java  # 含历史记录持久化
│           │       └── PRServiceImpl.java
│           ├── analyzer/              # 智能分析引擎
│           │   ├── CodeAnalyzer.java
│           │   ├── HierarchicalAnalyzer.java
│           │   ├── ChangeSummarizer.java
│           │   ├── RiskDetector.java
│           │   └── ReviewSuggester.java
│           ├── context/               # 上下文收集
│           │   └── ContextCollector.java
│           └── github/                # GitHub API 集成
│               └── GitHubApiClient.java
└── Frontend/                          # 前端 Vue 项目
    ├── package.json
    ├── vite.config.js                 # 端口 3001
    └── src/
        ├── main.js
        ├── App.vue
        ├── views/Home.vue             # 主视图（三栏布局）
        ├── components/
        │   ├── WelcomeScreen.vue      # 欢迎页（输入仓库地址）
        │   ├── LeftSidebar.vue        # 左侧导航（PR记录/配置）
        │   ├── MainContent.vue        # 中间内容（分析结果）
        │   ├── RightSidebar.vue       # 右侧（代码 Diff）
        │   ├── PRList.vue             # PR 列表
        │   ├── ConfigPanel.vue        # 配置面板
        │   ├── ChangeSummary.vue      # 变更总结
        │   ├── RiskAnalysis.vue       # 风险分析
        │   ├── ImprovementSuggestions.vue # 改进建议
        │   └── MarkdownRenderer.vue   # Markdown 渲染器
        ├── stores/
        │   ├── review.js              # 核心状态（仓库/PR/分析）
        │   └── theme.js               # 主题状态
        ├── api/index.js               # API 接口
        ├── utils/
        │   ├── request.js             # Axios 封装
        │   └── storage.js             # localStorage 封装
        └── styles/
            ├── variables.scss         # SCSS 变量
            ├── global.scss            # 全局样式
            └── theme.js               # Naive UI 主题配置
```

---

## 后端（Java 8）

### 技术栈
- Maven 多模块、JDK 8
- Spring Boot 2.7.12 + Spring MVC（内嵌 Tomcat）
- Eclipse JGit（Git 操作）
- Auth0 JWT（智谱AI 认证）
- FastJSON2（JSON）

### 启动方式
```bash
cd ai-code-review-init-project

# 命令行模式
mvn clean package -DskipTests
java -jar openai-code-review-sdk/target/xxx.jar <PR_URL>

# 服务模式
java -jar openai-code-review-sdk/target/xxx.jar --server
```

### API 接口

**PR 查询：**
- `GET /api/prs?repoUrl=xxx` - 获取仓库 PR 列表
- `GET /api/pr/details?repoUrl=xxx&prNumber=1` - 获取 PR 代码变更详情

**审查任务：**
- `POST /api/review/start` - 提交审查任务
- `POST /api/review/status` - 查询任务状态
- `POST /api/review/result` - 获取审查结果
- `POST /api/review/history` - 查询 PR 历史审查记录

**Webhook：**
- `POST /webhook` - GitHub Webhook 事件

**系统：**
- `GET /api/status` - 服务状态
- `GET /api/task` - 所有任务

### 环境变量
- `CODE_TOKEN` - GitHub Token
- `ZHIPU_API_KEY_SECRET` - 智谱AI 密钥（apiKey.apiSecret）

---

## 前端（Vue 3）

### 技术栈
- Vue 3.4 + Vite 5 + Naive UI 2.38
- Pinia（状态管理）+ Vue Router 4.3
- Axios（HTTP）+ marked + highlight.js（Markdown）
- SCSS + JetBrains Mono / Inter 字体

### 设计风格
- Cursor/GitHub 暗色主题
- 主色：#2385ff，背景：#0d1117/#161b22
- 字体：JetBrains Mono（代码）/ Inter（正文）

### 启动命令
```bash
cd Frontend
npm install
npm run dev     # http://localhost:3001
npm run build   # 生产构建
```

### 页面流程
1. **欢迎页** - 全屏输入 GitHub 仓库地址
2. **IDE 布局** - 三栏：左侧导航 | 中间结果 | 右侧 Diff
   - 左上角返回按钮可回到欢迎页（保留仓库地址）

### 核心状态（stores/review.js）
- `repoUrl` - 当前仓库地址
- `prNumber` - 当前 PR 编号
- `pullRequests` - PR 列表
- `reviewResult` - 分析结果（summary/risks/suggestions）
- `reviewStatus` - 审查状态
- `loading` / `error` - UI 状态

### API 对接（api/index.js）
- `getPullRequests(repoUrl)` - 获取 PR 列表
- `getPRDetails(repoUrl, prNumber)` - 获取 PR 详情
- `startReview({ repoUrl, prNumber })` - 启动审查
- `getReviewStatus(taskId)` - 查询状态
- `getReviewResult(taskId)` - 获取结果
- `getReviewHistory(repoUrl, prNumber)` - 查询历史记录

---

## AI 审查结果结构
```json
{
  "summary": {
    "prInfo": { "title", "author", "url", "createdAt", "filesChanged", "additions", "deletions" },
    "summary": "变更总结 Markdown",
    "fileChanges": [{ "path", "module", "description", "status" }]
  },
  "risks": [{ "level", "title", "description", "location", "impact", "suggestion" }],
  "suggestions": [{ "priority", "category", "title", "description", "file", "location" }]
}
```

## 历史记录存储
审查记录持久化到日志仓库 `openAI-code-review-log` 的 `review-index.json`：
```json
[
  { "repoUrl": "https://github.com/owner/repo", "prNumber": 1, "taskId": "owner/repo/pr/1/xxx" }
]
```

---

## 常见开发任务

| 场景 | 命令 |
|------|------|
| 后端编译 | `cd ai-code-review-init-project && mvn clean compile -pl openai-code-review-sdk` |
| 后端打包 | `mvn clean package -DskipTests` |
| 前端开发 | `cd Frontend && npm run dev` |
| 前端构建 | `npm run build` |
| 查看构建产物 | `Frontend/dist/` |

## 代码风格规范
- **三层架构：** Controller → Service（接口 + impl 实现类）→ DAO
- **包结构：** `controller/`、`service/`、`service/impl/`、`config/`
- **响应格式：** `{ "code": 200, "message": "success", "data": {} }`
