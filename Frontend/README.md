# AI Code Review Frontend

基于 Vue 3 的智能代码评审工具前端界面，采用 Cursor/Git 风格的暗系专业设计。

## 功能特性

- **GitHub PR 配置**：支持输入仓库地址，自动加载 PR 列表
- **AI 分析结果展示**：变更总结、风险分析、改进建议三大模块
- **Markdown 渲染**：支持完整的 Markdown 语法和代码高亮
- **代码差异预览**：右侧边栏展示文件变更详情
- **历史记录**：保存最近 10 次分析结果
- **主题切换**：支持深色/浅色主题切换
- **响应式布局**：三栏布局支持拖拽调整宽度

## 技术栈

- **框架**：Vue 3 + Composition API
- **构建工具**：Vite 5.x
- **UI 组件库**：Naive UI
- **Markdown 渲染**：marked + highlight.js
- **网络请求**：axios
- **状态管理**：Pinia
- **路由**：Vue Router
- **字体**：JetBrains Mono (代码) + Inter (正文)

## 项目结构

```
Frontend/
├── public/
│   └── vite.svg
├── src/
│   ├── api/
│   │   └── index.js          # API 接口封装
│   ├── assets/                # 静态资源
│   ├── components/
│   │   ├── ChangeSummary.vue      # 变更总结组件
│   │   ├── ConfigPanel.vue        # 配置面板组件
│   │   ├── ImprovementSuggestions.vue  # 改进建议组件
│   │   ├── LeftSidebar.vue        # 左侧边栏组件
│   │   ├── MarkdownRenderer.vue   # Markdown 渲染组件
│   │   ├── MainContent.vue        # 主内容区组件
│   │   ├── RightSidebar.vue       # 右侧边栏组件
│   │   └── RiskAnalysis.vue       # 风险分析组件
│   ├── router/
│   │   └── index.js          # 路由配置
│   ├── stores/
│   │   ├── review.js         # 审查状态管理
│   │   └── theme.js          # 主题状态管理
│   ├── styles/
│   │   ├── global.scss       # 全局样式
│   │   ├── theme.js          # Naive UI 主题配置
│   │   └── variables.scss    # SCSS 变量
│   ├── utils/
│   │   ├── request.js        # axios 封装
│   │   └── storage.js        # 本地存储工具
│   ├── views/
│   │   └── Home.vue          # 主页面
│   ├── App.vue               # 根组件
│   └── main.js               # 入口文件
├── .eslintrc.cjs             # ESLint 配置
├── .prettierrc.json          # Prettier 配置
├── index.html                # HTML 入口
├── package.json              # 项目依赖
├── vite.config.js            # Vite 配置
└── README.md                 # 项目说明
```

## 安装与运行

### 环境要求

- Node.js >= 16.0.0
- npm >= 8.0.0 或 yarn >= 1.22.0

### 安装依赖

```bash
# 使用 npm
npm install

# 或使用 yarn
yarn install
```

### 开发模式

```bash
# 启动开发服务器
npm run dev

# 或
yarn dev
```

访问 http://localhost:3000 查看效果。

### 构建生产版本

```bash
# 构建生产版本
npm run build

# 或
yarn build
```

构建产物将输出到 `dist` 目录。

### 代码检查

```bash
# ESLint 检查
npm run lint

# 或
yarn lint
```

## 配置说明

### API 代理配置

在 `vite.config.js` 中配置 API 代理：

```javascript
server: {
  proxy: {
    '/api': {
      target: 'http://localhost:8080',  // 后端服务地址
      changeOrigin: true
    }
  }
}
```

### 主题自定义

在 `src/styles/theme.js` 中可以自定义 Naive UI 的主题配置，包括：

- 颜色系统
- 字体配置
- 间距和圆角
- 组件样式

## 设计规范

### 色彩系统

- **主色调**：GitHub 蓝 (#2385ff)
- **成功色**：绿 (#2ea043)
- **警告色**：黄 (#d29922)
- **错误色**：红 (#f85149)
- **背景色**：深灰渐变 (#0d1117 → #161b22)

### 字体

- **代码字体**：JetBrains Mono
- **正文字体**：Inter

### 布局

- **三栏布局**：左侧导航 + 中间内容 + 右侧预览
- **可拖拽**：支持拖拽调整侧边栏宽度
- **响应式**：支持 1080p 及以上分辨率

## 使用说明

1. **配置 GitHub 仓库**
   - 在顶部配置栏输入 GitHub 仓库地址（HTTPS 格式）
   - 系统自动加载该仓库的所有开放 PR

2. **选择 PR**
   - 从下拉列表中选择要分析的 PR
   - 可以点击刷新按钮更新 PR 列表

3. **开始分析**
   - 点击"开始分析"按钮启动 AI 审查
   - 分析过程中显示进度条和当前处理文件

4. **查看结果**
   - **变更总结**：查看 PR 基本信息和 AI 生成的变更摘要
   - **风险分析**：查看高、中、低风险问题
   - **改进建议**：查看分文件的改进建议，支持标记为已解决或忽略

5. **代码预览**
   - 右侧边栏展示文件变更树
   - 点击文件查看详细变更

6. **历史记录**
   - 左侧边栏查看历史分析记录
   - 点击历史记录可快速加载结果

## 开发规范

### 代码风格

- 使用 ESLint + Prettier 进行代码格式化
- 遵循 Vue 官方风格指南
- 使用 Composition API 和 `<script setup>` 语法

### 组件规范

- 每个组件不超过 300 行代码
- 关键逻辑添加清晰的注释
- 使用 PascalCase 命名组件

### 提交规范

使用语义化的提交信息：

- `feat`: 新功能
- `fix`: 修复 Bug
- `docs`: 文档更新
- `style`: 代码格式调整
- `refactor`: 代码重构
- `test`: 测试相关
- `chore`: 构建/工具链更新

## 后端接口

前端需要配合后端服务使用，接口说明：

| 接口 | 方法 | 说明 |
|------|------|------|
| `/api/prs` | GET | 获取仓库的 PR 列表 |
| `/api/pr/details` | GET | 获取 PR 详情 |
| `/api/review/start` | POST | 开始代码审查 |
| `/api/review/status/:taskId` | GET | 获取审查状态 |
| `/api/review/result/:taskId` | GET | 获取审查结果 |
| `/api/status` | GET | 获取服务状态 |
| `/api/tasks` | GET | 获取所有任务 |

## 浏览器支持

- Chrome >= 87
- Firefox >= 78
- Safari >= 14
- Edge >= 88

## 许可证

MIT License
