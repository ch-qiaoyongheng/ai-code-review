# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## 交互规范

- 每次回复时，称呼用户为"大哥"
- 未经用户明确允许，不得私自提交 commit、创建/切换分支、push 代码、创建 PR 等操作

## 项目概述

AI 代码评审工具，帮助开发者提升 Pull Request 的 Review 效率与质量。

**核心目标：** 了解开发者在代码评审中的真实需求，设计并实现一个以 AI 辅助分析为核心的工具。用户指定 GitHub PR，系统自动获取代码变更并智能分析，辅助发现问题。

**核心功能：**
- PR 变更总结：自动生成变更类型、目的、影响范围的结构化总结
- 风险代码识别：检测潜在的安全漏洞、性能问题、逻辑错误
- Review 建议生成：提供针对性的改进建议和最佳实践

**设计考量：**
- 分析准确性：通过结构化提示词和多轮分析提升准确率
- 上下文理解：收集 PR 信息、文件变更、模块关系等完整上下文
- 误报与漏报控制：分级风险提示，标注置信度
- 响应速度：合并分析、并行处理、智能策略选择
- 使用体验：双模式启动、Web 界面、实时状态查询

**技术架构：**
- 基于智谱AI（GLM模型）的代码审查引擎
- GitHub Actions 自动触发 + Webhook 实时响应
- Jetty HTTP 服务，支持 API 接口和 Webhook
- 结果推送到日志仓库，并通过微信公众号发送通知

**扩展方向：**
- 支持更多 AI 模型（GPT-4、Claude 等）
- 自定义审查规则和提示词
- 团队协作和审查历史统计
- IDE 插件集成

## 项目结构

这是一个 Maven 多模块项目（Java 8），位于 `ai-code-review-init-project/` 目录下：

- **openai-code-review-sdk**：核心 SDK 模块，包含代码审查主逻辑、智谱AI API 调用、GitHub API 集成、Git 操作、微信通知
- **openai-code-review-test**：Spring Boot 测试模块，用于本地开发测试

## 常用命令

```bash
# 进入项目目录
cd openai-code-review-240720-xfg-init-project

# 编译项目
mvn clean compile

# 打包 SDK（生成可执行 jar）
mvn clean package -pl openai-code-review-sdk

# 运行测试
mvn test -pl openai-code-review-sdk

# 跳过测试打包
mvn clean package -DskipTests
```

## 核心架构

### 主入口
`OpenAiCodeReview.java` 是主类，执行流程：
1. 读取环境变量 `CODE_TOKEN`（GitHub 令牌）和 `ZHIPU_API_KEY_SECRET`（智谱AI密钥）
2. 执行 `git diff HEAD~1 HEAD` 获取代码变更
3. 调用智谱AI GLM-4-Flash 模型进行代码评审
4. 将评审结果推送到 `openai-code-review-log` 仓库
5. 通过微信公众号模板消息发送通知

### 关键依赖
- **Eclipse JGit**：Git 操作（克隆、提交、推送日志仓库）
- **Auth0 JWT**：生成智谱AI API 的 Bearer Token
- **FastJSON2**：JSON 序列化/反序列化
- **Google Guava**：Token 缓存（30分钟过期）

### 外部服务集成
- **智谱AI API**：`https://open.bigmodel.cn/api/paas/v4/chat/completions`
- **微信公众号API**：发送模板消息通知

## 环境变量配置

运行时需要配置以下环境变量：
- `CODE_TOKEN`：GitHub 个人访问令牌，用于推送评审日志
- `ZHIPU_API_KEY_SECRET`：智谱AI API 密钥（格式：`apiKey.apiSecret`）

## GitHub Actions

`.github/workflows/main.yml` 配置了 CI 流程：
- 触发条件：所有分支的 push 和 pull_request
- 使用 JDK 11 编译
- 环境变量通过 GitHub Secrets 注入

## 开发注意事项

