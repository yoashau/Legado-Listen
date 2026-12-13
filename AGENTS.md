# Legado 的界面设计

Legado 是一款阅读和听书应用。打开书架，最显眼的应该是书。打开阅读器，最显眼的应该是正文。按钮、提示和背景都不能抢走用户对内容的注意力。

先把界面做得好看、协调，再完善不同设备上的显示效果。只要文字清楚、常用功能好找、操作依然顺手，就优先选更美观的方案。

做新页面前，先在应用里找一个用途相近的页面，沿用它的布局和控件。几个页面都要用的控件，只写一次。例如“添加音色”和“导入书源”共用一套弹窗布局，改一次“文件”按钮的位置，两个弹窗就会一起更新。

## 标题、内容和按钮怎么放

**普通卡片和弹窗的标题行只放标题。** 页面顶部的导航栏和主页面的大标题是例外，旁边可以放作用于整页的按钮。

- **书架、发现、听书、我的**各有一个靠左的大标题。书架右上角可以放“搜书”和“添加书籍”，因为它们都和整个书架有关。列表滚到底时，最后一项要能完整露在底栏和迷你播放器上方。
- **二、三级页面**左上角放返回键，后面紧跟页名。右上角只留对整页有用的操作，例如“音色管理”里的添加按钮。同类页面的返回键、页名和第一项内容的位置保持一致。
- **页面里的卡片**，标题放在卡片里面，靠左单独占一行。说明、数量、状态和操作都从下一行开始。只有一个条目且名称已经说清用途时，可以省掉分组标题。
- **弹窗**也遵守这个规则。标题右侧不放“关闭”“更多”“文件”等按钮。

以“添加音色”为例。用户点“音色管理”右上角的加号后，弹窗里的内容按这个顺序排列。

```text
添加音色

[ 手动 | 链接或文本 ]  [ 文件 ]
[ 音色名称                    ]
[ 其他输入项                  ]

[    取消    ]   [    添加    ]
```

“文件”是导入音色的一种方式，所以和另外两种方式放在一起。“导入书源”也这样排。表单太长时，让中间的内容滚动。底部两个按钮等宽，左边取消，右边提交。键盘弹出后，要能看到正在填写的内容，也能完成提交。

分组列表照着“我的”做。“配音”是分组标题，右边留空。“音色管理”是下面的一行，右边可以显示音色数量和进入箭头。开关也放在它控制的那一行。整组共用一块玻璃，行与行之间用细线分开，不给每一行再套一张卡片。

如果一页上挤满了标题、提示和按钮，先删掉重复的文字，把相关操作移到对应内容旁边。调圆角、阴影和透明度解决不了拥挤的问题。

## 怎样让各个页面看起来像同一个应用

**对齐与文字。** 把两个同类页面并排看。页边距、卡片内的留白、分组间距、图标和文字的起点都应对齐。同一级标题使用相同的字号、字重和颜色。正文清晰，辅助信息稍淡。蓝色用于主操作和选中项，红、黄、绿分别用于危险、警告和成功。书封保留自己的颜色。

**按钮和图标。** 同一个操作在不同页面沿用相同的名称、图标和用法。同一组按钮的大小、形状、图标粗细和按压效果要一致。使用现有的圆角图标，返回箭头等跟随文字方向翻转。只有图标的按钮也要给屏幕阅读器提供名称。

**文案和通知。** 按钮直接写“添加”“导入”“保存”。同组标签尽量用相近的字数和句式。用户选完章节，界面已经显示了范围，就不用再写“仅分析……”。如果清理缓存会删除全部已合成音频，就要在确认前说清楚。操作失败时，告诉用户原因和下一步能做什么。

列表为空时，一句说明加一个必要的操作入口就够了。保存成功等短暂提示用应用现有的顶部通知。不要另做一套通知，也不要把提示长期留在页面里。

**玻璃质感。** 所有容器和控件都使用 Liquid Glass，包括弹窗里的按钮、输入框、开关和滑杆。打开书架的“添加书籍”弹窗，对照它检查其他页面。

