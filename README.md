# LittleQuiz 📚

一款面向小学生的 AI 做题 Android 应用，覆盖**语文、数学、英语**三个学科。每次展示一道题，学生作答后立即获得 AI 判定与讲解，然后右滑进入下一题。

## ✨ 核心功能

- **AI 自动出题**：每次打开应用或翻到下一题时，由 AI 自动生成一道符合小学阶段（1–6 年级）的题目。
- **多题型支持**：选择题（单选）、填空题、计算题、简短应用题等。
- **即时判题与讲解**：提交答案后立即判断对错，并展示正确答案、分步解析和鼓励性反馈。
- **学科轮换**：自动轮换语文、数学、英语，让学习更均衡。
- **题目预加载**：后台提前生成下一题，减少翻页等待。
- **安全存储**：API Key 通过 Android Keystore 加密后存储在本地，不以明文形式保存。
- **错误与重试**：网络超时、AI 返回异常时提供明确的错误提示和重试入口。

## 🖥️ 项目截图

> 应用启动后进入登录页，填写 API Key / Base URL / 模型名称后即可开始答题。

| 登录页面 | 答题页面 |
|---------|---------|
| _（待补充截图）_ | _（待补充截图）_ |

## 🏗️ 技术栈

| 类别 | 技术 |
|------|------|
| 语言 | Kotlin |
| UI | Android XML Views + ViewBinding + Material Components |
| 架构 | MVVM（ViewModel + StateFlow） |
| 网络 | Retrofit 2 + OkHttp 3 + Gson |
| 异步 | Kotlin Coroutines |
| 安全 | Android Keystore（AES/GCM 加密 API Key） |
| 构建 | Android Gradle Plugin 9.x |
| 最低 SDK | Android 7.0（API 24） |
| 目标 SDK | Android 16（API 37） |

## 📁 项目结构

```
LittleQuiz/
├── app/
│   └── src/main/java/com/example/widgetapp/
│       ├── LoginActivity.kt            # 登录页面（API Key 配置入口）
│       ├── LoginViewModel.kt           # 登录状态管理
│       ├── MainActivity.kt             # 答题主页面
│       ├── quiz/
│       │   ├── QuizModels.kt           # 数据模型（QuizQuestion, AnswerResult, QuizUiState）
│       │   ├── QuizViewModel.kt        # 答题业务逻辑与状态管理
│       │   ├── QuizAiRepository.kt     # AI 出题接口与 OpenAI 兼容实现
│       │   ├── QuizAiSettings.kt       # AI 配置与 Keystore 加密存储
│       │   └── QuizAiSettingsVerifier.k# 配置验证器
│       └── widget/                     # UI 组件框架
│   └── src/main/res/
│       ├── layout/                     # 页面布局 XML
│       ├── values/                     # 颜色、主题、字符串资源
│       └── drawable/                   # 背景与图标资源
├── docs/
│   ├── elementary-quiz-app-requirements.md   # 需求文档（简版）
│   └── widget-framework.md                   # Widget 框架说明
├── elementary-quiz-app-requirements.artifact.md  # 详细需求文档
├── gradle/libs.versions.toml            # 版本目录
└── settings.gradle.kts
```

## 🚀 快速开始

### 环境要求

- Android Studio（支持 AGP 9.x）
- JDK 11+
- Android 设备或模拟器（API 24+）

### 配置 AI 服务

应用需要一个兼容 OpenAI Chat Completions 格式的 AI 服务端点。

1. 复制示例配置文件：

   ```bash
   cp local.properties.example local.properties
   ```

2. 编辑 `local.properties`，填入你的 API 信息：

   ```properties
   QUIZ_AI_BASE_URL=https://your-ai-gateway.example.com/v1
   QUIZ_AI_MODEL=deepseek-chat
   QUIZ_AI_API_KEY=your-api-key-here
   ```

   > 也可以在应用启动后的**登录页面**中直接填写，配置会通过 Android Keystore 加密后保存在设备本地。

### 构建与运行

```bash
# Windows
gradlew.bat assembleDebug

# macOS / Linux
./gradlew assembleDebug
```

或在 Android Studio 中直接点击 **Run** 按钮。

## 🧩 工作原理

```mermaid
flowchart LR
    A[打开应用] --> B{已配置 API Key?}
    B -- 否 --> L[登录页面]
    L --> M[填写并验证 Key]
    M --> C
    B -- 是 --> C[AI 生成题目]
    C --> D[展示题目 + 答题区]
    D --> E[学生输入答案]
    E --> F[提交答案]
    F --> G[本地判题 + 展示解析]
    G --> H[后台预加载下一题]
    H --> I[右滑翻页]
    I --> C
```

### AI 出题流程

1. `QuizViewModel` 调用 `QuizAiRepository.generateQuestion()`，传入学科和最近题目列表（避免重复）。
2. Repository 构造 system prompt（限定小学范围、要求 JSON 格式输出）和 user prompt，通过 Retrofit 调用 AI 服务。
3. 返回的 JSON 被解析为 `QuizQuestion` 对象，包含题干、选项、正确答案和解析。
4. 应用初始加载时会批量生成多道题目，后续翻页时从预加载缓存中取出，同时后台补充新题。

### 判题流程

- 客观题（选择题、填空题）：使用本地标准答案进行确定性比对，无需额外 AI 调用。
- 提交后立即展示对错判定、正确答案和预设的分步解析。

## ⚠️ 安全注意事项

> [!IMPORTANT]
> - API Key 通过 **Android Keystore + AES/GCM** 加密后存储在设备本地，不会以明文形式出现在 SharedPreferences 中。
> - OkHttp 日志级别设为 `BASIC`，**不会记录请求头和响应体**，避免泄露 Authorization 信息。
> - 生产环境建议通过**后端代理** AI 请求，不在客户端内嵌密钥。

## 📖 相关文档

- [详细需求文档](elementary-quiz-app-requirements.artifact.md) — 完整的功能需求与验收标准
- [需求文档（简版）](docs/elementary-quiz-app-requirements.md) — 核心需求概述
- [Widget 框架说明](docs/widget-framework.md) — UI 组件框架文档

## 📜 License

本项目仅供学习和参考使用。
