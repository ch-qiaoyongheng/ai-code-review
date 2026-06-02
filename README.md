# AI Code Review - 智能代码评审工具

## 项目简介

AI Code Review 是一个基于智谱大模型的代码评审工具，帮助开发者提升 Pull Request 的 Review 效率与质量。

系统通过 GitHub Actions 配置，在目标仓库提交PR时自动触发代码评审，集成智谱AI（GLM模型）进行智能代码分析，并将评审结果推送到日志仓库，同时通过微信公众号自动发送到接收人微信。

演示demo：

[七牛云 × XEngineer 暑期实训营「第二批次议题」参赛作品demo视频_哔哩哔哩_bilibili]

(https://www.bilibili.com/video/BV1PmVD6nE3H/?spm_id_from=333.788.top_right_bar_window_history.content.click&vd_source=3ac65121bd3ffede08ea77f82f89b59f)

### 核心价值

**自动化**：目标仓库 PR 创建时自动触发评审操作，无需人工干预

**即时通知**：评审结束后，评审结果自动推送到目标仓库，并自动推送到评审人的微信上

- **智能化**：AI 分析代码变更，识别潜在问题
- **结构化**：生成变更总结、风险分析、改进建议
- **可视化**：Web 界面展示评审结果，支持代码 Diff 预览

---

## 技术架构

#### 整体架构

```
┌─────────────────────────────────────────────────────────────┐
│                      GitHub 生态                             │
├─────────────────────────────────────────────────────────────┤
│  GitHub 仓库 (openAl_coding)                                │
│       ↓ PR 创建                                             │
│  GitHub Actions 自动触发                                     │
│       ↓ 克隆代码                                            │
│  Gitee 仓库 (ai-code-review)                                │
│       ↓ 启动服务                                            │
│  Spring Boot 应用                                           │
│       ↓ 调用 AI                                            │
│  智谱AI API (GLM-4-Flash)                                   │
│       ↓ 保存结果                                            │
│  日志仓库 (openAI-code-review-log)                          │
│       ↓ 发送通知                                            │
│  微信公众号                                                 │
└─────────────────────────────────────────────────────────────┘
```

#### 后端技术

| 技术               | 版本      | 用途          |
| ---------------- | ------- | ----------- |
| **Java**         | 1.8     | 主要编程语言      |
| **Spring Boot**  | 2.7.12  | 应用框架        |
| **Spring MVC**   | -       | Web 框架      |
| **MyBatis Plus** | 3.5.3.1 | ORM 框架      |
| **MySQL**        | 8.0     | 生产数据库       |
| **H2**           | -       | 内存数据库（测试环境） |
| **Druid**        | 1.2.18  | 数据库连接池      |
| **Eclipse JGit** | 5.13.0  | Git 操作      |
| **FastJSON2**    | -       | JSON 序列化    |
| **Auth0 JWT**    | -       | 智谱AI API 认证 |
| **Google Guava** | -       | Token 缓存    |

#### 前端技术

| 技术             | 版本  | 用途     |
| -------------- | --- | ------ |
| **Vue**        | 3   | 前端框架   |
| **Vite**       | 5   | 构建工具   |
| **Naive UI**   | -   | UI 组件库 |
| **Pinia**      | -   | 状态管理   |
| **Vue Router** | -   | 路由管理   |

#### 外部服务

| 服务             | 用途                  |
| -------------- | ------------------- |
| **智谱AI API**   | GLM-4-Flash 模型，代码分析 |
| **GitHub API** | 获取 PR 信息、文件变更       |
| **微信公众号 API**  | 发送模板消息通知            |

---

## 使用指南

### 1. 本地开发

```bash
# 克隆代码
git clone https://gitee.com/qiao-yongheng/ai-code-review.git
cd ai-code-review/ai-code-review-init-project

# 编译项目
mvn clean compile

# 运行测试
mvn test -pl openai-code-review-sdk

# 打包
mvn clean package -DskipTests

# 启动服务
java -jar openai-code-review-sdk/target/openai-code-review-sdk-1.0.jar --server
```

### 2. 前端开发

**环境要求**：Node.js 18.18.0

```bash
cd Frontend

# 安装依赖
npm install

# 启动开发服务器
npm run dev    # 端口 3001

# 生产构建
npm run build
```

### 3. GitHub Actions 配置（非常重要）

请区分’目标仓库‘和我们的‘代码评审工具仓库’,前者为我们需要进行PR评审服务的仓库，后者为我们的核心工具仓库，下称为’核心代码仓库‘

1. 在’目标仓库‘创建 `.github/workflows/ai-review.yml`文件，将我们的‘核心代码仓库’的ai-code-review-init-project/.github/workflows/ai-review.yml的文件复制过去并提交。
2. 在‘目标仓库 ’Settings → Secrets 中添加：
   - `CODE_TOKEN`：GitHub Personal Access Token
   - `ZHIPU_API_KEY_SECRET`：智谱AI API 密钥
3. 即实现创建 PR时 触发 Actions流水线，完成PR提交->AI评审->结果自动推送





CODE_TOKEN的获取步骤：

1. 打开 你自己的GitHub → 点击右上角头像 → Settings

2. 左侧菜单拉到底 → Developer settings

3. 左侧菜单 → Personal access tokens → Tokens (classic)

4. 点击 Generate new token → Generate new token (classic)

5. 填写：
   
   - Note：随便写，比如 ai-code-review
   - Expiration：选择过期时间（建议 90 天或 No expiration）
   - Select scopes：勾选 repo（完整仓库权限）

6. 点击 Generate token

7. 立即复制 token（格式：ghp_xxxxxxxxxxxxxxxxxxxx），页面刷新后就看不到了
   
   然后把这个 token 填到目标仓库的 Settings → Secrets and variables → Actions → New repository secret，名称填CODE_TOKEN，值填刚才复制的 token。

### 4. 本地环境变量配置（非常重要）

在 IDEA 的 Run Configuration 中配置以下环境变量：

```
CODE_TOKEN=ghp_xxxxxxxxxxxxxxxxxxxx
ZHIPU_API_KEY_SECRET=xxxxxxxxxxxxxxxx.xxxxxxxxxxxxxxxx
```

**配置步骤**：

1. 打开 IDEA → Run → Edit Configurations
2. 选择 Spring Boot 启动类
3. 在 Environment variables 中添加：
   - `CODE_TOKEN`：GitHub Personal Access Token（用于访问 GitHub API）
   - `ZHIPU_API_KEY_SECRET`：智谱AI API 密钥（格式：`apiKey.apiSecret`）

**环境变量说明**：

| 变量名                    | 获取方式                                                                                 |
| ---------------------- | ------------------------------------------------------------------------------------ |
| `CODE_TOKEN`           | GitHub → Settings → Developer settings → Personal access tokens → Generate new token |
| `ZHIPU_API_KEY_SECRET` | 智谱AI 开放平台 → API 密钥 → 复制 apiKey.apiSecret                                             |

### 5. 配置微信公众平台

要实现自动发送评审结果到微信平台，需要四个参数：

| 参数     | 说明        | 示例                                    |
| ------ | --------- | ------------------------------------- |
| APPID  | 公众号应用ID   | wx57683******0e71                     |
| SECRET | 公众号应用密钥   | 975acfc460a96e**********8ba2c3da      |
| 模板ID   | 模板消息ID    | BJTJ2kPjcAjXq1g**********HUEP2A3sTVeo |
| OpenID | 接收通知的用户ID | oia6s2**********wzMspl0               |

下面是详细的配置步骤：

   一、登录测试号平台

1. 打开 https://mp.weixin.qq.com/debug/cgi-bin/sandbox?t=sandbox/login

2. 微信扫码登录（不需要认证，不需要公众号）
   
   二、获取 APPID 和 SECRET
   
   登录后页面直接显示：
- appID（测试号 appId）

- appsecret（测试号 appsecret）
  
  直接复制即可。
  
  三、获取用户 OpenID
  
  同一个页面往下拉，找到 用户列表：
1. 用你的微信扫描页面上的 测试号二维码（关注测试号）

2. 刷新页面，用户列表里会出现你的 微信号 和 OpenID

3. 直接复制 OpenID
   
   四、设置模板消息
   
   同一个页面继续往下拉，找到 模板消息接口：

4. 新增测试模板
   
   - 模板标题：随便写，比如 代码评审通知
   - 模板内容：填写模板字段，比如：
     项目名称：{{project.DATA}}
     审查结果：{{review.DATA}}

5. 点击 提交

6. 生成一个 模板ID，直接复制
   
   六、配置到项目里
   
   前端（stores/review.js）：
   appId: '你的appID',
   secret: '你的appsecret',
   templateId: '你的模板ID',
   openId: '你的OpenID'
   
   后端（Message.java）：
   private String touser = "你的OpenID";
   private String template_id = "你的模板ID";

## 核心功能

### 1. PR 变更总结

自动生成变更的结构化总结：

- **变更类型**：功能增强、Bug 修复、重构等
- **变更目的**：本次修改的主要目标
- **影响范围**：涉及的模块和文件
- **文件变更详情**：每个文件的修改说明

### 2. 风险代码识别

检测潜在的代码问题：

- **安全漏洞**：SQL 注入、XSS、敏感信息泄露
- **性能问题**：循环嵌套、内存泄漏、慢查询
- **逻辑错误**：空指针、边界条件、并发问题
- **代码规范**：命名规范、注释缺失、代码重复

### 3. Review 建议生成

提供针对性的改进建议：

- **优先级**：高、中、低
- **分类**：安全、性能、可读性、可维护性
- **具体建议**：详细的改进方案
- **位置标注**：具体到文件和行号

### 4. 微信公众号通知

审查完成后自动发送通知：

- **项目名称**：仓库名 + PR 编号
- **审查结果链接**：点击跳转到日志详情
- **模板消息**：结构化展示关键信息

### 5. Web 界面展示

可视化展示审查结果：

- **三栏布局**：左侧 PR 列表、中间结果展示、右侧代码 Diff
- **暗色主题**：Cursor/GitHub 风格
- **代码高亮**：支持多种编程语言
- **Markdown 渲染**：富文本展示审查报告

---

## 项目结构

### 后端结构

```
ai-code-review-init-project/
├── openai-code-review-sdk/                    # 核心 SDK 模块
│   ├── src/main/java/plus/gaga/middleware/sdk/
│   │   ├── OpenAiCodeReview.java              # 主类（双模式：命令行/服务）
│   │   ├── analyzer/                          # AI 分析引擎
│   │   │   ├── AiClient.java                  # AI 客户端
│   │   │   ├── ChangeSummarizer.java          # 变更总结
│   │   │   ├── CodeAnalyzer.java              # 代码分析器
│   │   │   ├── HierarchicalAnalyzer.java      # 分层分析器
│   │   │   ├── RiskDetector.java              # 风险检测
│   │   │   ├── ReviewSuggester.java           # 建议生成
│   │   │   └── model/                         # 分析模型
│   │   ├── controller/                        # 控制器层
│   │   │   ├── PRController.java              # PR 相关接口
│   │   │   ├── RepoController.java            # 仓库管理接口
│   │   │   └── ReviewController.java          # 审查相关接口
│   │   ├── service/                           # 业务逻辑层
│   │   │   ├── PRService.java                 # PR 服务接口
│   │   │   ├── RepoService.java               # 仓库服务接口
│   │   │   ├── ReviewRecordService.java       # 审查记录服务接口
│   │   │   ├── ReviewService.java             # 审查服务接口
│   │   │   ├── ReviewTaskManager.java         # 任务管理接口
│   │   │   └── impl/                          # 服务实现类
│   │   ├── mapper/                            # 数据访问层
│   │   │   ├── GithubRepoMapper.java
│   │   │   └── ReviewRecordMapper.java
│   │   ├── domain/                            # 数据模型
│   │   │   ├── context/                       # 上下文收集
│   │   │   ├── entity/                        # 实体类
│   │   │   ├── github/                        # GitHub API 集成
│   │   │   └── model/                         # 业务模型
│   │   ├── config/                            # 配置类
│   │   │   ├── MyBatisConfig.java
│   │   │   └── WebConfig.java
│   │   └── utils/                             # 工具类
│   │       ├── BearerTokenUtils.java
│   │       └── WXAccessTokenUtils.java
│   └── src/main/resources/
│       └── application.yml
├── sql/                                       # 数据库脚本
│   └── init.sql
└── openai-code-review-test/                   # 测试模块
```

### 前端结构

```
Frontend/
├── src/
│   ├── api/                         # API 接口
│   │   └── index.js
│   ├── components/                  # 组件
│   │   ├── WelcomeScreen.vue
│   │   ├── LeftSidebar.vue
│   │   ├── MainContent.vue
│   │   ├── RightSidebar.vue
│   │   └── MarkdownRenderer.vue
│   ├── views/                       # 页面
│   │   └── Home.vue
│   ├── stores/                      # 状态管理
│   │   ├── review.js
│   │   └── theme.js
│   ├── router/                      # 路由
│   ├── utils/                       # 工具函数
│   ├── styles/                      # 样式
│   └── App.vue
├── package.json
└── vite.config.js
```

### 仓库结构

```
核心代码仓库（Gitee）
https://gitee.com/qiao-yongheng/ai-code-review
└── ai-code-review-init-project/     # 后端代码 + 工作流配置

测试验证仓库（GitHub）
https://github.com/Qiao0019/openAl_coding
└── .github/workflows/ai-review.yml  # GitHub Actions 工作流

审查日志仓库（GitHub）
https://github.com/Qiao0019/openAI-code-review-log
├── 2026-05-31/                      # 按日期组织
│   ├── xxx.md                       # Markdown 格式
│   └── xxx.json                     # JSON 格式
└── review-index.json                # 审查索引
```

- **核心代码仓库（主仓库）**：https://gitee.com/qiao-yongheng/ai-code-review
- **测试验证仓库（辅助仓库）**：[GitHub - Qiao0019/ai-code-review-test: 测试Al代码审查工具的仓库 · GitHub](https://github.com/Qiao0019/ai-code-review-test)
- **审查日志仓库（辅助仓库）**：[GitHub - Qiao0019/openAI-code-review-log · GitHub](https://github.com/Qiao0019/openAI-code-review-log)

---

## 核心流程

### 1. GitHub Actions 自动触发

```yaml
# .github/workflows/ai-review.yml
on:
  pull_request:
    types: [opened, synchronize]

jobs:
  ai-review:
    runs-on: ubuntu-latest
    steps:
      - name: Clone code review tool from Gitee
        run: git clone --depth 1 ${{ env.REVIEW_TOOL_REPO }} review-tool

      - name: Build review service
        run: mvn -B clean package -DskipTests

      - name: Start review service
        run: java -jar "$JAR_FILE" --server &
        env:
          SPRING_DATASOURCE_URL: jdbc:h2:mem:testdb

      - name: Trigger AI review
        run: curl -X POST http://localhost:8080/webhook
```

### 2. AI 代码分析流程

```
1. 接收 PR 事件
      ↓
2. 获取 PR 信息（标题、描述、文件列表）
      ↓
3. 获取文件变更（Diff 内容）
      ↓
4. 收集上下文（模块关系、依赖信息）
      ↓
5. 调用智谱AI API 分析
      ↓
6. 生成结构化结果
      ↓
7. 保存到日志仓库
      ↓
8. 发送微信通知
```

### 3. 智能分析策略

```
快速模式（单文件 < 10 个）
      ↓
直接分析所有文件变更

分层模式（文件 >= 10 个）
      ↓
1. 全局分析：整体变更总结
      ↓
2. 模块分析：按模块分组分析
      ↓
3. 文件分析：单文件详细分析
      ↓
合并结果，去重优化
```

---

## API 接口

### 审查相关接口

| 接口                    | 方法   | 说明                   |
| --------------------- | ---- | -------------------- |
| `/webhook`            | POST | 接收 GitHub Webhook 事件 |
| `/api/review/start`   | POST | 提交审查任务               |
| `/api/review/status`  | POST | 查询审查任务状态             |
| `/api/review/result`  | POST | 获取审查结果               |
| `/api/review/history` | POST | 查询 PR 历史审查记录         |

### PR 相关接口

| 接口                | 方法  | 说明           |
| ----------------- | --- | ------------ |
| `/api/prs`        | GET | 获取仓库 PR 列表   |
| `/api/pr/details` | GET | 获取 PR 代码变更详情 |

### 仓库相关接口

| 接口                      | 方法     | 说明     |
| ----------------------- | ------ | ------ |
| `/api/repo/list`        | GET    | 查询仓库列表 |
| `/api/repo/add`         | POST   | 添加仓库   |
| `/api/repo/delete/{id}` | DELETE | 删除仓库   |

### 系统接口

| 接口                   | 方法  | 说明       |
| -------------------- | --- | -------- |
| `/api/status`        | GET | 查看服务状态   |
| `/api/task`          | GET | 查询所有任务状态 |
| `/api/task/{taskId}` | GET | 查询指定任务状态 |

## 部署架构

### 开发环境

```
本地开发
    ↓
MySQL 数据库
    ↓
Spring Boot 应用（端口 8080）
    ↓
Vue 前端（端口 3001）
```

### 生产环境（GitHub Actions）

```
GitHub PR 事件
    ↓
GitHub Actions（云端虚拟机）
    ↓
H2 内存数据库
    ↓
Spring Boot 应用（端口 8080）
    ↓
审查结果 → 日志仓库
    ↓
微信公众号通知
```

---

## 功能特性

### 已实现功能

- ✅ GitHub PR 代码变更获取
- ✅ 智谱AI API 集成（GLM-4-Flash）
- ✅ 结构化分析（变更总结、风险识别、改进建议）
- ✅ 智能分层分析策略（快速模式/分层模式）
- ✅ GitHub Actions 自动触发
- ✅ Webhook 实时响应
- ✅ 异步任务管理
- ✅ 微信公众号通知
- ✅ 审查日志持久化
- ✅ Vue 3 前端界面
- ✅ PR 列表查询
- ✅ 代码 Diff 预览
- ✅ 历史记录管理
- ✅ JSON 格式结果保存

### 待开发功能

- 🔲 支持更多 AI 模型（GPT-4、Claude）
- 🔲 自定义审查规则和提示词
- 🔲 团队协作和审查历史统计
- 🔲 IDE 插件集成
- 🔲 审查结果导出（PDF、HTML）

---

## 更新日志

### 2026-05-31

- ✅ 修复 GitHub Actions 环境启动失败问题（使用 H2 内存数据库）
- ✅ 新增 JSON 格式审查结果保存
- ✅ 更新微信模板 ID
- ✅ 前端支持从 GitHub 仓库读取 JSON 结果

### 2026-05-30

- ✅ 实现 GitHub Actions 自动触发
- ✅ 集成智谱AI API
- ✅ 实现微信公众号通知
- ✅ 完成 Vue 3 前端界面