- 透过弹窗能看到柔化、略有折射的背景。弹窗里的那组菜单也能透光，边缘有细微亮边。
- 背景流动时，玻璃上的明暗会跟着变，文字和图标保持清晰、稳定。
- 主按钮、选中项和禁用项仍能看出玻璃质感。若几层叠在一起变成一片白、一块黑或一层浓雾，就需要调整。

**背景和动效。** 保留 React Bits Iridescence Classic 的曲面形态、连续流动和触摸响应。浅色用冷银灰，深色用墨蓝灰。用同一色系的明暗变化表现流动，避免彩虹渐变和到处飘动的彩色光斑。

主页面的背景动感最明显，进入下一层页面后减弱，播放器里再弱一些。阅读正文使用静止的纸面，字体和排版遵循用户设置。系统关闭动画时保持静止，旧设备沿用现有的静态背景。

切换主 Tab 时淡入淡出，进入子页和返回时向相反方向滑动，按钮按下时轻微缩小，松手后回弹。动画不能打断滚动。

**阅读器和播放器。** 上下菜单都用浮动玻璃栏，同级操作使用同一套图标按钮。不要上面一排实心圆按钮，下面一排裸图标。菜单收起后，让用户专注于正文或封面。

阅读器必须能连续向两个方向滚动。读到章末自动接上下一章，往回滚也能直接看到上一章。经过章节交界时不能停住或跳位。“上章”和“下章”只供快速跳转。改界面时保留阅读位置、书签和章节定位。

## 改完后怎么检查

1. 先打开改过的页面，再打开一个同类页面作比较。检查标题、按钮、间距、文字和图标。改了共用组件，就逐个检查使用它的入口。例如改了导入弹窗，要从音色管理首页、音色分组页和书源管理页分别打开看。
2. 在 MuMu 模拟器上看浅色和深色效果。涉及动效时观察一段完整的操作过程。改了阅读器滚动时，实际滚过章节交界，再往回滚一次。
3. 按这次改动涉及的功能，检查空列表和长内容的显示，看看控件在选中、禁用、加载中和失败时能否看清。试一下键盘弹出和返回，再检查窄屏、放大字体和系统栏遮挡。
4. 发现问题就改完再看。交付时说明实际检查了什么、还有什么没验证。只编译过就写明没看过实际界面，只在模拟器上检查过就写明没在真机上测试。

## 现有代码在哪里

以下路径从 `android/src/main/kotlin/io/legado/app/inkaura/ui/` 开始。

| 要做什么 | 现有实现 |
| --- | --- |
| 主页面 | `components/Gallery.kt` 中的 `PrimaryList` |
| 普通子页 | `AmbientGlassScreen` 和 `FullScreenTopBar` |
| 设置页 | `screens/SettingsScreens.kt` 中的 `SettingsPage` 和 `SettingsCard` |
| 阅读器和播放器菜单 | `components/StageChrome.kt` 中的 `StageHeader`、`StageBar`、`StageAction` |
| 动态背景 | 共用 `AmbientGalleryCanvas` 和全局动画状态，效果见 `theme/Iridescence.kt` |
| 顶部通知 | 调用 `appState.showToast(...)`，由 `shell/LegadoShell.kt` 展示 |

常用控件见 `components/Gallery.kt`、`glass/LiquidGlass.kt` 和 `glass/GlassControls.kt`。

| 用途 | 组件 |
| --- | --- |
| 分组标题 | `PanelHeading`、`SectionTitle` |
| 列表行与分隔线 | `NavigationRow`、`RowDivider` |
| 长列表 | `glassRows` |
| 空列表 | `GalleryEmpty` |
| 卡片 | `GallerySurfaceCard` |
| 弹窗、标题与底部按钮 | `GlassDialog`、`DialogTitle`、`DialogButtons` |
| 操作菜单 | `ActionMenu` |
| 单选弹窗 | `ChoiceDialog` |
| 确认弹窗 | `ConfirmDialog` |
| 添加音色、导入书源 | `ImportDialog` |
| 独立圆形按钮 | `LiquidGlassOrbButton` |
| 带文字的按钮 | `GlassActionPill` |
| 工具栏图标按钮 | `GlassIconButton` |
| 输入框 | `GalleryTextField` |
| 分段选择 | `GlassSegments` |
| 开关 | `GlassSwitch` |
| 滑杆 | `GlassSlider` |
| 进度条 | `GlassProgress` |

