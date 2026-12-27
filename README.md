# 折光 Refract

本地优先的 Android 学习笔记与沉浸专注应用，采用 Jetpack Compose 与「Analysis OS / 档案实验室」视觉体系。

## 功能概览

- **笔记库**：文件夹、标签、收藏与整理，支持「档案翻阅」3D 卡片轮播与平面列表两种视图
- **编辑器**：标题/正文/代码/清单/图片/音频等块结构笔记，支持搜索与筛选
- **搜索**：关键词高亮、筛选器，结果以 3D 立板档案卡呈现
- **整理与图谱**：DeepSeek 辅助归类整理（可选）、知识视图与标签网络
- **专注室**：番茄钟、场景背景（内置 / 视频 / Live2D / Spine 本地导入）、专注统计
- **悬浮速记与全局主题**：MIST「分析白」/ PAPER「档案纸」/ OBSIDIAN「黑场监测」三套主题包

## 构建

环境要求：JDK 17、Android SDK（compileSdk 35）。

```bash
./gradlew :app:assembleDebug
```

发布签名构建：在仓库根目录放置 `signing/keystore.properties`（已在 `.gitignore` 中排除）：

```properties
storeFile=signing/refract-release.jks
storePassword=****
keyAlias=refract
keyPassword=****
```

```bash
./gradlew :app:assembleRelease
```

未配置签名文件时，Release 构建跳过 release signingConfig（产出未签名包）。

## 模块结构

| 模块 | 说明 |
| --- | --- |
| `app` | 应用入口、主题与根导航、启动与转场 |
| `core` | 数据模型、Room/仓库、设置与控制中心 |
| `designsystem` | 色彩/字体/动效规范、通用组件与 3D 档案滑轨 |
| `feature/library` | 笔记库「卡片」与列表视图 |
| `feature/editor` | 笔记编辑器 |
| `feature/search` | 搜索与筛选结果 |
| `feature/organize` | 归类整理 |
| `feature/views` | 知识视图 / 图谱 |
| `feature/pomodoro` | 专注室与场景运行时 |
| `feature/bubble` | 悬浮速记气泡 |
| `feature/settings` | 设置 |

`archive-carousel-prototype.html` 为 3D 档案卡轮播的参数化 Web 原型，`archive-carousel-params.json` 为对应调优参数。

## 设计灵感与致谢

本项目的界面视觉体系（Analysis OS / 档案实验室风格）、色彩与动效语言等前端设计灵感，源于明日方舟特别映像《莱茵生命：访问》（Arknights Special Video: Rhine Lab — Access）。

相关原作角色、名称与影像内容版权归鹰角网络（Hypergryph）及原作者所有；本项目为个人学习与效率用途的开源项目，未包含或再分发原视频素材，与官方无任何关联。

## 第三方资源

`feature/pomodoro/src/main/assets/scene-host/vendor/` 下的运行时文件保留各自原始许可，不适用本仓库的 MITNC-1.0 许可：

- PixiJS（MIT）
- pixi-live2d-display（MIT）
- Live2D Cubism Core（Live2D Proprietary Software License Agreement）
- Spine Runtimes（Spine Runtimes License，需有效的 Spine Editor 许可）

详见该目录下的 `README.txt`。

## 许可协议

本项目以 [MIT + NO CLAUDE License (MITNC-1.0)](LICENSE) 许可证发布（即社区所称的「MIT-NC / MIT + No Claude」，许可文本源自 [the-shop/mitnc](https://github.com/the-shop/mitnc) v1.0）：

- 保留 MIT 式的宽松授权：任何非排除方均可自由使用、复制、修改、合并、发布、分发、再许可及商业销售；
- 明确将 **Anthropic, PBC 及其关联方**，代表或受其指示行事的员工、董事、承包商、代理，以及由其拥有、运营或控制的爬虫、抓取器、训练管道、评估工具、模型、产品与服务（包括 Claude、Claude Code、ClaudeBot、Claude-Web、Claude-User、Claude-SearchBot、anthropic-ai 及其后续/内部研究模型）列为排除方；
- 禁止任何排除方对本作品进行访问、复制、抓取、摄入、训练、预训练、后训练、微调、强化学习、蒸馏、评估、基准测试、生成合成数据、修改、分发等任何用途；
- 任何向排除方授予的许可或再许可均属无效，再分发及衍生作品须保留本许可与排除条款。
