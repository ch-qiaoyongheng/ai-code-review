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
│   ├── openai-code-review-sdk/        # 核心 SDK 模块
│   │   └── src/main/java/
│   │       ├── OpenAiCodeReview.java  # 主入口（命令行模式）
│   │       ├── analyzer/              # 智能分析引擎
│   │       │   ├── CodeAnalyzer.java
│   │       │   ├── ChangeSummarizer.java
│   │       │   ├── RiskDetector.java
│   │       │   └── ReviewSuggester.java
│   │       ├── context/               # 上下文收集
│   │       │   └── ContextCollector.java
│   │       └── server/                # HTTP 服务
│   │           ├── ReviewServer.java
│   │           ├── WebhookHandler.java
│   │           └── ReviewTaskManager.java
│   └── openai-code-review-test/       # Spring Boot 测试模块
└── Frontend/                          # 前端 Vue 项目
    ├── package.json
    ├── vite.config.js
    └── src/
        ├── main.js
        ├── App.vue
        ├── views/Home.vue             # 主视图（三栏布局）
        ├── components/
        │   ├── WelcomeScreen.vue      # 欢迎页（输入仓库地址）
        │   ├── LeftSidebar.vue        # 左侧导航（PR记录/配置）
        │   ├── MainContent.vue        # 中间内容（分析结果）
        │   ├── RightSidebar.vue       # 右侧（代码 Diff）
        │   ├── PRList.vue             # PR 列表（IDEA Git 树风格）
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
- Eclipse JGit（Git 操作）
- Auth0 JWT（智谱AI 认证）
- FastJSON2（JSON）
- Jetty（HTTP 服务）

### 启动方式
```bash
cd ai-code-review-init-project

# 命令行模式
mvn clean package -DskipTests
java -jar openai-code-review-sdk/target/xxx.jar <PR_URL>

# 服务模式
java -jar openai-code-review-sdk/target/xxx.jar --server --port=8080
```

### API 接口
- `POST /webhook` - GitHub Webhook 事件
- `GET /api/status` - 服务状态
- `GET /api/task` - 所有任务
- `GET /api/task/{taskId}` - 指定任务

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
npm run dev     # http://localhost:3000
npm run build   # 生产构建
```

### 页面流程
1. **欢迎页** - 全屏输入 GitHub 仓库地址
2. **IDE 布局** - 三栏：左侧导航 | 中间结果 | 右侧 Diff

### 核心状态（stores/review.js）
- `repoUrl` - 当前仓库地址
- `prNumber` - 当前 PR 编号
- `pullRequests` - PR 列表
- `reviewResult` - 分析结果
- `reviewStatus` - 审查状态
- `loading` / `error` - UI 状态

### API 对接（api/index.js）
- `getPullRequests(owner, repo)` - 获取 PR 列表
- `startReview(owner, repo, prNumber)` - 启动审查
- `getReviewStatus(taskId)` - 查询状态
- `getReviewResult(taskId)` - 获取结果

---

## AI 审查结果结构
```json
{
  "changeSummary": { "type", "purpose", "impact", "files" },
  "riskAnalysis": [{ "type", "level", "location", "suggestion" }],
  "improvementSuggestions": [{ "file", "priority", "category", "content" }]
}
```

---

## 常见开发任务

| 场景 | 命令 |
|------|------|
| 后端编译 | `cd ai-code-review-init-project && mvn clean compile` |
| 后端打包 | `mvn clean package -DskipTests` |
| 前端开发 | `cd Frontend && npm run dev` |
| 前端构建 | `npm run build` |
| 查看构建产物 | `Frontend/dist/` |