内嵌区域用 `liquidGlassInset`，从所在的卡片或弹窗取背景。浮动栏用 `liquidGlassChrome`，从下方页面取背景。不要跳过外层玻璃直接取最底层画面，也不要把控件自己的文字和图标一起折射。成组的小按钮可以共用玻璃底，按需用 `glassFinish` 处理边缘。

间距取自 `theme/Layout.kt` 的 `LocalPageMetrics`。字体和颜色用 `theme/LegadoTheme.kt` 的现有样式。文字按主次使用 `inkPrimary`、`inkSecondary`、`inkTertiary`。

| 文字用途 | 主题样式 |
| --- | --- |
| 主页面大标题 | `displaySmall` |
| 普通子页和弹窗标题 | `titleLarge` |
| 分组标题 | `titleMedium` |
| 列表条目名称 | `titleSmall` |
| 普通正文 | `bodyMedium` |
| 辅助说明 | `bodySmall` |

# Legado 维护细节

## 更新 Android 内置的 Pixiv 小说书源

上游是 [DowneyRem/PixivSource](https://github.com/DowneyRem/PixivSource)。同步仓库根目录发布的 `pixiv.json`，只取 `bookSourceUrl` 为 `https://www.pixiv.net/novel` 的 Sigma 小说主源。上游 `src/bookSource/pixiv/` 便于对照源码，内容可能领先于正式发布的 JSON。

- `android/pixiv/upstream.json` 保存上游提交号和原始主源。只用同步脚本更新。
- `android/pixiv/sync.py` 负责提取和适配。构建时由 `android/prepare.py` 离线生成 APK 内的 `assets/pixiv.json`。不要直接改 `android/build/sigma/` 下的生成文件。
- `android/pixiv/session.js` 负责登录、会话检查和退出。浏览器确认时读取主站 Cookie 的改动在 `android/prepare.py`。保留其他书源的浏览器行为。
- `android/src/main/kotlin/io/legado/app/inkaura/` 中的 `SourceLibrary.kt` 负责安装、迁移和重新导入，`InkAuraServices.kt` 负责账号状态和搜索入口。更新时保留已有书籍的来源键、启停状态和排序，用户已删除的书源不自动重装。

### 同步步骤

在项目根目录执行。已有上游检出时，也可直接把同步命令的路径换成该目录，脚本读取其已提交的 HEAD。

```sh
upstream=$(mktemp -d)
git clone --depth 1 https://github.com/DowneyRem/PixivSource.git "$upstream"
python3 android/pixiv/sync.py --sync "$upstream"
git diff -- android/pixiv/upstream.json
```

核对书源版本、登录流程、请求头、搜索、详情、目录和正文规则。若上游调整了登录逻辑或脚本报定位失败，先对照新旧规则，再修改 `sync.py` 和 `session.js`。避免恢复登录前误报、搜索时清 Cookie 或在日志中输出令牌。仅上游开发源码变化时，无需为了更新提交号而重新发布。

```sh
./android/build.sh --prepare
(cd android/build/sigma && "${GRADLE_BIN:-./gradlew}" :app:testAppReleaseUnitTest --tests 'io.legado.app.inkaura.*')
```

回归测试见 `android/src/test/kotlin/io/legado/app/inkaura/PixivSourceTest.kt`。发布时按 `android/README.md` 更新版本并运行 `./android/build.sh`。在 MuMu 检查首次安装、旧版覆盖、删除后重启、重新导入、登录取消和确认。具备测试账号时，继续验证登录后首次搜索、打开章节、重启后搜索、退出和换号。不要提交账号数据或含 Cookie 的日志。