- 项目使用 Java 8 语法，maven.compiler.source/target 为 1.8
- SDK 模块使用 maven-shade-plugin 打包依赖到单个 jar
- 测试模块默认跳过测试（`skipTests=true`）
- 微信 APPID/SECRET 和智谱AI 密钥硬编码在代码中，生产环境应使用环境变量

## 开发进度记录

### 阶段一：基础功能（已完成）
- 实现 GitHub PR 代码变更获取
- 集成智谱AI API 进行代码评审
- 结果推送到日志仓库

### 阶段二：智能分析引擎（已完成）
- 新增 `analyzer/` 包，实现结构化分析
- ChangeSummarizer：生成变更总结
- RiskDetector：检测代码风险
- ReviewSuggester：生成改进建议
- CodeAnalyzer：协调三个分析模块

### 阶段三：上下文理解增强（已完成）
- 新增 `context/` 包，实现 PR 上下文收集
- ContextCollector：收集 PR 信息、文件变更、模块信息
- 支持智能分层分析策略（快速模式/分层模式）

### 阶段四：服务化改造（已完成）
- **新增文件：**
  - `server/ReviewServer.java` - HTTP 服务主类（Jetty）
  - `server/WebhookHandler.java` - GitHub Webhook 处理器
  - `server/ReviewTaskManager.java` - 异步任务管理器
- **核心功能：**
  - 双模式启动：命令行模式 + 服务模式
  - HTTP 服务：Jetty 服务器，监听 Webhook 事件
  - Webhook 接收：处理 GitHub PR 事件（opened/synchronize）
  - 异步任务管理：异步执行审查任务，支持并发
  - 合并分析：减少 API 调用次数（24次 → 3次）
  - 超时处理优化：确保即使超时也要保存已有结果
  - 提示词优化：返回详细的文件和模块信息
- **启动方式：**
  ```bash
  # 命令行模式
  java -jar xxx.jar <PR_URL>
  
  # 服务模式
  java -jar xxx.jar --server --port=8080
  ```
- **API 接口：**
  - `POST /webhook` - 接收 GitHub Webhook 事件
  - `GET /api/status` - 查看服务状态
  - `GET /api/task` - 查询所有任务状态
  - `GET /api/task/{taskId}` - 查询指定任务状态

### AI 审查结果结构
审查结果分为三部分：
1. **变更总结**（ChangeSummarizer）：变更类型、目的、影响范围、文件变更详情
2. **风险分析**（RiskDetector）：风险类型、等级、位置、建议（标注具体文件和模块）
3. **改进建议**（ReviewSuggester）：分类、优先级、内容、位置（标注具体文件和模块）

### 待清理文件
- `code-review-log/` - 测试时的临时日志目录，可删除
- `docs/curl/curl-glm-4.sh` - 过期的测试脚本，可删除

### 阶段五：前端界面（已完成）
- **技术栈：** Vue 3 + Vite 5 + Naive UI + Pinia + Vue Router
- **目录：** `Frontend/`
- **界面风格：** Cursor/GitHub 暗色主题，IDE 三栏布局
- **核心组件：**
  - `WelcomeScreen` - 欢迎页，高端输入框输入 GitHub 仓库地址
  - `LeftSidebar` - 左侧导航，包含 PR 记录（IDEA Git 树风格）和配置
  - `MainContent` - 中间内容区，展示分析结果（变更总结/风险分析/改进建议）
  - `RightSidebar` - 右侧代码 Diff 预览，支持文件树搜索
  - `MarkdownRenderer` - Markdown 渲染，代码高亮 + 复制
- **状态管理：** Pinia（review store 管理仓库/PR/分析状态，theme store 管理主题）
- **启动命令：**
  ```bash
  cd Frontend
  npm install
  npm run dev    # 开发模式，端口 3000
  npm run build  # 生产构建
  ```

### 待开发功能
- **阶段六：自动化触发** - 完善 GitHub Actions 集成

## 账号信息
- GitHub 用户名：Qiao0019
- 日志仓库：https://github.com/Qiao0019/openAI-code-review-log.git
