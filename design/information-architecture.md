# 产品信息架构基线（M1/M2 定稿）

> **设计依据**：[Design_v0.2.md](file:///home/lycoris/projects/Legado/docs/Design_v0.2.md)、[design-system.md](file:///home/lycoris/projects/Legado/design/design-system.md) 与 [design-tokens.json](file:///home/lycoris/projects/Legado/design/design-tokens.json)。
> **架构定位**：`Agent-first, UI-not-chat-only` — 3 个一级内容入口（书架 / 发现 / 听书）+ 多功能晶球与上下文感知 Agent 层 + 常驻听觉会话层，总页面严格控制在 11 个核心承载面内。

---

## 1. 全局立体信息架构

```mermaid
flowchart TD
    Shell["应用主壳层 (App Shell · 自然玻璃与纯净纸张双轨)"]
    Shell --> Nav["底部主导航 (悬浮玻璃双岛 + 多功能晶球)"]
    Shell --> OrbFan["长按晶球滑动 · 纯图标径向三气泡 (恢复/收起浮条 · 全屏播放 · 语音指令)"]
    Shell --> Mini["同心全胶囊迷你听书浮条 (正圆碟片 + 隐式底轨进度 + 可收纳)"]
    Shell --> Agent["助手会话 (半屏 ↔ 全屏 · 对话内操作 · 快捷命令)"]

    Nav --> Tab1["L1 · 书架 (Bookshelf · 在读 Hero 卡 + 三列藏书架)"]
    Nav --> Tab2["L1 · 发现 (Discover · /search 零 Token 直搜与书源列表)"]
    Nav --> Tab3["L1 · 听书 (Listen · 有声书库 / 待生成配音双分区)"]

    Tab1 --> Reader["L2 沉浸 · 滚动式阅读器 (纯净通底纸张 + 悬浮自然玻璃菜单 + 可调速自动滚动)"]
    Tab1 -->|找书| Agent
    Tab1 --> Detail["L2 · 书籍详情与目录 (M3)"]
    Tab1 --> Prefs["L2 · 偏好与数据 (M5)"]
    Tab2 -->|搜索| Agent
    Tab2 -->|导入 TXT| Tab1

    Tab3 --> Player["L2 沉浸 · 全屏多角色播放器 (M2核心)"]
    Tab3 -->|配音| Agent
    Mini --> Player
    OrbFan --> Mini
    OrbFan --> Player
    OrbFan --> Agent

    Player --> SubSheets["模态子抽屉 · 角色与声线 / 目录与单章重试 / 语速 / 睡眠定时"]
    Reader --> Player

    Agent -.->|"/search 0 Token 书源直搜 / AI 语义找书"| Tab2
    Agent -.->|"浅色和深色模式即时切换"| Shell
    Agent --> Casting["书籍配音 · 角色声线、章节范围、合成进度"]
    Casting --> Player
```

---

## 2. 本轮（M1 + M2）与后续阶段（M3–M5）边界

| 模块 / 页面 | 归属阶段 | 本轮（M1/M2）呈现要求 |
|---|---|---|
| 设计系统、Token、自然玻璃（Natural）× 浅深双模式 + 双域同心圆角 | **M1** | 100% 完整落盘，悬浮铬层 `9999px` 与内容卡片 `22px/11px` 严整统一 |
| 应用外壳 + 悬浮双岛主导航 + 多功能晶球纯图标径向手势 | **M2** | 100% 完整落盘、支持长按滑动气泡、三尺寸 Android 视口验收 |
| **书架首页（Bookshelf）** | **M2** | 最终产品级视觉与交互（含去套娃 Hero 在读卡、发丝线断点续跑行、三列书封网格、空态预览） |
| **悬浮迷你听书浮条（Mini-Player）** | **M2** | 56px 同心全胶囊，与全屏播放器状态联动，收起后可通过晶球径向气泡原位恢复 |
| **助手会话** | **M2** | 半屏↔全屏会话、试听建议、`/` 快捷操作、统一的书籍配音界面，支持 `/search` 书源直搜 |
| **全屏多角色播放器（Fullscreen Player）** | **M2** | 封面动态氛围光、说话人自然玻璃胶囊与双行衬线台词、边听边合成缓冲钳制光学进度轨、五键播控与四类无套娃子抽屉 |
| 完整书城、本地 TXT 分章与 EPUB 解析、阅读器排版 | **M3** | M2 提供书源列表、书源搜索、本地 TXT 正文导入与阅读预览 |
| 角色与配音工作台独立专页、有声化后台监控专页 | **M4** | M2 在 Agent 焦点卡与播放器子抽屉内闭环核心体验，独立专页留待 M4 |
| 偏好与数据完整管理页（BYOK 密钥 / 记忆库） | **M5** | M2 在评审台与 Agent 外观回执卡中验证实时联动，独立设置页留待 M5 |

---

## 3. 核心交互与审美红线

1. **拒绝聊天框堆砌**：播/停、切章、快进退 15s、进度拖拽、语速、定时、角色试听与声线锁定均为零延迟原生直触控件。
2. **零冗余重合容器**：听书页绝不重复放置与底部迷你浮条功能重叠的顶部播放大卡；卡片与子抽屉绝不套娃多层灰盒。
3. **直搜不费 Token**：`/search <关键词>` 严格直连已启用书源做本地/规则关键词检索（明确标注 `0 Token`），仅自然语言找书才调用大模型。
4. **正文绝对纯净**：阅读正文画布严守 `0 玻璃、0 模糊`，与悬浮自然玻璃铬层边界分明。

---

## 4. Android 全局模态返回栈（`Escape` / 系统返回键严格优先级）

全局键盘 `Escape` 与模拟 Android 返回键严格遵循如下无歧义单步出栈顺序：

1. 收起多功能晶球径向气泡（`orbMenuOpen -> false`）
2. 全局 Agent 全屏面板退回半屏（`agentMode: 'full' -> 'half'`）
3. 关闭全局 Agent 半屏面板（`agentMode: 'half' -> 'closed'`，焦点归位触发前元素）
4. 关闭全屏播放器当前子抽屉（`playerDrawer -> 'none'`，底层舞台恢复常亮）
5. 阅读器内部按序退栈：关闭目录/排版/搜索子抽屉 -> 关闭段落操作浮条 -> 退出自动滚动 -> 收起悬浮菜单 -> 退出阅读器返回书架（`readerBookId -> null`）
6. 收起全屏播放器：若由阅读器进入则原路返回阅读器并恢复原滚动位置（`playerOpen -> false`，恢复 `readerBookId`），否则收起至底部迷你听书浮条（自动展开浮条）
7. 从「发现 / 听书」一级标签归位至「书架」首页（`activeTab -> 'bookshelf'`）
8. 若处于冷启动空书架预览态，退出空态恢复默认书架（`emptyMode -> false`）
