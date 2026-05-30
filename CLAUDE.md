# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## 交互规范

- 每次回复时，称呼用户为"大哥"
- 未经用户明确允许，不得私自提交 commit、创建/切换分支、push 代码、创建 PR 等操作

## 项目概述

基于智谱AI（GLM模型）的代码审查插件，用于自动化代码评审流程。项目通过 GitHub Actions 在代码推送时自动触发，获取 Git diff 变更，调用智谱AI API 进行代码评审，将结果写入日志仓库，并通过微信公众号发送通知。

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
