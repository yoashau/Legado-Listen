# 追加 200 轮微距细节独立自查与精修全记录（R001–R200）

> **完成进度**：已完成 **50 / 200 轮** 独立审查—设计师评估—微距打磨闭环（叠加前序 50 轮总计 **250 轮** 审查打磨）。
> **评估汇总**：采纳并落地 **43** 轮 · 部分采纳并精修 **3** 轮 · 审定已达最优保持克制 **4** 轮 · 全程 `tsc -b && vite build` 零错误通过。
> **覆盖维度**：字号阶梯、整百字重、行高与中西混排、水平对齐导轨、三级同心圆角、跨容器小按钮与微组件统一、Icon 光学重心与抗锯齿、UI 文案字数精炼、Android 返回键模态优先级栈、多功能纯晶球交互、三视口极限适配与无障碍体验。

---

## 第 001 轮 · [字号阶梯] 建立标准整数像素字号阶梯令牌 (--fs-2xs 至 --fs-display)
- **审查文件**：`prototype/src/styles/tokens.css`, `prototype/src/components/LiquidGlassDefs.tsx`, `design/design-tokens.json`, `design/design-system.md`, `design/navigation-comparison.md`, `design/information-architecture.md`
- **独立审查发现（medium）**：针对【字号阶梯】维度对指定 6 个文件及下游样式引用进行了微距核查，发现核心字体尺寸与行高令牌在设计系统底层完全缺失（全局搜索 `--fs-` 与 `--lh-` 均为 0 匹配），导致下游样式被迫硬编码大量 `.5px` 半像素字号与离散行高：
1. `prototype/src/styles/tokens.css`（`:root` 第 9–25 行）：仅定义了 `--font-ui` / `--font-serif` / `--font-mono`、字重阶梯 `--fw-regular`–`--fw-bold`（400/500/600/700）与字距 `--ls-display` / `--ls-title` / `--ls-numeric`，未定义任何标准整数像素字号令牌（`--fs-2xs` 至 `--fs-display`）及配对行高令牌（`--lh-2xs` 至 `--lh-display`）。
2. 下游连锁半像素失真实测：因缺少整数阶梯约束，`agent.css`（10.5px/11.5px/12.5px/13.5px，如 L71/L182/L188/L359）、`navigation.css`（10.5px/11.5px/12.5px/13.5px，如 L94/L257/L392/L433）、`bookshelf.css`（10.5px/11.5px/12.5px/14.5px/15.5px，如 L87/L122/L143/L268/L456）、`base.css`（9.5px/10.5px/11.5px，如 L140/L248/L781）与 `player.css`（11.5px/12.5px/13.5px，如 L123/L191/L374）普遍出现 `.5px` 半像素字体，破坏 CJK 字体在非整数 DPR 下的基线锐度，且行高混用无单位小数（`1.24`–`1.55`）与离散像素值（`13px`–`32px`）。
3. `design/design-tokens.json`（`typography` 第 259–277 行）：仅包含 `fontFamily`、`fontWeight`、`letterSpacing`、`numericVariant`，缺少 `fontSize` 与 `lineHeight` 映射对象。
4. `design/design-system.md`（第 3 节第 4 条第 93–96 行）：仅固化了整百字重阶梯与 `--ls-numeric`，未建立整数像素字号阶梯与配对行高规范表（注：第 92 行 `.seek15-glyph__num` 的 `8px`/`9px` 属于图标内嵌字模特例，应予以保留区分）。
5. `prototype/src/components/LiquidGlassDefs.tsx`（第 1–79 行）、`design/navigation-comparison.md`（第 1–65 行）、`design/information-architecture.md`（第 1–66 行）：不含字体字号定义，无半像素冲突，保持现状即可。
- **改进建议**：在严格遵守三档 Liquid Glass 零布局偏移及阅读正文纯净铁律的前提下，于令牌层与设计规范同步补齐 9 级整数像素字号与配对行高阶梯（仅供后续迁移替换，本步不改动容器盒模型几何）：
1. 在 `prototype/src/styles/tokens.css` 的 `:root` 内（紧随第 19 行 `--fw-bold: 700;` 之后）新增标准整数像素字号与配对行高令牌：
   ```css
   /* Integer Pixel Font-Size & Paired Line-Height Ladder (CJK pixel-crisp alignment) */
   --fs-2xs: 10px;     --lh-2xs: 14px;
   --fs-xs: 11px;      --lh-xs: 15px;
   --fs-sm: 12px;      --lh-sm: 16px;
   --fs-base: 13px;    --lh-base: 18px;
   --fs-md: 14px;      --lh-md: 20px;
   --fs-lg: 15px;      --lh-lg: 21px;
   --fs-xl: 17px;      --lh-xl: 23px;
   --fs-2xl: 20px;     --lh-2xl: 26px;
   --fs-display: 26px; --lh-display: 32px;
   ```
   注：`10/11/12/13/14/15/17/20/26px` 覆盖全站微标/胶囊（10–11px）、次级元信息（12px）、紧凑正文/底栏（13px）、标准操作与正文（14–15px）、板块与抽屉标题（17px）、播放器书名（20px）及页面主标题（26px/32px，精准承接 `.bookshelf-title`），为下游消除 `9.5/10.5/11.5/12.5/13.5/14.5/15.5px` 提供一对一整数锚点；`.seek15-glyph__num` 的 `8px/9px` 作为图标字模特例保留。
2. 在 `design/design-tokens.json` 的 `"typography"` 对象内（第 264 行 `"fontFamily"` 之后）同步新增 `"fontSize"` 与 `"lineHeight"` 节点，键值与 `tokens.css` 100% 对应（`"2xs"` 至 `"display"`）。
3. 在 `design/design-system.md` 第 3 节第 4 条（第 95 行之后）补充「整数像素字号与配对行高阶梯」对照表及替换约束：明确禁止普通 UI 文本使用 `.5px` 半像素字号，统一引用 `--fs-*` / `--lh-*` 令牌。
4. `LiquidGlassDefs.tsx`、`navigation-comparison.md`、`information-architecture.md` 保持现状无需修改。
- **设计师评估（采纳并落地）**：独立核查确认：原系统在 tokens.css 与 design-tokens.json 中仅定义了字族、整百字重（--fw-regular 至 --fw-bold）与字距，缺少标准字号与配对行高令牌，导致下游样式（如 bookshelf.css 中出现的 11.5px、12.5px、14.5px）被迫硬编码半像素字号与离散行高。在 tokens.css、design-tokens.json 与 design-system.md 同步建立 9 级整数像素字号与配对行高阶梯（--fs-2xs: 10px/14px 至 --fs-display: 26px/32px），并明确普通 UI 文本禁用 .5px、保留 .seek15-glyph__num 图标内嵌字模特例，可为后续统一下游排版奠定像素对齐基础，且严格满足三档 0px 布局恒定、纯晶功能球、三级同心光学、正文纯净及允许文件边界约束。LiquidGlassDefs.tsx、navigation-comparison.md、information-architecture.md 无需改动。
- **落地结果**：prototype/src/styles/tokens.css (:root L21-30 新增 --fs-2xs 至 --fs-display 与 --lh-2xs 至 --lh-display); design/design-tokens.json (typography.fontSize 与 typography.lineHeight L265-286); design/design-system.md (第3节第4条 L93-110 补充整数像素字号与配对行高阶梯规范表及 .5px 禁令)

## 第 002 轮 · [字号与字重] 底部导航、迷你播放条与快捷菜单字号及字重标准化
- **审查文件**：`prototype/src/components/Icons.tsx`, `prototype/src/components/BottomNavigation.tsx`, `prototype/src/styles/navigation.css`
- **独立审查发现（medium）**：在 `prototype/src/styles/navigation.css` 中发现多处违背 `tokens.css`（L15-19 `--fw-regular: 400 / --fw-medium: 500 / --fw-semibold: 600 / --fw-bold: 700`）标准字重阶梯与整像素字号/行高规范的微瑕疵，且导致方案 A 与方案 B 底部标签度量不统一：
1. **非标准中间字重（触发中文字体静态字重回退抖动）**：
   - `.mini-player__title`（L95）：`font-weight: 650`
   - `.orb-menu__title`（L393）：`font-weight: 650`
   - `.orb-audio-well__book`（L434）：`font-weight: 650`
   - `.orb-menu__item`（L498）：`font-weight: 550`
2. **零散半像素字号**：
   - `.mini-player__title`（L94）：`font-size: 13.5px`
   - `.dual-dock__label`（L257）：`font-size: 10.5px`（且与方案 B `.bar-nav-b__label` L565 的 `11px` 不一致）
   - `.orb-menu__title`（L392）：`font-size: 11.5px`
   - `.orb-audio-well__status-pill`（L415）：`font-size: 10.5px`
   - `.orb-audio-well__book`（L433）：`font-size: 12.5px`
   - `.orb-menu__item`（L497）：`font-size: 12.5px`
3. **缺失显式整数 `line-height`**：
   - `.orb-menu__title`（L391-395）、`.orb-audio-well__status-pill`（L410-419）、`.orb-audio-well__book`（L432-438）、`.orb-audio-well__speaker`（L440-447）、`.orb-well-action`（L455-468）、`.orb-menu__item`（L490-501）、`.orb-menu__tier-label`（L517-522）、`.bar-nav-b__label`（L564-567）均未显式声明整数像素 `line-height`，依赖浏览器默认约 `1.2~1.35` 浮点行高。
4. **跨文件协同检查**：
   - `prototype/src/components/Icons.tsx`（L43-47 `snap`/`opticalStroke`、L172-190 `fontSize: 9`）与 `prototype/src/components/BottomNavigation.tsx`（全整数图标尺寸 `14`/`16`/`20`、纯净无内球灵动球、长按菜单原位恢复逻辑）均已达标，无需改动。
- **改进建议**：仅调整 `prototype/src/styles/navigation.css` 的字号、字重与行高声明（零容器宽高与边距改动，100% 保持三档 Liquid Glass 0px 布局偏移）：
1. `.mini-player__title`（L94-96）：改为 `font-size: 14px; font-weight: var(--fw-semibold); line-height: 18px;`（与 `.mini-player__chap` L124-125 的 `font-size: 11px; font-weight: var(--fw-regular); line-height: 15px;` 构成清晰 14/11 阶梯，总高 `18+2+15=35px` 稳居 `58px` 浮条内）。
2. 统一方案 A/B 导航标签：`.dual-dock__label`（L257-259）改为 `font-size: 11px; font-weight: var(--fw-semibold); line-height: 14px;`，同时为 `.bar-nav-b__label`（L564-567）补齐 `line-height: 14px;`。
3. `.orb-menu__title`（L392-393）：改为 `font-size: 12px; font-weight: var(--fw-semibold); line-height: 16px;`。
4. `.orb-audio-well__status-pill`（L415-416）：改为 `font-size: 11px; font-weight: var(--fw-semibold); line-height: 14px;`。
5. `.orb-audio-well__book`（L433-434）：改为 `font-size: 13px; font-weight: var(--fw-semibold); line-height: 18px;`。
6. `.orb-audio-well__speaker`（L444-446）：补充 `line-height: 15px;`，与 `.mini-player__speaker`（L111）完全一致。
7. `.orb-well-action`（L459-460）：补充 `line-height: 14px;`。
8. `.orb-menu__item`（L497-498）：改为 `font-size: 13px; font-weight: var(--fw-medium); line-height: 18px;`（以 `500` 中等字重区分操作项与 `600` 标题/胶囊）。
9. `.orb-menu__tier-label`（L519-520）：补充 `line-height: 15px;`。
10. `Icons.tsx` 与 `BottomNavigation.tsx` 保持现状不变。
- **设计师评估（采纳并落地）**：经核对 tokens.css（--fw-regular: 400 / --fw-medium: 500 / --fw-semibold: 600 / --fw-bold: 700）与 navigation.css 实装代码，审查指出的非标准中间字重（650/550）、半像素字号（13.5px/10.5px/11.5px/12.5px）、方案 A/B 导航标签度量不统一及多处缺失显式整数 line-height 的问题属实。所有调整仅作用于字号、字重与行高，容器宽高、外边距与内边距完全不变，三档 Liquid Glass 布局保持 0px 偏移，且已确认 Icons.tsx 与 BottomNavigation.tsx 无需改动。
- **落地结果**：prototype/src/styles/navigation.css: .mini-player__title (L91-100), .dual-dock__label (L256-260), .orb-menu__title (L391-396), .orb-audio-well__status-pill (L411-421), .orb-audio-well__book (L434-441), .orb-audio-well__speaker (L443-451), .orb-well-action (L459-473), .orb-menu__item (L495-507), .orb-menu__tier-label (L523-529), .bar-nav-b__label (L571-575)

## 第 003 轮 · [字号与字重] 书架首页、Hero 卡与三列书架字号阶梯与行高规整
- **审查文件**：`prototype/src/components/BookshelfScreen.tsx`, `prototype/src/styles/bookshelf.css`, `prototype/src/data/mockData.ts`
- **独立审查发现（medium）**：在负责文件范围内逐行核查 `prototype/src/styles/bookshelf.css`、`prototype/src/components/BookshelfScreen.tsx` 与 `prototype/src/data/mockData.ts`，结合 `tokens.css`（第 15–19 行明确约定字重必须为整百数 `400/500/600/700` 以防 CJK 静态字重跳档），发现以下真实字号阶梯、行高与字重瑕疵：

1. **存在非标 `font-weight: 650`，在 Android/Linux CJK 静态字体下存在跳档风险**：
   - `bookshelf.css:86-89`：`.card-sec-title { font-size: 14.5px; font-weight: 650; }`（同时该选择器在全站 TSX 中未被引用，属孤立死样式，且缺 `line-height`）。
   - `bookshelf.css:230-238`：`.hero-recovery-well__cta { ... font-size: 11.5px; font-weight: 650; ... }`。在 Linux/Android 的 Noto Sans SC / HarmonyOS Sans SC 静态字重下，`650` 会被字体匹配算法折算到 `700`（Bold）或 `600`，导致中文与数字/西文或相邻 `400` 正文（`.hero-recovery-well__text`）产生明显字重跳档；且该元素缺少 `line-height: 16px` 与左侧文案对齐。

2. **字号阶梯出现多处 `.5px` 非整数碎步，且紧凑小屏下元数据跌破 11px**：
   - `bookshelf.css` 内存在 `26px -> 18px -> 17px -> 15.5px (.section-heading) -> 14.5px (.card-sec-title) -> 13px -> 12.5px (.hero-subtitle / .inline-link / .rack-item__title) -> 12px -> 11.5px (.hero-kicker / .hero-progress-pct / .hero-recovery-well__text / .hero-recovery-well__cta) -> 11px -> 10.5px` 多达 11 档且含 5 个 `.5px` 半像素字号，在非整数 DPR（如 Android 2.75x）或 FreeType 网格微调下易产生基线/字高抖动。
   - `bookshelf.css:455-457`：`[data-viewport='360x800'] .rack-item__meta { font-size: 10.5px; }` 跌破移动端 11px 可读底线；其根因在于 `BookshelfScreen.tsx:317` 的 `'同人 IP · 14章有声'` 在 360px 三列（单列宽约 `101.3px`）下略宽，而 `mockData.ts:201` 八字书名 `'提瓦特的黄昏手记'` 在 `12.5px`（`.rack-item__title`）下已逼近 `98.5px` 列宽上限。

3. **多处文本类缺少显式 `line-height` 或存在奇数/小数行高**：
   - 缺少显式 `line-height`：`.editorial-kicker`（`bookshelf.css:66-71`，`11px`）、`.editorial-card__title`（`73-77`，`17px`）、`.subtle-tag`（`91-96`，`12px`）、`.inline-link`（`182-189`，`12.5px`）、`.hero-recovery-well__cta`（`230-238`）、`.section-heading`（`266-271`，`15.5px`）、`.section-count`（`273-278`，`12px`）、`.discover-search-pill`（`436-448`，`13px`）。依赖 `line-height: normal` 会因 Android/Linux 与 macOS 的 CJK 字体默认行框高度差异（约 1.25–1.45）导致跨平台高度微漂移。
   - 小数/奇数行高：`.editorial-card__desc`（`79-84`）为 `13px / 1.55`（计算值 `20.15px`）；`.hero-title`（`130-139`）`line-height: 23px`、`.hero-subtitle`（`141-150`）`17px`、`.rack-item__title`（`386-395`）`17px`。

4. **铁律红线核查结果**：三档 Liquid Glass（`real`/`natural`/`soft`）均未修改布局盒模型，三级同心光学容器与阅读正文规则完好。
- **改进建议**：在严守三档玻璃 0px 布局偏移与三级同心容器的前提下，对 `bookshelf.css` 与 `BookshelfScreen.tsx` 做如下最小外科级规整：

1. **消除全部 `650` 非标字重（`bookshelf.css`）**：
   - 删除未使用的 `.card-sec-title`（`bookshelf.css:86-89`）。
   - 将 `.hero-recovery-well__cta`（`bookshelf.css:230-238`）改为：
     ```css
     font-size: 11px;
     line-height: 16px;
     font-weight: var(--fw-semibold); /* 600 */
     ```

2. **规整字号阶梯为清晰整像素体系（`26 / 18 / 16 / 13 / 12 / 11`）并补齐显式整数 `line-height`（`bookshelf.css`）**：
   - `.editorial-kicker`（`:66-71`）：补充 `line-height: 16px;`（或统一与 `.hero-kicker` 对齐为 `font-size: 12px; line-height: 16px;`）。
   - `.editorial-card__title`（`:73-77`）：`font-size: 17px; line-height: 22px; letter-spacing: var(--ls-title);`（或收拢至 `16px / 22px`）。
   - `.editorial-card__desc`（`:79-84`）：将 `line-height: 1.55;` 改为 `line-height: 20px;`（消除 `20.15px` 小数行高）。
   - `.subtle-tag`（`:91-96`）与 `.section-count`（`:273-278`）：补充 `line-height: 16px;`。
   - `.hero-kicker`（`:118-128`）：`font-size: 12px; line-height: 16px;`（在 360x800 约 185px 可用宽度下 `多角色有声 · 已就绪 30 章` 约 136px，不折行不截断）。
   - `.hero-title`（`:130-139`）：`font-size: 18px; line-height: 24px;`。
   - `.hero-subtitle`（`:141-150`）：`font-size: 13px; line-height: 18px; font-weight: var(--fw-regular);`（与卡片正文 `13px` 统一，取代 `12.5px / 17px`）。
   - `.hero-progress-pct`（`:164-174`）与 `.hero-recovery-well__text`（`:218-228`）：收拢至 `font-size: 11px; line-height: 16px;`（保障 360x800 紧凑视口下长提示文案不触发多余截断，同时避免 `11.5px` 半像素）。
   - `.inline-link`（`:182-189`）：`font-size: 13px; line-height: 18px;`（与 `.btn-ink` 同为 `13px`）。
   - `.section-heading`（`:266-271`）：`font-size: 16px; line-height: 22px; font-weight: var(--fw-bold);`（取代 `15.5px`）。
   - `.discover-search-pill`（`:436-448`）：补充 `line-height: 18px;`。

3. **规整三列书架书名与元数据字号，移除 `10.5px` 缩字（`bookshelf.css` + `BookshelfScreen.tsx`）**：
   - `.rack-item__title`（`bookshelf.css:386-395`）：改为 `font-size: 12px; line-height: 16px; font-weight: var(--fw-semibold);`（在 `360x800` 单列 `101.3px` 宽度下，`mockData.ts:201` 八字书名 `提瓦特的黄昏手记` 由 ~98.5px 降至 ~94.5px，更稳妥防止末尾截断）。
   - `.rack-item__meta`（`bookshelf.css:397-407`）：显式补充 `font-weight: var(--fw-regular);` 与 `line-height: 16px;`（配合 `11px`），并删除 `bookshelf.css:455-457` 的 `[data-viewport='360x800'] .rack-item__meta { font-size: 10.5px; }`。
   - 同步微调 `BookshelfScreen.tsx:317`：`book.ipBadge` 短标签由 `'同人 IP · 14章有声'` 精炼为 `'同人 · 14章有声'`（与 `235` 行同为清晰短标签），确保 360px 三列在 `11px` 下也不发生省略号截断。
- **设计师评估（采纳并落地）**：经逐行核查，审查意见准确命中字重跳档风险、半像素字号碎步、缺失/小数行高以及 360x800 下元数据跌破 11px 的实际问题：1) 删除未被引用的孤立死样式 .card-sec-title，并将 .hero-recovery-well__cta 的 650 非标字重收拢为 var(--fw-semibold) (600)，消除 Android/Linux CJK 静态字重跳档；2) 将 bookshelf.css 字号统一规整为 26 / 18 / 16 / 13 / 12 / 11 整像素阶梯，为各文本类补齐显式整数行高（32 / 24 / 22 / 20 / 18 / 16px），消除 1.55（20.15px）与奇数行高导致的跨平台基线漂移；3) 将三列书架 .rack-item__title 规整为 12px / 16px（600）、.rack-item__meta 固定为 11px / 16px（400）并移除 360x800 下的 10.5px 缩字，同时将 BookshelfScreen.tsx:317 的同人短标签精炼为 '同人 · 14章有声'，守住 11px 可读底线并防止 360px 三列换行/截断。全程未改动三档液态玻璃几何与三级同心光学容器，0px 布局红线完整保持。
- **落地结果**：prototype/src/styles/bookshelf.css（移除 .card-sec-title 与 [data-viewport='360x800'] .rack-item__meta；规整 .editorial-kicker/.editorial-card__title/.editorial-card__desc/.subtle-tag/.hero-kicker/.hero-title/.hero-subtitle/.hero-progress-pct/.inline-link/.hero-recovery-well__text/.hero-recovery-well__cta/.section-heading/.section-count/.rack-item__title/.rack-item__meta/.discover-search-pill 的字号阶梯、整数行高与整百字重）与 prototype/src/components/BookshelfScreen.tsx:317（将 book.ipBadge 短标签收拢为 '同人 · 14章有声'）

## 第 004 轮 · [字号与字重] Agent 面板标题、结论语、焦点牌匾与输入栏字号字重统一
- **审查文件**：`prototype/src/components/AgentSheet.tsx`, `prototype/src/styles/agent.css`
- **独立审查发现（medium）**：对 `prototype/src/styles/agent.css` 与 `prototype/src/components/AgentSheet.tsx` 按【字号与字重】维度逐行审查，发现存在非整百字重、半像素碎尺码及缺失行高/字重声明导致的跨平台字体渲染漂移，与 `tokens.css` (L15-19) 约定的整百字重阶梯（400/500/600/700）及目标三级排版秩序（主标题 15px/600 -> 正文 13px/500 -> 辅助 11-12px/500）存在偏差：

1. **非整百字重违背整百铁律（CJK 静态字重回弹漂移）**：
   - `agent.css:344-353` `.hairline-row__title strong, .hairline-row__main > strong` 使用 `font-size: 14px; line-height: 1.3; font-weight: 650;`，650 在主流中文字体中会在 600 与 700 间不确定吸附，且 14px 在 15px 与 13px 间额外插层。
   - `agent.css:355-366` `.inline-role-tag` 使用 `font-size: 10.5px; font-weight: 550; line-height: 1;`，同时存在 550 非整百字重与低于 11px 的半像素字号。

2. **主标题与正文层级未统一到 15px/600 -> 13px/500**：
   - `agent.css:210-214` `.focal-card__title` 为 `font-size: 15px; font-weight: 700;`，偏重为 700 且缺少 `line-height` 与显式 `color: var(--text-primary)`。
   - `agent.css:186-192` `.agent-lead`（结论语）及 `agent.css:586-588` 360x800 覆盖规则使用 `font-size: 13.5px; line-height: 1.5; font-weight: 500;`，13.5px 半像素脱离 13px 正文基准。
   - `agent.css:176-184` `.user-query-pill` 为 `font-size: 12.5px; font-weight: 500;`，缺失 `line-height`，多行折行时依赖字体默认 `normal` 行高。
   - `agent.css:281-290` `.mix-preview-pill__label` 为 `font-size: 12.5px; font-weight: 600;`，缺失 `line-height`。
   - `agent.css:550-557` `.unified-input-pill__field` 仅声明 `font-size: 13px;`，未声明 `font-weight`、`line-height`、`color` 与 `::placeholder` 样式，导致输入框内文字落回浏览器默认 400 字重，比上方 500 字重的 `.agent-lead` 偏细。

3. **辅助信息层（11-12px/500）字号碎片化且多处遗漏 500 字重与行高**：
   - `agent.css:62-75` `.agent-ctx-capsule` 为 `font-size: 11.5px; font-weight: 600;`（文本 `.agent-ctx-text` `line-height: 1.25`）。
   - `agent.css:216-220` `.focal-card__sub` 为 `font-size: 11.5px;`，缺失 `font-weight`（落回 400，在半透毛玻璃牌匾上偏虚）与 `line-height`。
   - `agent.css:292-300` `.mix-preview-pill__time` 为 `font-size: 11.5px; font-weight: 600;`，缺失 `line-height`。
   - `agent.css:368-375` `.hairline-row__desc` 为 `font-size: 11.5px; line-height: 1.35;`，缺失 `font-weight`（落回 400）。
   - `agent.css:423-430` `.pill-select-btn` 与 `agent.css:454-461` `.seg-capsule__btn` 为 `font-size: 11.5px; font-weight: 600;`（分段胶囊未选中项也用 600，与 `.is-selected` 仅靠颜色区分）。
   - `agent.css:467-479` `.cost-inline-line` 为 `font-size: 11.5px;`（隐式 400、无行高），`.cost-inline-line strong` 为 `font-size: 12.5px;`（隐式 700），且 `AgentSheet.tsx:457` 中 `<del>` 使用了内联 `style={{ fontSize: '11px', color: 'var(--text-tertiary)' }}`。
   - `agent.css:481-489` `.ready-confirm-row`（`12px/600`）缺失 `line-height`；`agent.css:512-522` `.suggestion-pill` 为 `11.5px/500`、缺失 `line-height`。
- **改进建议**：在严格保持三档 Liquid Glass 零位移（所有容器高度、内边距、圆角与三级光学结构不变）的前提下，将 `agent.css` 与 `AgentSheet.tsx` 的字号字重收口为清晰的三级整百秩序（`15px/600` 主标题 -> `13px/500` 正文 -> `11-12px/500` 辅助，重点强调项至多使用 `var(--fw-semibold)` 600）：

1. **消除非整百字重与 10.5px/14px 碎档（`agent.css`）**：
   - `.hairline-row__title strong, .hairline-row__main > strong`（L344-353）：改为 `font-size: 13px; line-height: 1.4; font-weight: var(--fw-semibold);`。
   - `.inline-role-tag`（L355-366）：改为 `font-size: 11px; font-weight: var(--fw-medium); line-height: 1;`。

2. **统一主标题（15px/600）与正文/输入栏（13px/500）**：
   - `.focal-card__title`（L210-214）：改为 `margin: 0; font-size: 15px; line-height: 1.35; font-weight: var(--fw-semibold); letter-spacing: var(--ls-title); color: var(--text-primary);`。
   - `.agent-lead`（L186-192）：改为 `font-size: 13px; line-height: 1.5; font-weight: var(--fw-medium);`（L587 `[data-viewport='360x800'] .agent-lead` 保持 `line-height: 1.44;`）。
   - `.user-query-pill`（L176-184）：改为 `font-size: 13px; line-height: 1.45; font-weight: var(--fw-medium);`。
   - `.mix-preview-pill__label`（L281-290）：改为 `font-size: 13px; line-height: 1.35; font-weight: var(--fw-medium);`。
   - `.unified-input-pill__field`（L550-557）：补充 `line-height: 1.4; font-weight: var(--fw-medium); color: var(--text-primary);`，并新增 `.unified-input-pill__field::placeholder { color: var(--text-tertiary); font-weight: var(--fw-regular); }`。

3. **统一辅助信息与小组件（11-12px/500 + 显式行高）**：
   - `.agent-ctx-capsule`（L71-72）：改为 `font-size: 12px; font-weight: var(--fw-medium);`（`.agent-ctx-text` `line-height: 1.3;`）。
   - `.focal-card__sub`（L216-220）：改为 `margin: 3px 0 0; font-size: 12px; line-height: 1.4; font-weight: var(--fw-medium); color: var(--text-secondary);`。
   - `.mix-preview-pill__time`（L292-300）：改为 `font-size: 12px; line-height: 1; font-weight: var(--fw-medium); letter-spacing: var(--ls-numeric);`。
   - `.hairline-row__desc`（L368-375）：改为 `font-size: 12px; line-height: 1.4; font-weight: var(--fw-medium);`。
   - `.pill-select-btn`（L423-430）与 `.seg-capsule__btn`（L454-461）：改为 `font-size: 12px; line-height: 1; font-weight: var(--fw-medium);`，并在 `.pill-select-btn.is-selected` / `.seg-capsule__btn.is-selected` 中加回 `font-weight: var(--fw-semibold);`。
   - `.cost-inline-line`（L467-479）：改为 `font-size: 12px; line-height: 1.4; font-weight: var(--fw-medium);`，`.cost-inline-line strong` 改为 `font-size: 13px; font-weight: var(--fw-semibold); color: var(--text-primary);`；将 `AgentSheet.tsx:457` `<del>` 内联字号抽离为 `.cost-inline-line__del { font-size: 11px; font-weight: var(--fw-medium); color: var(--text-tertiary); }`。
   - `.ready-confirm-row`（L481-489）：补充 `line-height: 1.4;` 并将 `font-weight` 统一为 `var(--fw-semibold)`；`.suggestion-pill`（L512-522）改为 `font-size: 12px; line-height: 1; font-weight: var(--fw-medium);`。
- **设计师评估（采纳并落地）**：审查建议准确命中非整百字重（650/550 导致的 CJK 静态字重回弹漂移）、半像素碎尺码（10.5/11.5/12.5/13.5px）及缺失行高/字重声明问题。已在严格保持三档 Liquid Glass 零位移（所有容器高度、内边距、圆角与三级光学结构不变）前提下，仅在允许文件 agent.css 与 AgentSheet.tsx 内收口为「主标题 15px/600 -> 正文与输入栏 13px/500 -> 辅助信息与胶囊 11-12px/500」三级整百字重阶梯并抽离内联删除线样式。
- **落地结果**：prototype/src/styles/agent.css (.agent-ctx-capsule, .agent-ctx-text, .user-query-pill, .agent-lead, .focal-card__title, .focal-card__sub, .mix-preview-pill__label, .mix-preview-pill__time, .hairline-row__title strong, .hairline-row__main > strong, .inline-role-tag, .hairline-row__desc, .pill-select-btn, .seg-capsule__btn, .cost-inline-line, .cost-inline-line__del, .ready-confirm-row, .suggestion-pill, .unified-input-pill__field) & prototype/src/components/AgentSheet.tsx (L457 <del className="cost-inline-line__del">)

## 第 005 轮 · [字号与字重] 全屏播放器、评审台与基础按钮字号及整百字重收敛
- **审查文件**：`prototype/src/components/PlayerScreen.tsx`, `prototype/src/styles/player.css`, `prototype/src/App.tsx`, `prototype/src/styles/base.css`
- **独立审查发现（medium）**：对照 tokens.css 中定义的整百字重阶梯（--fw-regular: 400 / --fw-medium: 500 / --fw-semibold: 600 / --fw-bold: 700，用于防止 CJK 静态字体权重舍入漂移）检查 player.css、base.css、PlayerScreen.tsx 与 App.tsx，存在以下字重与字号细节瑕疵：
1. 【非整百字重】prototype/src/styles/player.css:147 `.speaker-capsule__name` 使用了 `font-weight: 650;`，属于非整百字重（其余如 `.player-topbar__kicker` L56、`.console-action-pill` L375、`.choice-pill` L459、`.cast-tab-pill` L485、`.lock-toggle-pill` L504 均为 600；`.player-title` L113、`.subsheet-title` L440 为 700；`.optical-scrubber__status` L310 为 500）。此外 `PlayerScreen.tsx` L552/L634 复用的 `.hairline-row__title strong` 虽定义在外部 `agent.css`，当前 `player.css` 内部本身也有 `650` 需要清零。
2. 【零散半像素字号（player.css）】同时存在 `11px`、`11.5px`、`12px`、`12.5px`、`13.5px` 仅差 0.5px 的零散字号，削弱视觉阶梯区分度并增加低/中分屏 CJK 亚像素渲染抖动：
   - L123 `.player-chap-name`: `font-size: 12.5px`（仅比 L54 `.player-topbar__kicker` 与 L139 `.speaker-capsule` 的 `12px` 大 0.5px，且未显式声明字重）；
   - L191 `.player-dialogue-quote`: `font-size: 13.5px`（固定 `line-height: 22px; height: 44px`）；
   - L374 `.console-action-pill`: `font-size: 11.5px`，而 L649 `[data-viewport='360x800'] .console-action-pill` 又覆写为 `11px`（注意：4 列网格在 393px 宽度下单格约 77.75px，若盲目升至 12px 会使“播完本章”总宽约 79px 发生挤压截断，而统一为 `11px` 既消除了 11.5px 又兼顾 360/393/412 三视口不截断）；
   - L445 `.subsheet-hint`: `font-size: 11.5px`；
   - L458 `.choice-pill`: `font-size: 13.5px`；
   - L503 `.lock-toggle-pill`: `font-size: 11.5px`（与同面板 L536 `.retry-action-pill` 的 `11px` 及 L484 `.cast-tab-pill` 的 `12px` 仅差 0.5px）；
   - L587 `.reader-preview-bar__title`: `font-size: 13.5px`（已用 `var(--fw-semibold)`）；
   - L621 `.reader-pure-canvas h2`: 仅设 `font-size: 20px`，未显式声明 `font-weight: var(--fw-bold)` 与 `line-height`。
3. 【零散半像素字号（base.css）】评审台与对照页/封面组件存在 `9.5px`、`10.5px`、`11.5px` 零散字号：
   - L140 `.wb-label`: `11.5px`（weight 600）；
   - L161 `.wb-seg-btn`、L192 `.wb-specimen-toggle`、L262 `.wb-chip`: 均为 `11.5px`（weight 500，激活态 600），与 L112 `.wb-brand__badge`（`11px`）、L293 `.wb-note`（`11px`）仅差 0.5px；
   - L248 `.wb-quick-sublabel`: `10.5px`（weight 500）；
   - L562 `.specimen-sub`: `11.5px`（紧邻 L646 `.specimen-card__info p` 的 `12px`）；
   - L781 `.book-cover__author`: `9.5px`（与 L789 `.book-cover--lg .book-cover__author` 的 `11px` 处于同一层级链）。
4. 【基础按钮对比】`base.css` L830-864 `.btn-ink` / `.btn-well`（`13px` / `600`）与 `.btn-ink--sm`（`12px` / `600`）、`.subtle-pill`（`11px` / `600`）已严格遵循整数 px 与整百字重，结构清晰。
- **改进建议**：在不改变任何布局尺寸与三档玻璃盒模型的前提下，将 player.css 与 base.css 收敛到标准整百字重阶梯（var(--fw-regular) 400 / var(--fw-medium) 500 / var(--fw-semibold) 600 / var(--fw-bold) 700）与整数 px 字号阶梯（10 / 11 / 12 / 13 / 14 / 16 / 18 / 20 / 21）：

1. prototype/src/styles/player.css：
   - `.speaker-capsule__name` (L147): `font-weight: 650;` -> `font-weight: var(--fw-semibold);` (600)，与同胶囊内的 `.speaker-capsule__voice` (400) 保持清晰主次。
   - `.player-chap-name` (L123): `font-size: 12.5px;` -> `font-size: 13px; font-weight: var(--fw-regular);`，与上方 21px/700 书名及下方 12px 角色胶囊拉出 1px 整像素阶梯。
   - `.player-dialogue-quote` (L191): `font-size: 13.5px;` -> `font-size: 14px;`（保持 `line-height: 22px; height: 44px` 不变，360px 视口仍可完整容纳两行 44 字内台词，0px 高度漂移）。
   - `.console-action-pill` (L374): `font-size: 11.5px; font-weight: 600;` -> `font-size: 11px; font-weight: var(--fw-semibold);`（与 L649 `[data-viewport='360x800']` 及 L303 `.optical-scrubber__times` 统一为 `11px`，确保“播完本章”在 393px/360px 四列网格内均不溢出截断，L649 可移除冗余 `font-size: 11px`）。
   - `.subsheet-hint` (L445): `font-size: 11.5px;` -> `font-size: 12px; line-height: 16px;`
   - `.choice-pill` (L458): `font-size: 13.5px; font-weight: 600;` -> `font-size: 14px; font-weight: var(--fw-semibold);`
   - `.lock-toggle-pill` (L503): `font-size: 11.5px; font-weight: 600;` -> `font-size: 12px; font-weight: var(--fw-semibold);`（与 28px 高度按钮 `.btn-ink--sm` / `.cast-tab-pill` 对齐）。
   - `.reader-preview-bar__title` (L587): `font-size: 13.5px;` -> `font-size: 14px; line-height: 20px;`
   - `.reader-pure-canvas h2` (L621-624): 补充 `font-weight: var(--fw-bold); line-height: 1.35;`；其余显式字重同步映射到 `var(--fw-medium)` / `var(--fw-semibold)` / `var(--fw-bold)`。

2. prototype/src/styles/base.css：
   - `.wb-label` (L140): `font-size: 11.5px; font-weight: 600;` -> `font-size: 12px; font-weight: var(--fw-semibold);`
   - `.wb-seg-btn` (L161)、`.wb-specimen-toggle` (L192)、`.wb-chip` (L262): `font-size: 11.5px;` -> `font-size: 11px;`（与 `284px` 左侧评审栏内“自然 Natural”三等分槽宽 65.3px 保持安全余量不折行，且与 `.wb-label` 的 `12px / 600` 形成清晰主次；字重分别显式使用 `var(--fw-medium)` 与激活态 `var(--fw-semibold)`）。
   - `.wb-quick-sublabel` (L248): `font-size: 10.5px; font-weight: 500;` -> `font-size: 11px; font-weight: var(--fw-medium);`
   - `.specimen-sub` (L562): `font-size: 11.5px;` -> `font-size: 12px; line-height: 17px;`
   - `.book-cover__author` (L781): `font-size: 9.5px;` -> `font-size: 10px;`（保留与 `--lg` 封面 `11px` 作者名的级差，消除半像素）。
- **设计师评估（采纳并落地）**：独立审查指出的非整百字重（650）与零散半像素字号（9.5px/10.5px/11.5px/12.5px/13.5px）均真实存在且影响 CJK 渲染稳定性与排版阶梯区分度。按建议将 player.css 与 base.css 收敛至 tokens.css 定义的整百字重阶梯（var(--fw-regular) 400 / var(--fw-medium) 500 / var(--fw-semibold) 600 / var(--fw-bold) 700）与整数 px 字号阶梯（10/11/12/13/14/16/18/20/21），同时保持三档液态玻璃几何恒定、固定高度台词区 0px 高度漂移，以及 360/393/412 视口四列控制条与 284px 评审栏无折行/截断溢出。
- **落地结果**：prototype/src/styles/player.css (.player-topbar__kicker L56, .player-title L113, .player-chap-name L123-125, .speaker-capsule__name L148, .player-dialogue-quote L192, .optical-scrubber__status L311, .console-action-pill L375-376, .subsheet-title L441, .subsheet-hint L446-447, .choice-pill L460-461, .cast-tab-pill L487, .lock-toggle-pill L505-506, .retry-action-pill L539, .reader-preview-bar__title L589-590, .reader-pure-canvas h2 L627-628, and removed redundant font-size in [data-viewport='360x800'] .console-action-pill L650) and prototype/src/styles/base.css (.wb-label L140-141, .wb-seg-btn L161-162 & .is-active L179, .wb-specimen-toggle L192-193 & .is-active L223, .wb-quick-sublabel L248-249, .wb-chip L262-263 & .is-active L283, .specimen-sub L562-563, .book-cover__author L782).

## 第 006 轮 · [字体与中西混排] CJK 与拉丁数字混排字体特性及数字等宽令牌优化
- **审查文件**：`prototype/src/styles/tokens.css`, `prototype/src/components/LiquidGlassDefs.tsx`, `design/design-tokens.json`, `design/design-system.md`, `design/navigation-comparison.md`, `design/information-architecture.md`
- **独立审查发现（medium）**：在【字体与中西混排】维度下逐行核查 `prototype/src/styles/tokens.css`、`prototype/src/components/LiquidGlassDefs.tsx`、`design/design-tokens.json`、`design/design-system.md`、`design/navigation-comparison.md` 与 `design/information-architecture.md`（并交叉验证下游样式引用），发现 4 处真实微瑕疵（`LiquidGlassDefs.tsx`、`navigation-comparison.md`、`information-architecture.md` 在字体混排维度无缺陷）：

1. **`--font-ui` 与 `--font-serif` 字体栈顺序未针对 OriginOS 7 与中西混排优化**（`tokens.css` L10–11、`design-tokens.json` L261–262）：
   - `--font-ui` 当前为 `'HarmonyOS Sans SC', 'PingFang SC', 'Noto Sans SC', 'MiSans', system-ui, -apple-system, BlinkMacSystemFont, sans-serif`。缺少 OriginOS 原生 `'vivo Sans'`；且 `'Noto Sans SC'` 排在 `'MiSans'` 之前，会屏蔽小米设备字体的更优标点/字偶距；同时 `'PingFang SC'` 排在 `-apple-system, BlinkMacSystemFont` 之前，导致在 `<html lang="zh-CN">` 下本可由系统自动“拉丁/数字走 SF Pro、中文与中文全角引号走 PingFang SC”的混排被截断，数字与英文（`Real / Natural / Soft`、`1.2x`、`02:14`、`68%`）被迫使用 PingFang SC 内嵌西文字形，失去 SF Pro 更锐利的等宽数字与字距表现。
   - `--font-serif`（`tokens.css` L11）中 `Georgia` 位于末尾，若触发西文兜底（或与中文混排数字），未配合 `lining-nums` 时衬线数字易出现老式数字（oldstyle figures）基线高低错落问题。

2. **缺失中西混排间距（`text-autospace`）、中文标点挤压（`chws`）与数字等宽基线对齐令牌**（`tokens.css` L15–35、`design-tokens.json` L293–299、`design-system.md` L93–96）：
   - `design-tokens.json` L298 声明了 `"numericVariant": "tabular-nums"`，但 `tokens.css` 未将其映射为任何 CSS 令牌（如 `--font-num-variant`、`--font-features-cjk`、`--font-features-num`），`design-system.md` 第 3.4 节也未定义中文标点挤压与中西混排自动留隙规范。
   - 由于缺乏统一令牌，全站对连续中文标点（如 `《诡秘之主》· 第 412 章`、`（Natural · 默认）`）未启用上下文半宽标点挤压（`font-feature-settings: 'chws' 1`）与渐进式 `text-autospace: normal`，导致全角书名号/括号与间隔号连排时视觉空隙偏散，数字与中文紧邻时缺乏稳定呼吸感。

3. **数字等宽与字距令牌在下游引用不一致**（`tokens.css` L35、`design-system.md` L95 对比实际样式）：
   - `design-system.md` L95 规定“时间码与技术数值统一使用 `tabular-nums` 与 `--ls-numeric: 0.01em`”，但 `tokens.css` 未提供通用等宽数字规则/令牌，导致实际项目中多处高频数字混排遗漏：`player.css` L457 `.choice-pill`（`0.8x / 1.0x / 1.2x / 1.5x / 1.8x`、`15 分钟 / 30 分钟`）、`navigation.css` L122 `.mini-player__chap`（`第 412 章 ...`）、`agent.css` L497 `.cost-inline-line__del` 均缺失 `tabular-nums`；`player.css` L52 `.player-topbar__kicker`（`第 412 / 1432 章`）、L300 `.optical-scrubber__times`（`02:14`）及 `agent.css` L480 `.cost-inline-line`（`¥1.86`）缺失 `letter-spacing: var(--ls-numeric)`；而 `bookshelf.css` L407 `.rack-item__meta`（`第 412 章 · 68%`）使用了 `letter-spacing: -0.005em` 反而收紧了数字间距。

4. **`--font-mono` 令牌语义注释与实际规范冲突且全站零引用**（`tokens.css` L12–13、`design-tokens.json` L263）：
   - `tokens.css` L12 注释写明 `Reserved for timecode, billing metrics, and technical monospace spans`，但实际时间码（`02:14`）与计费指标（`¥1.86`）遵循 `design-system.md` L95 使用 `--font-ui` + `tabular-nums`（与中文混排更协调），`--font-mono` 在全部 CSS 中 0 次引用，令牌语义注释与文档存在漂移。
- **改进建议**：在严格遵守零布局偏移（0px）、三级同心玻璃与阅读器纯净红线的前提下，执行以下精准令牌与文档对齐修正：

1. **优化 `prototype/src/styles/tokens.css` 字体栈与混排特性令牌（L10–36）**：
   - 调整 `--font-ui`（L10）为：
     `--font-ui: -apple-system, BlinkMacSystemFont, 'vivo Sans', 'HarmonyOS Sans SC', 'MiSans', 'PingFang SC', 'Noto Sans SC', system-ui, sans-serif;`
     （在 `<html lang="zh-CN">` 下：Apple 端由系统自动将西文/数字分发至 SF Pro、中文与中文标点保留 PingFang SC；Android/OriginOS 端优先匹配 `'vivo Sans'` / `'HarmonyOS Sans SC'` / `'MiSans'`，避免 `'Noto Sans SC'` 抢占 `'MiSans'`。）
   - 修正 `--font-mono` 注释（L12）为：`/* Reserved for code, raw logs, and diagnostic monospace spans (UI timecodes use --font-ui + tabular-nums) */`。
   - 在 `:root` 字距区（L32–36）补充中西混排与数字等宽令牌：
     ```css
     --ls-cjk: 0em;
     --font-num-variant: tabular-nums lining-nums;
     --font-features-cjk: 'chws' 1, 'kern' 1;
     --font-features-num: 'tnum' 1, 'lnum' 1;
     ```
   - 在 `tokens.css` 末尾或基础排版规则中声明统一字距/混排默认值（仅作用于字形特性，0px 盒模型改动）：
     ```css
     :root {
       font-kerning: normal;
       font-feature-settings: var(--font-features-cjk);
       text-autospace: normal;
     }
     ```
     并在 `.num-tabular`（及后续对齐 `player.css` L52/L300/L457、`navigation.css` L122、`bookshelf.css` L407、`agent.css` L480/L497）统一引用 `font-variant-numeric: var(--font-num-variant); font-feature-settings: var(--font-features-cjk), var(--font-features-num); letter-spacing: var(--ls-numeric);`（纯中文+数字混排段保持 `font-variant-numeric: var(--font-num-variant)` 并避免负字距挤压数字）。

2. **同步更新 `design/design-tokens.json`（L259–299）**：
   - 同步 `typography.fontFamily.ui` 字体栈顺序。
   - 在 `typography` 下将 `"numericVariant": "tabular-nums"` 升级为：
     `"numericVariant": "tabular-nums lining-nums"`,
     `"fontFeatures": { "cjk": "'chws' 1, 'kern' 1", "numeric": "'tnum' 1, 'lnum' 1" }`,
     `"textAutospace": "normal"`,
     并在 `"letterSpacing"` 补齐 `"cjk": "0em"`。

3. **补充 `design/design-system.md` 第 3.4 节（L93–96）**：
   - 明确“**中西混排与标点挤压准则**”：全站默认开启 `font-feature-settings: 'chws' 1, 'kern' 1`（连续中文标点如 `《》·`、`（）` 上下文半宽挤压）与渐进增强 `text-autospace: normal`；章节号、时长、百分比、倍速与价格等所有数值/混排徽章统一使用 `font-variant-numeric: var(--font-num-variant)`（`tabular-nums lining-nums`）与 `--ls-numeric: 0.01em`（禁止对含数字元信息施加负 `letter-spacing`）；明确 `--font-mono` 仅用于技术日志/代码片段，不与中文日常时间码混用。
- **设计师评估（采纳并落地）**：Accepted and applied the CJK-Latin mixed typography and tabular numeric token refinements within the allowed files: (1) Reordered --font-ui to prioritize -apple-system/BlinkMacSystemFont (enabling SF Pro Latin/digits + PingFang SC CJK on Apple under lang='zh-CN') and OriginOS 7 'vivo Sans', 'HarmonyOS Sans SC', and 'MiSans' ahead of 'Noto Sans SC'; (2) Clarified --font-mono comment to reserve it for code/raw logs/diagnostic spans rather than UI timecodes; (3) Added --ls-cjk, --font-num-variant (tabular-nums lining-nums), --font-features-cjk ('chws' 1, 'kern' 1), --font-features-num ('tnum' 1, 'lnum' 1), global :root font-kerning/font-feature-settings/text-autospace defaults, and .num-tabular utility with 0px box-model impact; (4) Synced design/design-tokens.json and design/design-system.md §3.4 accordingly. Downstream component stylesheets (player.css, navigation.css, bookshelf.css, agent.css) were intentionally not edited as they are outside this round's allowed file list.
- **落地结果**：prototype/src/styles/tokens.css (L10, L12, L32-39, L301-312); design/design-tokens.json (L261, L293-305); design/design-system.md (L93-97)

## 第 007 轮 · [Icon 光学居中] 圆形播放键内三角形 PlayIcon 视觉重心右偏补偿
- **审查文件**：`prototype/src/components/Icons.tsx`, `prototype/src/components/BottomNavigation.tsx`, `prototype/src/styles/navigation.css`
- **独立审查发现（medium）**：1. PlayIcon 圆形按钮缺少光学右偏补偿：
- 在 `prototype/src/components/Icons.tsx`（L87-97）中，`PlayIcon` 仅输出 `className={`crisp-svg ${className ?? ''}`}`，未区分自身语义类名。其底层 `lucide-react` `Play` 路径（`play.mjs` L10）在 `24×24` viewBox 中左竖边位于 `x = 5`、右尖端延伸至 `x ≈ 21`，叠加 `opticalStroke(14) = 2.1`（半描边 `1.05`）后，视觉轮廓约为 `x ∈ [3.95, 21.5]`；实心三角形约 2/3 面积偏向左侧竖边，视觉重心（质心）约在 `x ≈ 9.8`（较 viewBox 中心 `12` 偏左 `2.2` 单位），缩放到 `size={14}` 后偏左约 `1.28px`。
- 在 `prototype/src/components/BottomNavigation.tsx` 的两处圆形播放按钮（L182-190 快捷菜单 `.orb-audio-well__top` 内的 `.mini-player__play-btn` 与 L321-330 迷你播放器 `.mini-player__actions` 内的 `.mini-player__play-btn`）均渲染 `34px × 34px` 正圆按钮并传入 `<PlayIcon size={14} />`。但 `prototype/src/styles/navigation.css`（L139-151）中 `.mini-player__play-btn` 仅做了几何居中的 `inline-flex` 居中，未对其内三角形做 `+1px` 光学右移补偿（对比 `agent.css` L272-274 `.mix-preview-pill__btn > .crisp-svg` 已做 `translateX(1px)` 补偿），导致播放态三角形在圆形底板内肉眼偏左。

2. PauseIcon 暂停双竖线确认绝对居中（无需补偿）：
- `Icons.tsx`（L99-109）引用的 `lucide-react` `Pause`（`pause.mjs` L7-8）由两条完全对称的竖矩形组成：左矩形 `x="5" y="3" width="5" height="18"`、右矩形 `x="14" y="3" width="5" height="18"`，在 `opticalStroke(14) = 2.1` 对称描边下，水平外边界严格为 `[3.95, 20.05]`（左右边距同为 `3.95`，中心精确落在 `x = 12.0`），垂直外边界为 `[1.95, 22.05]`（中心精确落在 `y = 12.0`）。配合 `.mini-player__play-btn`（`34px × 34px`，无额外 padding）的 `align-items: center; justify-content: center;`，暂停双竖线已绝对居中；切忌直接对 `.mini-player__play-btn > .crisp-svg` 统一施加 `translateX(1px)`，否则会连带把 `PauseIcon` 推偏 `1px`。
- **改进建议**：建议做如下精准外科微调（仅作用于圆形播放键内的 PlayIcon，不影响 PauseIcon，也不破坏 `.btn-ink` 图文间距或与 `agent.css` 叠加偏移）：

1. 在 `prototype/src/components/Icons.tsx` 第 94 行，为 `PlayIcon` 增加独立语义类名 `icon-play`：
```tsx
export const PlayIcon: React.FC<IconProps> = ({ size = 18, className }) => {
  const s = snap(size);
  return (
    <Play
      size={s}
      strokeWidth={opticalStroke(s)}
      fill="currentColor"
      className={`crisp-svg icon-play ${className ?? ''}`}
    />
  );
};
```
`PauseIcon`（L99-109）保持不变，确保双竖线维持绝对几何与光学居中。

2. 在 `prototype/src/styles/navigation.css` 第 151 行 `.mini-player__play-btn` 规则之后新增以下补偿规则（使用 `translate3d(1px, 0, 0)` 以保留 `base.css` L46 `.crisp-svg` 的 `translateZ(0)` GPU 图层合成提示）：
```css
.mini-player__play-btn > .icon-play {
  transform: translate3d(1px, 0, 0);
}
```
说明：该规则会同时修正 `BottomNavigation.tsx` 中迷你播放器浮条（L323）及灵动球快捷菜单音频井（L184）两处 `.mini-player__play-btn` 的播放态视觉重心；`PauseIcon` 不含 `.icon-play` 类，继续保持 `0px` 绝对居中。全局布局尺寸与三档 Liquid Glass 切换均 `0px` 变化。
- **设计师评估（采纳并落地）**：经核验，BottomNavigation.tsx 中灵动球快捷菜单音频井（L182-190）与迷你播放器浮条（L321-330）两处 34px×34px 圆形 .mini-player__play-btn 均复用 PlayIcon 与 PauseIcon。PlayIcon 为右侧尖端三角形，质心偏向左侧竖边，几何居中时肉眼略偏左；而 PauseIcon 为对称双竖矩形，几何中心即光学中心。为 PlayIcon 添加独立语义类名 icon-play，并在 navigation.css 中仅对 .mini-player__play-btn > .icon-play 施加 transform: translate3d(1px, 0, 0)（保留 base.css .crisp-svg 的 GPU 合成层），既修正了两处圆形播放键的三角形光学重心，又保持 PauseIcon 0px 绝对居中，不波及 .mix-preview-pill__btn 或其他图文按钮，且对全局与三档 Liquid Glass 布局保持 0px 影响。
- **落地结果**：prototype/src/components/Icons.tsx (L94 PlayIcon 增加 icon-play 语义类名) + prototype/src/styles/navigation.css (L153-155 新增 .mini-player__play-btn > .icon-play { transform: translate3d(1px, 0, 0); })

## 第 008 轮 · [书架排版精度] 书架 Hero 封面与右侧四行信息流垂直中心对齐审查
- **审查文件**：`prototype/src/components/BookshelfScreen.tsx`, `prototype/src/styles/bookshelf.css`, `prototype/src/data/mockData.ts`
- **独立审查发现（medium）**：对 BookshelfScreen.tsx（L129-149、L228-274）、bookshelf.css（L106-180、L458-460）及 base.css（L684-688、L831-865、L964-967）、tokens.css（L22-30）的逐像素核验发现三处影响 .hero-book-row 垂直中心对齐与行距节奏的真实微瑕疵：

1. 左右总高度失衡（默认视口 +13~16px、360×800 紧凑视口 +24~27px 溢出）：
   - 左侧 <BookCover size="md" /> 在 base.css:684-688 为 88×121px，在 [data-viewport='360x800']（base.css:964-967）收缩为 80×110px。
   - 右侧 .hero-book-info 5 行累计高度为：.hero-kicker（line-height: 16px + margin-bottom: 4px = 20px，含 inline-flex strut 约 23px）+ .hero-title（line-height: 24px）+ .hero-subtitle（2px + 18px + 8px = 28px）+ .hero-progress-line（.hero-progress-pct line-height: 16px + margin-bottom: 10px = 26px）+ .hero-cta-row（.btn-ink / .btn-well height: 36px）= 134px（实际渲染约 137px）。
   - 在 align-items: center 下，右侧比 121px 封面高出约 16px（上下各突出 ~8px）；在 360×800 下 bookshelf.css:458-460 仅缩减了 --hero-pad: 14px 而未同步压缩右侧字号/行距/按钮高度，导致右侧比 110px 封面高出约 27px（上下各悬空 ~13.5px），封面明显偏小且被上下信息挤压。

2. .hero-book-info 块级流中的 inline-flex 基线 strut 破坏行距阶梯：
   - bookshelf.css:112-127 中 .hero-book-info 为普通 block（未设 display: flex; flex-direction: column），而首个子元素 .hero-kicker 为 display: inline-flex。按 CSS 块级行框规则，inline-flex 会继承父级匿名行框的默认 strut 与基线留白（约 +3~4px），使 kicker->title 视觉间距达 ~7~8px，反而显著大于 title->subtitle 的 2px，并接近 subtitle->progress 的 8px，削弱了“角标+书名+章节”上方信息簇的紧凑分组感；且 .hero-kicker 缺少单行省略兜底。
   - 此外 .hero-progress-pct（bookshelf.css:168-169）设为 font-size: 11px; line-height: 16px，与 tokens.css:23 定义的 --fs-xs: 11px / --lh-xs: 15px 相差 1px。

3. Listen Hub（BookshelfScreen.tsx:136-141）复用 .hero-book-row 时，因 .hero-book-info 未采用 flex 列布局，span.hero-title 与 span.hero-subtitle 依赖了内联 style={{ display: 'block' }}。
- **改进建议**：在不改动 base.css 公共原语、严格保持三档 Liquid Glass（Real/Natural/Soft）0px 几何偏移与 L1->L3 层级不变的前提下，仅在 bookshelf.css 与 BookshelfScreen.tsx 做精准微调，使右侧信息流与左侧封面高度误差收敛至 ±1px：

1. prototype/src/styles/bookshelf.css（L112-180 区域）：
   - 将 .hero-book-info 改为弹性列容器，消除 inline-flex 基线 strut：
     .hero-book-info { flex: 1; min-width: 0; display: flex; flex-direction: column; }
   - 收敛上方信息簇与进度/按钮行距阶梯（16 + 2 + 24 + 2 + 18 + 6 + 15 + 8 + 32 = 123px，与 121px 封面仅差 2px / 上下各 1px 光学齐平）：
     - .hero-kicker：改为 display: flex; max-width: 100%; margin-bottom: 2px;，并补充 .hero-kicker > span { min-width: 0; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
     - .hero-subtitle：margin: 2px 0 6px;
     - .hero-progress-line：margin-bottom: 8px;
     - .hero-progress-pct：line-height: 15px;（对齐 tokens.css --lh-xs）
     - 仅在 .hero-showcase .hero-cta-row 内收紧主次按钮视觉高度至 32px，并用 ::after 伪元素保持 >=44px 触控热区（参照 player.css:579-583）：
       .hero-showcase .hero-cta-row .btn-ink,
       .hero-showcase .hero-cta-row .btn-well {
         position: relative;
         height: 32px;
         padding: 0 13px;
         font-size: 12px;
       }
       .hero-showcase .hero-cta-row .btn-ink::after,
       .hero-showcase .hero-cta-row .btn-well::after {
         content: '';
         position: absolute;
         inset: -6px -2px;
       }

2. prototype/src/styles/bookshelf.css（L458-460 区域，补齐 360x800 紧凑视口同步缩放，匹配 80×110px 封面）：
   - 在 [data-viewport='360x800'] 下追加（15 + 2 + 22 + 1 + 16 + 5 + 15 + 6 + 30 = 112px，与 110px 封面上下各 1px 齐平）：
     [data-viewport='360x800'] .hero-book-row { gap: 12px; }
     [data-viewport='360x800'] .hero-kicker { font-size: 11px; line-height: 15px; margin-bottom: 2px; }
     [data-viewport='360x800'] .hero-title { font-size: 17px; line-height: 22px; }
     [data-viewport='360x800'] .hero-subtitle { margin: 1px 0 5px; font-size: 12px; line-height: 16px; }
     [data-viewport='360x800'] .hero-progress-line { margin-bottom: 6px; }
     [data-viewport='360x800'] .hero-showcase .hero-cta-row .btn-ink,
     [data-viewport='360x800'] .hero-showcase .hero-cta-row .btn-well {
       height: 30px;
       padding: 0 12px;
     }

3. prototype/src/components/BookshelfScreen.tsx（L136-141）：
   - 随着 .hero-book-info 改为 display: flex; flex-direction: column（子项自动块化），移除 Listen Hub 中 span.hero-title 与 span.hero-subtitle 上多余的 style={{ display: 'block' }} 内联样式。
- **设计师评估（采纳并落地）**：接受并落地审查意见，仅在允许编辑的 bookshelf.css 与 BookshelfScreen.tsx 内完成垂直中心对齐与行距阶梯收敛：1) 将 .hero-book-info 改为 flex 列容器并把 .hero-kicker 改为 display: flex + max-width: 100%，彻底消除 inline-flex 行框基线 strut 与未生效垂直外边距导致的 7~8px 误膨胀，同时用 .hero-kicker > span:not(.wave-bars) 为角标文案补齐单行省略兜底且不误伤波形指示 span；2) 对齐 --lh-xs（.hero-progress-pct line-height: 15px），收敛默认视口行距与 .hero-showcase 内按钮高度至 32px（18+24+26+23+32=123px，相对 121px 封面仅 ±1px 光学齐平），并通过 ::after inset: -6px -2px 维持 44px 触控热区；3) 补齐 [data-viewport='360x800'] 同步紧凑缩放（17+22+22+21+30=112px，相对 110px 封面仅 ±1px 齐平，且 30px 按钮使用 ::after inset: -7px -2px 维持 44px 触控热区）；4) 因 flex 列容器已自动块化子项，移除 Listen Hub 中 span.hero-title 与 span.hero-subtitle 的冗余内联 style={{ display: 'block' }}。三档透彩 0px 几何不变与 L1-L3 同心层级完全保持。
- **落地结果**：prototype/src/styles/bookshelf.css (L112-205, L483-521) & prototype/src/components/BookshelfScreen.tsx (L136-137)

## 第 009 轮 · [Agent 左右边距] Agent 抽屉顶栏、内容区与底栏水平栅格对齐全局 --page-px
- **审查文件**：`prototype/src/components/AgentSheet.tsx`, `prototype/src/styles/agent.css`
- **独立审查发现（optimal）**：已对 prototype/src/styles/agent.css 与 prototype/src/components/AgentSheet.tsx 进行逐行审查：
1. 水平栅格对齐（var(--page-px)）：
   - prototype/src/styles/agent.css 第 53-60 行 `.agent-topbar` 使用 `padding: 2px var(--page-px) 10px;`（360x800 断点第 609-611 行仅收紧 `padding-bottom: 7px;`，左右仍继承 `var(--page-px)`）。
   - 第 151-160 行 `.agent-body` 使用 `padding: 4px var(--page-px) 14px;`（360x800 断点第 613-616 行使用 `padding: 2px var(--page-px) 8px;`）。
   - 第 514-520 行 `.agent-footer` 使用 `padding: 3px var(--page-px) 18px;`（360x800 断点第 653-656 行使用 `padding: 1px var(--page-px) 16px;`）。
   - 第 522-529 行 `.suggestion-row` 采用 `margin: 0 calc(var(--page-px) * -1); padding: 5px var(--page-px);`，在实现横向全幅滚动溢出的同时，首尾胶囊严格锚定全局 `--page-px` 导轨。
2. 全局变量联动与三档光学稳定性：
   - tokens.css 第 38 行定义 `--page-px: 18px`，base.css 第 961 行 `[data-viewport='360x800']` 覆盖为 `--page-px: 15px`。
   - AgentSheet.tsx（第 241、289、636 行）未对 `.agent-topbar` / `.agent-body` / `.agent-footer` 注入任何覆写水平边距的 inline style；Real / Natural / Soft 三档切换仅作用于色彩/折射/焦散变量，水平栅格与盒模型保持 0px 偏移。
   - 三段区域均未发现硬编码 16px 导致的导轨错位问题，左/右垂直基准线在各视口下完全统一。
- **改进建议**：Already optimal — preserve current design
- **设计师评估（审定最优（保持克制））**：独立审查确认当前【Agent 抽屉顶栏、内容区与底栏水平栅格对齐全局 --page-px】已处于最佳平衡状态，保持克制不做冗余改动以防过度设计。
- **落地结果**：Verified optimal — 保持当前高完成度实现

## 第 010 轮 · [播放器图标居中] 全屏播放器主播放圆钮与 ±15s / 上下章图标光学重心校准
- **审查文件**：`prototype/src/components/PlayerScreen.tsx`, `prototype/src/styles/player.css`, `prototype/src/App.tsx`, `prototype/src/styles/base.css`
- **独立审查发现（medium）**：1) 主播放圆钮播放图标光学偏左（prototype/src/styles/player.css#L341-352 & prototype/src/components/PlayerScreen.tsx#L325-332）：`.transport-main-play`（58×58px，360×800 下 #L645-648 为 52×52px）仅用 `inline-flex` 几何居中渲染 `<PlayIcon size={22} />` 与 `<PauseIcon size={22} />`。Lucide `Pause` 两竖条关于 x=12 轴对称，但实心右向三角 `Play`（24×24 viewBox 内垂直底边在 x=5、右尖端在 x≈21）光学重心位于 x≈10.33（偏左约 1.5px），且 `.crisp-svg`（base.css#L42-48）带有 `transform: translateZ(0)`，暂停态下播放三角在圆形按钮中视觉明显偏左。
2) ±15s 图标圆环与数字“15”尺寸偏紧且纵向偏下（prototype/src/components/PlayerScreen.tsx#L322,340 & prototype/src/styles/base.css#L50-66）：`PlayerScreen.tsx` 在 44×44px 的 `.transport-icon-btn` 中传入 `<Rewind15Icon size={20} />` / `<Forward15Icon size={20} />`，导致未命中 `Icons.tsx#L177,187` 的 `s >= 24`（9px）分支，只能落回 `base.css#L58-66` 的 `font-size: 8px; line-height: 1; margin-top: 2px;`。在 20×20px 框中，圆弧内径仅 13.5px（y=3.25..16.75px），顶部箭头底边下探至 y≈7.42px；而 `position: absolute` 配合 `margin-top: 2px` 将 8px 字框整体下推整整 2px（占 8..16px），距离底部圆弧仅剩 0.75px、顶部留白达 4.75px，视觉明显下沉逼近底弧，且 8px 字号在非高分屏下易出现“5”横笔粘连或发虚。
3) 上下章按钮（`PlayerScreen.tsx#L313,350` `<SkipPrevIcon size={20} />` / `<SkipNextIcon size={20} />`）在 24×24 viewBox 内跨度 x=3..21、居中对称度良好，但与同排 20px 的 ±15s 相比，±15s 因内部含双位数字视觉体量略显局促；`App.tsx` 返回栈与三档透彩容器切换零偏移均正常。
- **改进建议**：1) 在 `prototype/src/styles/player.css` 中为 `.transport-main-play` 内的播放三角增加独立光学右移（仅作用于 `.lucide-play`，不影响对称的 `.lucide-pause`，且保留 `.crisp-svg` 的 `translateZ(0)` 锐化层）：
```css
.transport-main-play .lucide-play {
  transform: translateX(1.5px) translateZ(0);
}
```
2) 在 `prototype/src/components/PlayerScreen.tsx#L322,340` 将 `Rewind15Icon` 与 `Forward15Icon` 的 `size` 从 `20` 调整为 `24`（与 `44×44px` `.transport-icon-btn` 及组件默认 24px 基准一致，同时自然激活 `9px` 数字字号，令内环净空由 13.5px 扩至 16.3px，并与外侧 20px 上下章图标形成中心向两侧递减的视觉阶梯）。
3) 在 `prototype/src/styles/base.css#L58-66` 校准 `.seek15-glyph__num`，消除 `margin-top: 2px` 造成的下沉贴边与亚像素锯齿：
```css
.seek15-glyph__num {
  position: absolute;
  font-size: 8px;
  font-weight: 700;
  line-height: 10px;
  letter-spacing: -0.03em;
  font-variant-numeric: tabular-nums;
  margin-top: 1px;
  transform: translateZ(0);
  -webkit-font-smoothing: antialiased;
}
```
（24px 容器搭配偶数 `line-height: 10px` 与 `margin-top: 1px` 使字框严格落在整数像素 `y=8..18px`，上距箭头端约 1.2px、下距底弧约 4.4px，光学居中且与 `.crisp-svg` 同一合成层无锯齿。）
- **设计师评估（采纳并落地）**：经核验，三项微调均能实质性提升全屏播放器播控区的光学居中与矢量字形清晰度，且严格保持三档透彩 0px 布局恒定与三级同心光学体系，无额外功能侵入或文件越界：1) 为 .transport-main-play .lucide-play 增加 translateX(1.5px) translateZ(0)，仅对非对称播放三角进行光学右移校准，不影响对称的 Pause 图标并保留 .crisp-svg 的锐化合成层；2) 将 PlayerScreen.tsx 中 44×44px .transport-icon-btn 内的 Rewind15Icon / Forward15Icon 由 size={20} 调整为 size={24}，触发 Icons.tsx 中 s >= 24 的 9px 数字分支，扩大内环净空并与外侧 20px 上下章图标建立中心向两侧递减的视觉阶梯；3) 在 base.css 中将 .seek15-glyph__num 调整为 line-height: 10px、margin-top: 1px 并添加 transform: translateZ(0) 与 -webkit-font-smoothing: antialiased，消除原 margin-top: 2px 导致的下沉贴弧与亚像素发虚。
- **落地结果**：prototype/src/styles/player.css (.transport-main-play .lucide-play L354-356); prototype/src/components/PlayerScreen.tsx (Rewind15Icon/Forward15Icon size={24} L322, L340); prototype/src/styles/base.css (.seek15-glyph__num L58-68)

## 第 011 轮 · [色彩与对比阶梯] 浅色与深色三级文字对比度梯度精细校准
- **审查文件**：`prototype/src/styles/tokens.css`, `prototype/src/components/LiquidGlassDefs.tsx`, `design/design-tokens.json`, `design/design-system.md`, `design/navigation-comparison.md`, `design/information-architecture.md`
- **独立审查发现（medium）**：对目标文件（`prototype/src/styles/tokens.css`、`design/design-tokens.json` 等）的三级文字对比度梯度及令牌一致性进行实测计算后，发现浅色模式存在三处真实梯度失衡与文档漂移（深色模式已较均衡）：
1. **Token 漂移与失效灰字（`design/design-tokens.json:37` vs `tokens.css:94`）**：`design/design-tokens.json` 第 37 行仍残留 `"textTertiary": "#738096"`（`L*=53.3`），不仅与 `tokens.css` 第 94 行的 `--text-tertiary: #5B687E` 脱节，且 `#738096` 在浅色画布 `--bg-canvas: #E4EDF7` 上对比度仅 `3.38:1`，在最深丝绸底色 `--bg-silk-3: #BED6F0` 上仅 `2.68:1`，在 Real 档 `.lg-surface`（`rgba(255,255,255,0.26)` 叠 `--bg-silk-3`）上仅 `2.99:1`，严重发灰难认且低于 WCAG AA `4.5:1`。
2. **浅色模式二级/三级阶梯挤压与 Real 档边缘失守（`prototype/src/styles/tokens.css:92-94`、`design/design-tokens.json:35-37`）**：当前浅色三级文字色（`#111620` → `#485468` → `#5B687E`）感知明度 `L*` 分别为 `7.2 → 35.4 → 43.7`（`ΔL*` 为 `+28.2` 与 `+8.3`）。一方面，`--text-secondary`（`#485468`）与 `--text-tertiary`（`#5B687E`）之间仅拉开 `ΔL*=8.3`（相对亮度比仅 `1.36:1`），书卡元信息与辅助时间码/提示的层级区分偏弱；另一方面，`#5B687E` 在 `--bg-silk-3` 上仅 `3.77:1`，在 Real 档 `.lg-surface` 叠 `--bg-silk-3` 上为 `4.22:1`（若落在 L3 `.lg-well` 内为 `3.84:1`），小字号（`--fs-2xs`/`--fs-xs`/`--fs-sm`）下仍有发灰风险。
3. **高对比度回退层与常态二/三级重叠（`prototype/src/styles/tokens.css:371-373`、`design/design-tokens.json:360-362`）**：`@media (prefers-contrast: more)` 下浅色 `--text-tertiary: #4A5568`（`L*=35.9`）几乎与常态 `--text-secondary: #485468`（`L*=35.4`）重合；深色模式 `[data-mode='dark']`（`tokens.css:145-147`：`#E6ECF5` / `#B4C0D3` / `#8D9CB3`，`L*=93.2 → 77.3 → 63.9`，`ΔL*=-15.9 / -13.4`，即便在 Real 档或 `--bg-silk-3` 上三级字仍达 `5.46:1–6.89:1`）及 `LiquidGlassDefs.tsx`、`design-system.md` 等其余部分则已达标且保持 0px 布局偏移。
- **改进建议**：在保持 0px 布局尺寸偏移与深色模式现有均衡阶梯（`#E6ECF5` / `#B4C0D3` / `#8D9CB3`）不变的前提下，对浅色模式三级文字色阶及同步令牌做如下精准校准：
1. **`prototype/src/styles/tokens.css`（`[data-mode='light']` 第 92–94 行）**：
   - 保留 `--text-primary: #111620;`（`L*=7.2`，画布对比度 `15.31:1`）
   - 调整 `--text-secondary: #384457;`（`L*=28.5`，较主字拉开 `ΔL*=+21.3`，画布 `8.33:1` / Real 档叠 `--bg-silk-3` 为 `7.38:1`）
   - 调整 `--text-tertiary: #505D72;`（`L*=39.2`，较次级字清晰拉开 `ΔL*=+10.7`，画布 `5.64:1` / Real 档叠 `--bg-silk-3` 为 `4.99:1` / Real 档 `.lg-well` 内仍达 `4.54:1`，全材质档位稳过 AA `4.5:1` 且绝不发灰）
2. **`prototype/src/styles/tokens.css`（`@media (prefers-contrast: more)` `[data-mode='light']` 第 371–373 行）**：
   - 保留 `--text-secondary: #2D3748;`（`L*=22.9`，画布 `10.14:1`）
   - 将 `--text-tertiary: #4A5568;` 微深至 `--text-tertiary: #424E63;`（`L*=32.9`，较常态三级字再加深 `ΔL*=-6.3`，画布 `7.10:1` / Real 档 `6.29:1`）
3. **`design/design-tokens.json`（`color.light` 第 35–37 行及 `accessibility.moreContrast.light` 第 360–362 行）**：
   - 同步更新 `"textSecondary": "#384457"`、`"textTertiary": "#505D72"`（消除 `#738096` 漂移），并同步 `moreContrast.light.textTertiary` 为 `"#424E63"`。
- **设计师评估（采纳并落地）**：经独立核验，浅色模式存在三处真实问题：1) design/design-tokens.json:37 残留的 #738096 与 tokens.css:94 的 #5B687E 脱节，且在画布与 Real 档丝绸底色上均低于 WCAG AA 4.5:1；2) 常态浅色二级/三级（#485468 / #5B687E）明度差偏窄（ΔL*≈8.3），且 #5B687E 在 Real 档叠 --bg-silk-3 及 .lg-well 内低于 4.5:1；3) prefers-contrast: more 下浅色 --text-tertiary: #4A5568 几乎与常态二级字重叠。校准为 #384457 / #505D72 与高对比度 #424E63 后，浅色三级梯度的感知明度（L*≈7.2 / 28.5 / 39.2）清晰拉开，Real 档 .lg-well 最坏背景仍稳过 4.54:1，同时 100% 保持深色模式均衡阶梯与三档 0px 布局恒定。
- **落地结果**：prototype/src/styles/tokens.css ([data-mode='light'] L93-94: --text-secondary: #384457, --text-tertiary: #505D72; @media (prefers-contrast: more) [data-mode='light'] L373: --text-tertiary: #424E63); design/design-tokens.json (color.light L36-37: textSecondary: #384457, textTertiary: #505D72; accessibility.moreContrast.light L362: textTertiary: #424E63)

## 第 012 轮 · [Icon 线条与抗锯齿] 底部三 Tab 选中与未选中态图标描边粗细过渡及抗锯齿检查
- **审查文件**：`prototype/src/components/Icons.tsx`, `prototype/src/components/BottomNavigation.tsx`, `prototype/src/styles/navigation.css`
- **独立审查发现（low）**：1. 描边粗细过渡缺失与跨方案不同步（Icons.tsx L49-80 & navigation.css L236-258, L552-574）：
   - `BookshelfIcon`、`DiscoverIcon`、`HeadphonesIcon` 在 `BottomNavigation.tsx`（L80-84）中均以 `size={20}` 渲染，并仅通过 SVG 表现属性 `strokeWidth={opticalStroke(s, filled ? 0.3 : 0)}` 切换线宽（常态 `1.8`，对应视口实际约 `1.50px`；选中态 `2.1`，约 `1.75px`）。
   - `navigation.css` 中方案 A 的 `.dual-dock__tab`（L247）配置了 `transition: color 180ms ease`、`.dual-dock__indicator`（L232）配置了 `transition: transform 280ms var(--ease-snappy)`，但 `.dual-dock__icon-wrap` 内的 `.crisp-svg` 未配置 `stroke-width` 过渡，且 SVG 属性变更在部分引擎下无法直接触发 CSS transition，导致切换 Tab 时颜色渐变 180ms 而描边粗细在第 0ms 瞬间跳变。
   - 方案 B 的 `.bar-nav-b__tab`（L552-564）与 `.bar-nav-b__pill`（L566-573）完全缺少 `transition`，选中态切换时图标颜色、描边粗细与水滴胶囊均无过渡。
2. 选中/常态描边对比偏弱（Icons.tsx L46-79）：
   - 在 `size={20}` 下，`1.8` 与 `2.1` 仅差 `0.3`（屏幕渲染仅差 `0.25px` / +16.7%），在暗色或 Soft 柔和模式下（`--text-secondary: #B4C0D3` 与 `--text-primary: #E6ECF5` 亮度接近），单靠描边粗细差异略显克制；同时保持 `<= 2.25` 上限又是必要的，否则 `DiscoverIcon`（Compass 菱形指针）和 `BookshelfIcon`（BookOpen 中缝）尖角易粘连。
3. 亚像素抗锯齿与合成层采样细节（navigation.css L220-222, L254-258 & base.css L42-48）：
   - 在默认 `393x852` 与 `360x800` 下，`.dual-dock__tabs` 内部宽度分别为 `273px`（每格 `91px`）与 `246px`（每格 `82px`），均为整数像素；但在 `412x915` 视口下，三等分格宽为 `292 / 3 = 97.333px`，使 20px 图标居中落在 `38.667px` 亚像素位置。由于 `.crisp-svg` 带有 `transform: translateZ(0)`，图标会被光栅化为独立 20×20 GPU 纹理后再按 `.667px` 偏移做双线性采样合成，导致 `BookOpen` 垂直书脊与 `Headphones` 竖向耳罩边缘在低 DPR 屏上出现轻微发虚。此外 `.dual-dock__icon-wrap` 仅声明了 `height: 20px` 而未显式锁定 `width: 20px; justify-content: center`。
- **改进建议**：1. 在 `prototype/src/components/Icons.tsx` 中微调底部三 Tab 图标的描边阶梯并改由 CSS `style` 驱动 `strokeWidth` 以支持平滑插值过渡（保持总上限 `2.25` 不变，避免 `Compass` 指针与 `BookOpen` 中缝在 20px 下糊边）：
   - `BookshelfIcon` / `DiscoverIcon` / `HeadphonesIcon` 改为：
     `const stroke = opticalStroke(s, filled ? 0.35 : -0.05);`
     即 `size=20` 时常态 `1.75`（约 `1.46px`）→ 选中态 `2.15`（约 `1.79px`，对比度由 +16.7% 提升至 +22.9% 且仍安全低于 `2.25` 粘连阈值），并将 `style={{ strokeWidth: stroke }}` 传给 `<BookOpen />` / `<Compass />` / `<Headphones />`（同时保留 `strokeWidth={stroke}` 兜底）。
2. 在 `prototype/src/styles/navigation.css` 中补齐描边过渡、方案 B 状态过渡与直接矢量光栅化（0px 布局偏移，不改动三档液态玻璃几何尺寸）：
   - 为 `.dual-dock__icon-wrap`（L254-258）补充 `width: 20px; justify-content: center;`。
   - 新增 `.dual-dock__icon-wrap .crisp-svg, .bar-nav-b__pill .crisp-svg { transform: none; transition: stroke-width 180ms ease; }`：因父级 `.dual-dock__tab` 与 `.bar-nav-b__pill` 均位于 `.lg-surface::before`（`backdrop-filter` 伪层）之上（`z-index >= 2`），取消静态 Tab 图标多余的 `translateZ(0)` 独立纹理合成，可让 `shape-rendering: geometricPrecision` 直接对齐目标像素网格消除 `412x915` 下的双线性重采样模糊，并实现 `stroke-width` 与 `color` 同步 180ms 过渡。
   - 为 `.bar-nav-b__tab`（L552）补充 `transition: color 180ms ease;`，为 `.bar-nav-b__pill`（L566）补充 `border: 1px solid transparent; transition: background-color 180ms ease, border-color 180ms ease, box-shadow 180ms ease;`（提前占位 1px 透明边框以消除激活 `.lg-droplet` 时的边框突变，同时保持 54×30 尺寸 0px 偏移）。
- **设计师评估（采纳并落地）**：经核查源代码，独立审查意见的三项发现均属实且改进方案在不破坏任何铁律红线的前提下显著提升了视觉精致度：1）在 Icons.tsx 中将底部三 Tab 图标描边阶梯从 1.8/2.1（+16.7%）调整为 1.75/2.15（+22.9%），仍严格处于 [1.55, 2.25] 光学安全区间内，既强化了暗色/柔和模式下的选中辨识度，又避免 Compass 菱形指针与 BookOpen 中缝粘连，同时通过 CSS inline style 驱动 strokeWidth 以支持平滑插值；2）在 navigation.css 中为 .dual-dock__icon-wrap 补齐 width: 20px 与 justify-content: center，并针对处于 .lg-surface::before 滤镜伪层之上的 .dual-dock__icon-wrap .crisp-svg 与 .bar-nav-b__pill .crisp-svg 覆写 transform: none，消除 412x915 视口三等分亚像素落点下的独立 GPU 纹理双线性重采样发虚，并添加 180ms stroke-width 过渡与 color 同步；3）为方案 B 的 .bar-nav-b__tab 补齐 color 180ms 过渡，为 .bar-nav-b__pill 预置 1px 透明边框并添加 background-color/border-color/box-shadow 180ms 过渡，保持 54×30 几何尺寸 0px 偏移的同时消除激活水滴胶囊时的边框与状态跳变。
- **落地结果**：prototype/src/components/Icons.tsx (BookshelfIcon/DiscoverIcon/HeadphonesIcon L49-86: opticalStroke bias adjusted to -0.05/0.35 with style={{ strokeWidth: stroke }} + strokeWidth={stroke}); prototype/src/styles/navigation.css (.dual-dock__icon-wrap L254-260, .dual-dock__icon-wrap .crisp-svg & .bar-nav-b__pill .crisp-svg L262-266, .bar-nav-b__tab L560-569, .bar-nav-b__pill L575-587)

## 第 013 轮 · [UI 文字数量精简] 书架、发现壳层与听书壳层按钮及状态文案精炼度审查
- **审查文件**：`prototype/src/components/BookshelfScreen.tsx`, `prototype/src/styles/bookshelf.css`, `prototype/src/data/mockData.ts`
- **独立审查发现（medium）**：对 BookshelfScreen.tsx、bookshelf.css 与 mockData.ts 进行逐行文案精炼度与窄屏排版审查，发现 4 处真实存在的文案冗余、术语不统一及窄屏截断风险（bookshelf.css 与 mockData.ts 本身无赘字问题，但 bookshelf.css 窄屏约束放大了文案过长缺陷）：
1. 【续跑提示条字数过长 + 术语不一致】BookshelfScreen.tsx L281-283：`.hero-recovery-well__text` 现状为 `后台续跑中 · 已完成 ${recoveryDoneChapters}/42 章` 与 `已缓存 ${recoveryDoneChapters}/42 章 · 续跑不重复扣费`（20 字符）。结合 bookshelf.css L244-255（`11px`、`white-space: nowrap`）与 L483 `[data-viewport='360x800'] .hero-showcase { --hero-pad: 14px }` 计算，360×800 视口下 `__text` 仅剩约 192px 净宽，20 字符实测约 193px，贴近边界极易触发省略号截断；同时此处用“扣费”，而听书页 L157 写“不重复计费”，用词不统一。
2. 【发现壳层含内部研发术语且正反重复】BookshelfScreen.tsx L84、L88、L91、L99：`.discover-search-pill`（L84）`搜索书名，或直接告诉 Agent 想看什么…` 含口语赘字“直接”与冗余省略号；`.editorial-kicker`（L88）`M3 阶段扩展 · 当前支持自然语言找书` 与 `.editorial-card__desc`（L91）`在线书源搜索、多态导入结果卡与本地 TXT / EPUB 解析将在 M3 完整呈现。现在可直接点击下方按钮体验 Agent 语义找书。`（60 字）暴露内部里程碑与组件术语（“M3 阶段扩展”“多态导入结果卡”“将在 M3 完整呈现”），且末句引导语与下方按钮 `让 Agent 推荐书单`（L99）语义重复。
3. 【空书架引导语与按钮同义重复】BookshelfScreen.tsx L200、L209、L213：`.editorial-card__desc`（L200）`支持导入本地 TXT / EPUB 与在线书源，也可以直接告诉 Agent 你想读的题材。` 后半句与紧邻主按钮 `告诉 Agent 你想看什么`（L209，12 字口语问句）完全重复；次按钮 `导入示例书籍与书源`（L213，9 字）偏长。
4. 【听书壳层按钮偏长及章节格式细节不统一】BookshelfScreen.tsx L140（`打开全屏播放器` 中“全屏”偏技术词）、L154（`{recoveryDoneChapters} / 42 章` 斜杠两侧带空格，与 L282-283 `${recoveryDoneChapters}/42 章` 不一致）、L157（`已完成章节均保存在本地缓存，断点续跑不重复计费。` 中“均保存在”偏口语啰嗦）、L166（`继续生成剩余章节` 达 8 字，对比书架主按钮 `继续听书`/`阅读` 显著偏长）；此外 L313 `'同人 · 14章有声'` 为硬编码数字，未复用 `book.audioReadyChapters`。
- **改进建议**：仅做纯文案与数据绑定微调（不改动任何 CSS 盒模型尺寸与三档透彩光学结构，保持 0px 布局偏移）：
1. BookshelfScreen.tsx L281-283（续跑 well）：将文案精简并统一术语为
   `recoveryRunning ? \`续跑中 · 已完成 \${recoveryDoneChapters}/42 章\` : \`已缓存 \${recoveryDoneChapters}/42 章 · 不重复计费\``（由 20 字符缩至 15 字符，360×800 下留出 ~30px 余量，彻底消除截断风险）。
2. BookshelfScreen.tsx L84、L88、L91、L99（发现壳层）：
   - L84：`搜索书名，或告诉 Agent 想看什么`
   - L88：`自然语言找书 · 智能推荐`
   - L91：`在线书源搜索与本地 TXT / EPUB 解析即将上线，现可通过 Agent 语义找书。`
   - L99：`让 Agent 找书`
3. BookshelfScreen.tsx L200、L209、L213（空状态卡）：
   - L200：`支持导入本地 TXT / EPUB 与在线书源。`
   - L209：`让 Agent 找书`
   - L213：`导入示例书架`
4. BookshelfScreen.tsx L140、L154、L157、L166、L313（听书壳层与藏书元信息）：
   - L140：`打开播放器`
   - L154：`{recoveryDoneChapters}/42 章`（与 L282-283 紧凑斜杠格式统一）
   - L157：`已完成章节已本地缓存，续跑不重复计费。`
   - L166：`{recoveryRunning ? '查看进度' : '继续生成'}`
   - L313：`` `同人 · \${book.audioReadyChapters}章有声` ``（消除硬编码，与 L315 对齐）。
- **设计师评估（采纳并落地）**：经独立复核，审查意见指出的 4 处文案冗余、术语不一致与 360×800 窄屏截断风险均属实且可在不改动任何 CSS 盒模型尺寸与三档透彩光学结构的前提下干净修复：1) 将 Hero 续跑提示条缩短为“续跑中 · 已完成 ${recoveryDoneChapters}/42 章”与“已缓存 ${recoveryDoneChapters}/42 章 · 不重复计费”，统一“计费”口径并消除 360×800 视口下 `.hero-recovery-well__text` 的省略号截断风险；2) 移除发现页“M3 阶段扩展”“多态导入结果卡”等内部研发术语与重复引导语；3) 精简空书架描述与主次按钮，消除与主按钮语义重复；4) 统一听书页“{recoveryDoneChapters}/42 章”紧凑斜杠、简化按钮为“打开播放器”与“查看进度/继续生成”，并将藏书角标元信息“同人 · 14章有声”替换为动态绑定 `book.audioReadyChapters`。
- **落地结果**：prototype/src/components/BookshelfScreen.tsx: L84-100（发现壳层搜索条与引导卡文案精简去研发术语）, L140-166（听书壳层按钮、进度标签与说明精简统一）, L199-211（空书架引导语与按钮精简）, L279-282（Hero 续跑提示条字数精简与“不重复计费”术语统一）, L311（藏书元信息改用 ${book.audioReadyChapters}）

## 第 014 轮 · [UI 文字数量精简] Agent 面板引导语、上下文胶囊与建议词字数精简与统一
- **审查文件**：`prototype/src/components/AgentSheet.tsx`, `prototype/src/styles/agent.css`
- **独立审查发现（medium）**：针对 `prototype/src/components/AgentSheet.tsx` 与 `prototype/src/styles/agent.css` 的 UI 文案数量与半屏扫视效率审查，发现以下 5 处真实存在的文案冗余与不统一问题（在 `360x800` 半屏 `height: 64%` 下尤为明显）：

1. **上下文胶囊在解绑态过长截断**：
   - `AgentSheet.tsx:263` 未关联态文案为 `全局对话 · 点击关联《{activeBook.title}》`（17~20+ 字），含“对话”“点击”冗余操作提示词。在 `agent.css:62-96`（`360x800` 视口顶部胶囊可用宽度约 `236px`、`12px` 字号）下极易触发 `text-overflow: ellipsis` 截断；且已关联态 `AgentSheet.tsx:246`（`听书中 · 《诡秘之主》第 42 章`）与未关联态结构不对称。

2. **引导语 `leadSummary` 普遍 24–32 字且与下方卡片信息重复，半屏折行占高**：
   - `AgentSheet.tsx:67` 默认态 `'《诡秘之主》上次配音停在第 30 章，本地已缓存音频可直接复用：'`（29 字）与 `310-311` 卡片内 `断点续跑 · 《诡秘之主》` / `已完成 30 / 42 章 · 本地缓存省 ¥6.40` 三重重复；
   - `AgentSheet.tsx:129-130, 529` 偏好切换态在引导语中完整重复 `${afterLabel}` / `${beforeLabel}`（22~24 字），下方 `493-518` 卡片再次重复同一标签；
   - `AgentSheet.tsx:136` 声线微调态 `'已根据人物性格筛选 3 组声线候选，仅作用于未生成章节：'`（27 字）与 `550` 副标题 `'更换后默认仅对未生成章节生效'` 完全重复；
   - `AgentSheet.tsx:152` 同人配音态 `'识别为原神同人（置信度 96%），已按人物性格配好音色方案：'`（29 字）与 `370` 徽章 `同人 96%` 重复，且全量 `leadSummary` 均带冗余尾部冒号 `：`。在 `360x800` 半屏下（`agent.css:187-193` `13px`），上述引导语均折成 2 行，多占约 `19px` 宝贵半屏空间。

3. **建议词胶囊 `quickSuggestions` 同义异名且字数不均**：
   - `AgentSheet.tsx:206`（`player`）为 `short: '切柔和护眼'`，而 `211`（`bookshelf`）为 `short: '切柔和透彩'`，两者触发完全相同的 `full: '切换成柔和透彩，护眼一点'`；
   - 长度跨度 5~7 字（如 `'同人多角色配音'` 7 字、`'查看续跑任务'` 6 字），在 `agent.css:522-546`（`padding: 0 12px`, `gap: 6px`）下 `360px` 宽度紧凑甚至触发横向溢出。

4. **同人配音卡副标题、试听条与费用行冗余，易在 360px 折行**：
   - `AgentSheet.tsx:368` 副标题 `'作品资料库核验 · 风格匹配合法音色（非原声克隆）'`（22 字）在右侧有 `同人 96%` 胶囊时仅剩约 `218px`，必然折成 2 行；
   - `AgentSheet.tsx:383-384` 试听条左侧写 `'试听 15 秒多角色对话片段'`，右侧 `.mix-preview-pill__time` 又显示 `'0:15'`，“15 秒”重复；
   - `AgentSheet.tsx:440-461` 费用行 `'音频约 58 分钟 · 扣缓存 -¥0.60'` + `'¥2.80 预估 ¥2.20'` 在 `360x800` 下接近 `285px` 临界宽度（设了 `flexWrap: 'wrap'`），“音频”“扣缓存”略显啰嗦。

5. **跳转播放器 CTA 动词不统一**：
   - 同一 `onJumpToPlayer` 动作在 5 张卡片中出现了 5 种不同文案：`立即收听全本`（`332`）、`边生成边听`（`346`）、`进入播放器`（`354`）、`去听书`（`480`）、`试听`（`614`），其中 `341-355` 在 `recoveryRunning` 时左右两个按钮均调用 `onJumpToPlayer('mysteries')`，语义重叠。
- **改进建议**：在不改变任何三档 Liquid Glass 光学层级与容器尺寸（0px 几何偏移）的前提下，对 `prototype/src/components/AgentSheet.tsx` 进行如下精准文案精简与统一：

1. **精简上下文胶囊（`AgentSheet.tsx:245-264`）**：
   - 已关联态保持 `{contextSource === 'player' ? '听书中' : '当前'} · 《{activeBook.title}》第 {activeBook.currentChapterIndex} 章`；
   - 未关联态（`263`）由 `'全局对话 · 点击关联《{activeBook.title}》'` 精简为 `'全局 · 关联《{activeBook.title}》'`（减少 4 字，消除“点击”操作引导词，360px 下不截断）。

2. **压缩 `leadSummary` 为 12–18 字单行提示，消除尾部冒号与卡片重复（`AgentSheet.tsx:66-68, 127-154, 300-303, 529`）**：
   - 默认 / `recovery`（`67, 144`）：`'第 ' + recoveryDoneChapters + ' 章中断，已缓存章节自动复用'`（17 字）；已完成态（`143, 301`）：`'42 章已全部合成，可直接收听'`（14 字）；
   - `pref-undo`（`129, 130, 529`）：`'当前已是该外观，无需切换'` / `'已实时应用新外观，可随时撤销'` / `'已恢复切换前的外观配置'`（11–14 字，避免与卡片内 `${beforeLabel} → ${afterLabel}` 重复）；
   - `voice-refine`（`136, 137`）：`'已筛选 3 组贴合人设的声线候选'` / `'当前书籍暂无角色音色方案'`（删除与 `550` 重复的“仅作用于未生成章节”）；
   - `book-search`（`148`）：`'已从书源筛出 2 本适合多角色演绎的小说'`（19 字）；
   - `cast-plan`（`152`）：`'已识别 IP 设定并按人设匹配音色方案'`（18 字，删除与 `370` 重复的 `96%`）。

3. **统一建议词 `quickSuggestions` 长度与命名（`AgentSheet.tsx:202-213`）**：
   - `player`：`男主更低沉`（5 字）、`柔和护眼`（4 字）、`断点续跑`（4 字）；
   - `bookshelf`：`同人多角色`（5 字）、`柔和护眼`（4 字，与 `player` 完全统一）、`找悬疑书`（4 字）。保留 `full` 原字段不变以确保 `handleIntent` 关键词路由兼容。

4. **精简同人卡副标题、试听条与费用行（`AgentSheet.tsx:368, 383, 442, 460`）**：
   - `368` 副标题：`'资料库核验 · 合法风格音色（非克隆）'`（18 字，避免 360px 折行）；
   - `383` 试听条：`'试听多角色对话片段'`（9 字，时长交由右侧 `0:15` 独立呈现）；
   - `442, 460` 费用行：左侧改为 `'{activeScope.duration} · 缓存抵扣 '` + `-¥{...}`（省去“音频”二字），右侧保留 `<del>¥{rawCost}</del> <strong>预估 ¥{finalCost}</strong>`，确保 `360x800` 单行稳固不换行。

5. **统一播放器跳转 CTA 动词（`AgentSheet.tsx:332, 346, 354, 480, 614`）**：
   - 将主听书动作统一为 `'去听书'`（或 `'立即收听'`，如 `332` `'去听全本'`、`346` `'边合成边听'`、`354` `'去听书'`、`480` `'去听书'`、`614` `'去试听'`），提升跨卡片扫视一致性。

6. **可选微调 `agent.css:190`**：
   - `.agent-lead` 的 `line-height: 1.5` 改为 `var(--lh-base)`（`18px`），配合单行精简文案实现整数像素行高对齐（`tokens.css:25`）。
- **设计师评估（采纳并落地）**：审查意见直击 360x800 半屏高度下的文案折行、胶囊截断、同义异名与跨卡片 CTA 动词不统一等实际体验痛点，且全量修改不改变三档 Liquid Glass 光学层级与容器几何尺寸。已逐项落地：1) 精简未关联态上下文胶囊为「全局 · 关联《书名》」；2) 压缩 5 组引导语至单行并去除尾部冒号与下方卡片的重复信息；3) 统一建议词长度（4-5 字）与同名触发词「柔和护眼」，保留 full 字段路由兼容；4) 精简同人卡副标题、试听条去重「15 秒」及费用行去冗余；5) 统一播放器跳转 CTA 动词（去听全本 / 边合成边听 / 去听书 / 去试听）；6) 将 .agent-lead 行高对齐 var(--lh-base) (18px) 并移除 360x800 下多余的 1.44 小数行高覆盖。
- **落地结果**：prototype/src/components/AgentSheet.tsx (L66-68, L127-154, L202-213, L263, L300-302, L332, L346, L354, L368, L383, L442, L529, L614) & prototype/src/styles/agent.css (L190 .agent-lead line-height: var(--lh-base), removed L618-620 360x800 override)

## 第 015 轮 · [UI 文字数量精简] 播放器状态提示、子抽屉副标题与评审台文案精炼统一
- **审查文件**：`prototype/src/components/PlayerScreen.tsx`, `prototype/src/styles/player.css`, `prototype/src/App.tsx`, `prototype/src/styles/base.css`
- **独立审查发现（medium）**：对照全站核心术语『听书浮条 / 全屏播放器 / 透彩』与 360x800 单行承载宽度，PlayerScreen.tsx 与 App.tsx 存在术语不统一及多处提示文案偏长问题：
1. 核心术语漂移：
   - PlayerScreen.tsx L188：`title="收起至迷你播放条"` 仍使用旧称「迷你播放条」，与 App.tsx L674 及全站规范「听书浮条」不一致；L176 `aria-label="全屏听书播放器"` 与 App.tsx L398 等处的「全屏播放器」多出冗余字样。
   - App.tsx L235-237（`cycleGlassTier` Toast）：`已切换至 OriginOS 7「真实 (强光学折射)」` / `「自然 (均衡透彩)」` / `「柔和 (细腻毛玻璃)」` 共 24–25 字，与 L583、L667 的统一格式 `已切换至「真实 / 自然 / 柔和」透彩` 明显割裂，且「真实」「柔和」两档缺失「透彩」术语。
   - App.tsx L674（`onToggleMiniCollapsed` Toast）：收起分支 `'已收起至右下角功能球（长按可随时恢复）'` 未出现「听书浮条」（展开分支为 `'已恢复听书浮条'`），且达 21 字。
2. 360x800 紧凑视口文案冗长与折行风险：
   - App.tsx L738（`.reader-pure-tag`）：`'纯净阅读画布（0 折射 · 0 透明 · M3 交付完整阅读器）'` 含 29 个字符，在 360x800 内容区（316px 宽）下加上图标与内边距会撑破单行导致内联胶囊折行。
   - App.tsx L189 Toast：`「${c.name}」已更换为 ${alt.name}（仅作用于未生成章节）` 约 27 字，在 base.css `.app-toast`（360px 视口 `left:18px; right:18px; padding:9px 14px` 净宽约 296px）下易折成两行；L171 `'已解除「...」锁定'` 也不如 `'已解锁'` 简练统一。
   - App.tsx L534 / L552 / L554 / L561 / L568（三档透彩微距对照页）：副标题与三张卡片描述各 29–37 字，偏长；且 L552 `'真实 · Realistic'` 与左侧评审台 L256 `'真实 Real'` 英文后缀不一致。
   - PlayerScreen.tsx L298-299（`.optical-scrubber__status`）：`边生成边听 · 已合成 ${currentChapter.genPercent}%` / `'本章多角色音频已缓存'` 夹在两侧时间戳之间偏挤；L484 `'更改仅作用于未生成章节，已缓存音频不重算'`（19 字）、L592 `'用一句话让 Agent 匹配其他风格'`（17 字）、L604 `'支持边生成边听，失败章节可单独重试'`（17 字）均有精简空间。
- **改进建议**：仅做文案与无障碍标签的微创精炼，不改动任何 CSS 盒模型尺寸与三级同心透彩结构：
1. PlayerScreen.tsx：
   - L176：`aria-label="全屏听书播放器"` -> `aria-label="全屏播放器"`
   - L188：`title="收起至迷你播放条"` -> `title="收起至听书浮条"`
   - L245：`'正在同步本章多角色对白…'` -> `'同步本章对白中…'`
   - L298-299：`` `边听边生成 · ${currentChapter.genPercent}%` `` 与 `'多角色音频已缓存'`
   - L484：`'更改仅作用于未生成章节，已缓存音频不重算'` -> `'仅对未生成章节生效，已缓存不重算'`
   - L592：`'用一句话让 Agent 匹配其他风格'` -> `'让 Agent 匹配其他声线'`
   - L604：`'支持边生成边听，失败章节可单独重试'` -> `'支持边听边生成，失败可单章重试'`
2. App.tsx：
   - L171：``nextLocked ? `已锁定「${c.name}」跨章声线` : `已解锁「${c.name}」声线` ``
   - L189：`` `「${c.name}」已换为 ${alt.name}` ``（抽屉副标题已明确说明仅对未生成章节生效，Toast 保持单行 ≤18 字）
   - L235-237（统一透彩 Toast）：``showToast(`已切换至「${next === 'real' ? '真实' : next === 'natural' ? '自然' : '柔和'}」透彩`);``
   - L674：``showToast(next ? '听书浮条已收起，长按功能球可恢复' : '已恢复听书浮条');``
   - L738：`'纯净正文画布 · 0 玻璃 · 0 模糊'`（确保 360x800 `.reader-pure-tag` 严格单行）
   - L534 & L552-568（对照页与评审台对齐）：L534 精简为 `'同底对比 OriginOS 7 三档透彩光学表现'`；L552 `'真实 · Realistic'` 统一为 `'真实 · Real'`（对齐 L256）；三档 `desc` 分别精炼至 20–24 字内：
     - real：`'强光学折射与水波焦散，背景纹理呈液态扭曲'`
     - natural：`'适度折射保留玻璃厚度，兼顾通透与清晰度'`
     - soft：`'零折射高模糊纯毛玻璃，护眼耐看少干扰'`
3. player.css / base.css：无需改动尺寸与像素样式，保持 0px 布局偏移与三级同心光学容器不变。
- **设计师评估（采纳并落地）**：审查意见准确指出了全站核心术语漂移（「全屏播放器 / 听书浮条 / 透彩 / 真实 · Real」）与 360x800 紧凑视口下 Toast、进度状态及胶囊标签的冗余折行风险。已在仅允许修改的 PlayerScreen.tsx 与 App.tsx 中完成微创文案与无障碍标签精炼：统一「全屏播放器」「听书浮条」「已切换至「真实/自然/柔和」透彩」「真实 · Real」命名，缩短进度条状态、抽屉副标题、Toast 提示与纯净正文画布标签，在不改动任何 CSS 盒模型尺寸与三级同心液态玻璃架构的前提下消除折行隐患并提升文案一致性。
- **落地结果**：prototype/src/components/PlayerScreen.tsx (L176, L188, L245, L298-299, L484, L592, L604) & prototype/src/App.tsx (L171, L189, L235, L532, L550, L552, L559, L566, L672, L736)

## 第 016 轮 · [圆角阶梯数学] 全局圆角令牌阶梯 (--r-xs 至 --r-sheet) 比例和谐度审查
- **审查文件**：`prototype/src/styles/tokens.css`, `prototype/src/components/LiquidGlassDefs.tsx`, `design/design-tokens.json`, `design/design-system.md`, `design/navigation-comparison.md`, `design/information-architecture.md`
- **独立审查发现（medium）**：对负责范围内 6 份文件的圆角阶梯数学与文档同步检查结果如下：

1. **现有令牌阶梯与实际工程圆角脱节（缺失 `10px`、与 `22px` 碰撞）**：
   - `prototype/src/styles/tokens.css`（L51–57）、`design/design-tokens.json`（L236–243）与 `design/design-system.md`（L7, L60–67）当前同步定义的阶梯为严格 `+6px` 等差数列：`--r-xs: 8px`、`--r-well: 14px`、`--r-plaque: 20px`、`--r-card: 26px`、`--r-sheet: 32px`、`--r-pill: 9999px`。
   - 但在小尺寸区间，`8px → 14px` 跨度高达 `+75%`，导致系统实际大量硬编码 `10px`（如 `agent.css` L195 注释明确写出 `32px -> 22px -> 14px wells -> 10px droplet`、L467 `.seg-capsule__btn` 的 `10px`、`base.css` L603 `.specimen-app-icon` 与 L683 `.book-cover--xs` 的 `10px`），却未在 `tokens.css` 与 `design-tokens.json` 中提供对应的 `--r-sm: 10px` 令牌。
   - 同时，L2 内牌匾的实际实现（`agent.css` L197 `.focal-plaque`：`border-radius: 22px`）与悬浮迷你播放器（`navigation.css` L19 `.mini-player`：`border-radius: 22px`）绕开了 `--r-plaque: 20px`，造成 `design-tokens.json`（L93 `"concentricRadius": "20px"`、L239 `"plaque": "20px"`）和 `design-system.md`（L64 `--r-plaque: 20px`）与线上实现存在 `2px` 失步。若简单将 `8/10/14/20/22/26/32px` 全量并入同一阶梯，相邻步长会退化为不均匀的 `+2 / +4 / +6 / +2 / +4 / +6`，尤其 `20px` 与 `22px` 仅差 `2px`（`+10%`），缺乏层级辨识度。

2. **同心公式 $R_{\text{inner}} = R_{\text{outer}} - \text{padding}$ 与间距令牌不自洽**：
   - `tokens.css`（L51）与 `design-system.md`（L58）声明 `R_inner = R_outer - padding`，但 `design-tokens.json`（L257）仅记录 `"cardPadding": "18px"`。按 `18px` 内边距计算，`--r-card (26px) - 18px = 8px (--r-xs)`，无法推导出 `--r-well (14px)`；而实际卡片/牌匾内边距为 `12px–14px`（如 `.focal-plaque` `padding: 14px`、`.player-console` `28px - 14px = 14px`）。此外 `.focal-plaque`（`22px` 圆角、`14px` 内边距）内部按钮若严格代入公式应为 `8px`，当前复用 `var(--r-well)`（`14px`）略微过圆。

3. **其余负责文件核验**：
   - `prototype/src/components/LiquidGlassDefs.tsx`（L1–79）仅包含 SVG 光学折射滤镜（`#lg-refract-real`、`#lg-refract-natural`），无圆角硬编码，与三档材质零偏移铁律一致。
   - `design/navigation-comparison.md` 与 `design/information-architecture.md` 未硬编码冲突圆角令牌（`navigation-comparison.md` 的 L1→L2→L3 类名引用符合三层光学体系）。
- **改进建议**：建议做如下轻量且不破坏三档 Liquid Glass 0px 布局不变性的同心圆角收口：

1. **补齐小尺寸过渡令牌并消除 `20px / 22px` 重叠（`tokens.css` + `design-tokens.json`）**：
   - 保持主体结构阶梯的等差 `+6px` 韵律（`14 / 20 / 26 / 32px`）不引入 `22px` 冗余档位，仅在 `--r-xs (8px)` 与 `--r-well (14px)` 之间增设 **`--r-sm: 10px`**（`"sm": "10px"`）用于 `36–40px` 小书封/图标及 `14px` 凹槽内 `3–4px` 缩进的矩形液滴（`14 - 4 = 10px`），形成清晰的 `8 / 10 / 14 / 20 / 26 / 32px` 阶梯（小端 `+2/+4`，主结构严格 `+6/+6/+6`）。
   - 具体修改 `prototype/src/styles/tokens.css` L52–57：
     ```css
     --r-xs: 8px;
     --r-sm: 10px;
     --r-well: 14px;
     --r-plaque: 20px;
     --r-card: 26px;
     --r-sheet: 32px;
     --r-pill: 9999px;
     ```
   - 同步修改 `design/design-tokens.json` L236–243 增加 `"sm": "10px"`，并将 `agent.css` L197 `.focal-plaque` 收口引用 `var(--r-plaque)`（`20px`，对应 `32px` Sheet 内 `12px` 视觉同心留白，`20 - 6 = 14px` 匹配 `--r-well`）。若确认保留 `22px` 作为 L2 牌匾圆角，则应反向将 `--r-plaque` 统一改为 `22px` 并删除 `20px` 避免双轨并存，但在整体 `+6px` 数学对称性上推荐统一至 `20px`。

2. **同步修订 `design/design-system.md`（L7、L58–67）与 `design/design-tokens.json`（L254–258）**：
   - 在 `design-system.md` L7 与 L60–67 表格中补充 `--r-sm: 10px`（适用 `.seg-capsule__btn`、`.book-cover--xs`、`.specimen-app-icon` 等 `14px` 凹槽内缩进控件及微型圆角矩形），并将 L58 同心公式注释明确区分“容器标准缩进步长 `6px`（`32→26→20→14→8`）”与“凹槽微缩进 `4px`（`14→10`）”。
   - 在 `design-tokens.json` 的 `spacing` 对象中区分外层卡片内边距（`16px` / `18px`）与同心牌匾内边距（`12px`–`14px`），避免 `26px - 18px = 8px` 与 `--r-well: 14px` 的字面数学歧义。
- **设计师评估（部分采纳精修）**：Partially accepted and implemented within the strictly permitted file list without affecting layout geometry (0px shift across Real/Natural/Soft tiers): (1) Added `--r-sm: 10px` between `--r-xs: 8px` and `--r-well: 14px` in `tokens.css`, `design/design-tokens.json`, and `design/design-system.md`, preserving the clean +6px main structural progression (14/20/26/32px) without introducing an overlapping 22px token; (2) Clarified the concentric step math in `tokens.css`, `design/design-tokens.json` (`spacing.plaquePadding`, `concentricStep`, `wellInset`), and `design/design-system.md` (distinguishing the 6px container step from the 4px well micro-inset 14px->10px and outer card 18px padding). Unifying `.focal-plaque` (`agent.css` L197) and `.mini-player` (`navigation.css` L19) from `22px` to `var(--r-plaque)` was not applied because `agent.css` and `navigation.css` are outside this round's allowed edit list.
- **落地结果**：prototype/src/styles/tokens.css (L51-58: added --r-sm: 10px and refined concentric step comment); design/design-tokens.json (L236-262: added radius.sm='10px' and spacing.plaquePadding='14px', concentricStep='6px', wellInset='4px'); design/design-system.md (L7 & L54-70: documented --r-sm: 10px in radius ladder and distinguished 6px container step vs 4px well micro-inset). Out-of-scope edits to agent.css/navigation.css were intentionally withheld.

## 第 017 轮 · [间距与内边距] 底部双岛外边距、胶囊内边距与 Tab 图标文字间距像素核查
- **审查文件**：`prototype/src/components/Icons.tsx`, `prototype/src/components/BottomNavigation.tsx`, `prototype/src/styles/navigation.css`
- **独立审查发现（optimal）**：经逐行核查 prototype/src/styles/navigation.css（L202-272）、prototype/src/components/BottomNavigation.tsx（L351-379）、prototype/src/components/Icons.tsx（L42-86）及配套 tokens.css / base.css，底部双岛与 Tab 内部几何已达像素级严密对齐：
1. 双岛外边距与基准节律（navigation.css L203-212，tokens.css L42-49）：.dual-dock 采用 left/right: var(--page-px)（393/412 视口 18px、360 视口 15px），与 .mini-player--scheme-a 及页面内容左右严格对齐；bottom: var(--dock-bottom)（14px）与 .android-home-pill（base.css L525-532，bottom: 5px、height: 4px，上沿 9px）保持 5px 清晰呼吸间隙；height: var(--dock-h)（62px）与 .multifunc-orb（62px×62px）等高，gap: var(--dual-gap)（10px）与 --mini-player-gap（10px）形成统一的 10px 纵横节律。
2. 胶囊内边距与指示器同心精度（navigation.css L214-234，base.css L380-464）：.dual-dock__tabs 含 .lg-surface 的 1px 边框与 padding: 5px，62px 总高减去 2px 边框得 60px padding-box，再减去上下各 5px 内边距得 50px content-box；外圆角 R=31px 逐层递减（31 - 1 - 5 = 25px），与 50px 高 .dual-dock__indicator（var(--r-pill) -> 25px）严格同心。同时 .dual-dock__indicator 的 top/bottom/left: 5px 与 width: calc((100% - 10px) / 3) 基于 padding-box 精确贴合 repeat(3, 1fr) 网格列宽（393 视口单列 91px、360 视口单列 82px，均为整像素）与 50px 网格行高，切换 Real/Natural/Soft 三档玻璃时边框与尺寸 0px 偏移。
3. Tab 内部 Icon 与 Label 上下间距及垂直居中（navigation.css L236-272，Icons.tsx L42-86）：.dual-dock__tab（height: 100% 即 50px，button padding: 0）采用 flex-direction: column + justify-content: center + gap: 2px；.dual-dock__icon-wrap 锁定 20px×20px（snap(20) 整数 SVG + .crisp-svg display: block; transform: none），激活态仅改变 strokeWidth（1.75 -> 2.15）与 color；.dual-dock__label 固定 font-size: 11px; font-weight: var(--fw-semibold)（600）; line-height: 14px，刻意采用 14px 偶数行高而非 15px，使总堆叠高度 20 + 2 + 14 = 36px 在 50px 容器内形成上下各 7px 的整像素居中留白（叠加 SVG 20px 内边距约 1.7-2.5px 与 11/14px 字体半行距 1.75px，视觉上下边距约 8.7-9.5px vs 8.75px，图标与文字视觉间距约 5.5-7px）。
- **改进建议**：Already optimal — preserve current design
- **设计师评估（审定最优（保持克制））**：独立审查确认当前【底部双岛外边距、胶囊内边距与 Tab 图标文字间距像素核查】已处于最佳平衡状态，保持克制不做冗余改动以防过度设计。
- **落地结果**：Verified optimal — 保持当前高完成度实现

## 第 018 轮 · [间距与栅格] 书架三列网格列间距、行间距与封面下文字间距韵律校准
- **审查文件**：`prototype/src/components/BookshelfScreen.tsx`, `prototype/src/styles/bookshelf.css`, `prototype/src/data/mockData.ts`
- **独立审查发现（low）**：对 bookshelf.css、BookshelfScreen.tsx 与 mockData.ts 的书架三列网格间距与封面下文字韵律微距核查如下：
1. 三列轨道亚像素与横向 gap 精度问题（bookshelf.css:310-314）：.book-rack-grid 当前为 `grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 16px 13px;`。其中横向 `13px` 为奇数间距，在两个核心视口下均导致三列列宽出现 `.33px` 亚像素（393×852 下 `--page-px: 18px`，内容宽 `357px`，`(357 - 26) / 3 = 110.33px`；360×800 下 `base.css:963` 设 `--page-px: 15px`，内容宽 `330px`，`(330 - 26) / 3 = 101.33px`），使 `.book-cover--shelf`（`aspect-ratio: 3 / 4.12`）产生亚像素宽高舍入；同时 `360x800` 下 8 字长书名（mockData.ts:201 `提瓦特的黄昏手记`、mockData.ts:404 `沙丘：厄拉科斯`）贴近截断边缘。
2. 状态行行高偏离字阶阶梯与半行距亚像素（bookshelf.css:427-438）：.rack-item__meta 当前为 `margin: 2px 0 0; font-size: 11px; line-height: 16px;`，未对齐 tokens.css:23 定义的 `--fs-xs: 11px; --lh-xs: 15px;`（同文件 .hero-progress-pct 在 bookshelf.css:178-179 已使用 `11px / 15px`），导致上下各产生 `2.5px` 半行距而非整数 `2px`。
3. 纵向呼吸比例校准（bookshelf.css:313, 343, 419, 428-430）：封面到书名 `margin-bottom: 8px` 叠加 `.rack-item__title`（12px/16px）顶部 `2px` 半行距，光学净距为 `10px`（避开 `--cover-shadow` 底部接触阴影且保持紧致归属感，该值合理）；书名到状态行 `margin-top: 2px` 叠加标题底部 `2px` 与状态行顶部 `2.5px` 半行距，光学净距为 `6.5px`；而第一行状态行到第二行封面的光学净距为 `2.5px + 16px = 18.5px`（略偏紧，未能与 10px 形成整倍 2× 节奏）。
4. 其余检查项：BookshelfScreen.tsx:330-353 中 `.rack-item__cover-stage` / `.rack-item__badge-layer`（`aspect-ratio: 3 / 4.12`）与 `.section-header-row`（`margin-bottom: 13px` 叠加 `16/22` 底部 `3px` 半行距 = `16px` 整数净距）均对齐良好；选中态外光晕 `--cover-shadow-selected`（tokens.css:118）外扩 `3.5px`，改为 `12px` 列间距后相邻封面前后仍有 `8.5px` 净空且不触发三档玻璃布局偏移。
- **改进建议**：建议在 prototype/src/styles/bookshelf.css 中做两处零风险微距校准（完全保持 Real / Natural / Soft 三档 0px 布局一致）：
1. 第 313 行 `.book-rack-grid`：将 `gap: 16px 13px;` 调整为 `gap: 18px 12px;`。调整后 393×852 单列精确为 `(357 - 24) / 3 = 111px`、360×800 单列精确为 `(330 - 24) / 3 = 102px`（消除亚像素列宽并略微释放小屏横向空间），同时行间光学净距提升为 `2px + 18px = 20px`。
2. 第 430 行 `.rack-item__meta`：将 `line-height: 16px;` 统一为 `line-height: var(--lh-xs);`（即 `15px`），消除 `2.5px` 亚像素半行距；保留 `.rack-item__cover-stage` 的 `margin-bottom: 8px;` 与 `.rack-item__meta` 的 `margin: 2px 0 0;`，最终形成「书名→状态行 `6px` : 封面→书名 `10px` : 行间 `20px`」的整数像素三级呼吸阶梯。
- **设计师评估（采纳并落地）**：核实 bookshelf.css、tokens.css 与 base.css 后确认两条微距校准完全成立且不触及三档玻璃 0px 布局恒定与铁律红线：1) 将 .book-rack-grid 的 gap 由 16px 13px 调整为 18px 12px，使 393×852（内容宽 357px）与 360×800（内容宽 330px）双核心视口单列轨道宽精确落为 111px 与 102px 整数像素，消除 .33px 亚像素封面舍入并保留选中态外光晕 8.5px 横向净空；2) 将 .rack-item__meta 的 line-height 从 16px 对齐为 var(--lh-xs)（15px），消除 2.5px 半行距亚像素，配合既有的 8px 封面下距与 2px 标题下距，形成「书名→状态行 6px : 封面→书名 10px : 行间 20px」的整数像素三级纵向呼吸阶梯。
- **落地结果**：prototype/src/styles/bookshelf.css (.book-rack-grid:313 gap: 18px 12px; .rack-item__meta:430 line-height: var(--lh-xs))

## 第 019 轮 · [间距与分割线] Agent 焦点牌匾内边距、发丝分割线透明度与行高均衡
- **审查文件**：`prototype/src/components/AgentSheet.tsx`, `prototype/src/styles/agent.css`
- **独立审查发现（low）**：在 prototype/src/styles/agent.css 与 prototype/src/components/AgentSheet.tsx 中检查 .focal-plaque 垂直间距、发丝分割线透明度及 .hairline-row 首末行贴合度：
1. 发丝分割线透明度：.hairline-row (L325) 与 .focal-card__footer (L452) 均采用 var(--divider)（tokens.css L105/L158 定义浅色 rgba(17,22,32,0.075)、深色 rgba(255,255,255,0.085)），在 L2 .lg-plaque 三档玻璃（Real/Natural/Soft）下通透克制，无需改动。
2. 首末行边界贴合度与垂直间距不对称：.focal-plaque (L196-202) 已具备 padding: 14px 与 gap: 12px（360x800 下 L618-621 为 12px 与 9px），但 .hairline-row:first-child (L328-330) 与 :last-child (L332-335) 仍保留 padding-top: 3px / padding-bottom: 3px（360x800 下 L632-638 为 2px），导致：
   - book-search 卡片（AgentSheet.tsx L606-631，.hairline-list 为唯一子块）上下实际内边距变为 17px，大于左右 14px（360x800 下 14px vs 12px）；
   - voice-refine 卡片（L544-585）标题区到首行间距 15px，末行到底边 17px；
   - cast-plan 卡片（L364-485）末行到 .focal-card__footer 分割线（border-top）上方留白为 3px + 12px = 15px，大于分割线下方 padding-top: 12px（L451）；360x800 下同样存在分割线上方 2px + 9px = 11px 与下方 padding-top: 10px（L641）轻微失衡。
3. 行高整数像素对齐：.focal-card__title (L214, 15px/1.35=20.25px)、.focal-card__sub (L223, 12px/1.4=16.8px)、.hairline-row__title strong (L355, 13px/1.4=18.2px) 与 .hairline-row__desc (L378, 12px/1.4=16.8px) 使用了小数行高，未对齐 tokens.css L24-27 的整数阶梯（--lh-sm: 16px, --lh-base: 18px, --lh-lg: 21px）；且 .hairline-row__title 内 .inline-role-tag 高度为 18px (L366)，与 18.2px 行高存在 0.2px 亚像素偏差。
- **改进建议**：保持 --divider 透明度及三档玻璃 0px 布局偏移不变，在 prototype/src/styles/agent.css 做如下微调：
1. 归零首末行外溢留白以严格贴合 .focal-plaque 自身内边距与区块 gap：
   - L328-335：将 .hairline-row:first-child { padding-top: 3px; } 改为 padding-top: 0;；将 .hairline-row:last-child { border-bottom: none; padding-bottom: 3px; } 改为 padding-bottom: 0;。
   - L632-638（[data-viewport='360x800']）：同步将 .hairline-row:first-child / :last-child 的 2px 改为 0（或直接移除这两条冗余覆盖）。
   - L641（[data-viewport='360x800'] .agent-sheet .focal-card__footer）：将 padding-top: 10px 调整为 9px，与 L620 的 .focal-plaque gap: 9px 构成分割线上下 9px/9px 完全对称（常规视口下自然对齐 12px/12px）。
2. 行高对齐整数像素阶梯（tokens.css）：
   - L214 .focal-card__title：line-height: 1.35 -> line-height: var(--lh-lg);（21px）
   - L223 .focal-card__sub 与 L378 .hairline-row__desc：line-height: 1.4 -> line-height: var(--lh-sm);（16px）
   - L355 .hairline-row__title strong, .hairline-row__main > strong：line-height: 1.4 -> line-height: var(--lh-base);（18px，与 L366 .inline-role-tag 的 height: 18px 像素级齐平）
- **设计师评估（采纳并落地）**：经核查 prototype/src/styles/agent.css、tokens.css 与 AgentSheet.tsx，审查建议全部成立且有助于提升牌匾间距对称性与中文排版整数像素对齐：1) 保留 --divider（浅色 0.075 / 深色 0.085）克制透明度，不改三档玻璃几何（Real/Natural/Soft 仍保持 0px 布局恒定）；2) 归零 .hairline-row:first-child / :last-child 的外溢上下内边距，并在 [data-viewport='360x800'] 中显式保留 :first-child / :last-child 的 0 覆盖（避免被 L628 高优先级选择器 .agent-sheet .hairline-row { padding: 8px 0; } 回覆），同时将 360x800 下 .focal-card__footer 的 padding-top 从 10px 调为 9px，使常规视口分割线上下严格对齐 12px/12px、360x800 对齐 9px/9px，且 book-search 四周内边距严格保持 14px（360x800 下 12px）；3) 将 .focal-card__title、.focal-card__sub、.hairline-row__title strong / .hairline-row__main > strong、.hairline-row__desc 对齐 tokens.css 整数行高阶梯（--lh-lg: 21px、--lh-base: 18px、--lh-sm: 16px），消除小数亚像素偏差并与 18px 高的 .inline-role-tag 像素级齐平。
- **落地结果**：prototype/src/styles/agent.css: L214 (.focal-card__title line-height -> var(--lh-lg)), L223 (.focal-card__sub line-height -> var(--lh-sm)), L329/L334 (.hairline-row:first-child padding-top: 0 & :last-child padding-bottom: 0), L355 (.hairline-row__title strong, .hairline-row__main > strong line-height -> var(--lh-base)), L378 (.hairline-row__desc line-height -> var(--lh-sm)), L633/L637 ([data-viewport='360x800'] .agent-sheet .hairline-row:first-child/:last-child -> 0, preserving specificity override over L629 padding: 8px 0), L641 ([data-viewport='360x800'] .agent-sheet .focal-card__footer padding-top: 9px)

## 第 020 轮 · [间距与舞台比例] 全屏播放器顶栏、封面舞台、角色胶囊、台词与控制舱纵向间距比
- **审查文件**：`prototype/src/components/PlayerScreen.tsx`, `prototype/src/styles/player.css`, `prototype/src/App.tsx`, `prototype/src/styles/base.css`
- **独立审查发现（medium）**：在 360×800 / 393×852 / 412×915 三种视口高度下核算 `.player-screen`（`prototype/src/styles/player.css:5-89`）的纵向像素分配：扣除 `.android-status-bar`（`34px`，`base.css:473`）、`.player-pull-bar`（`6+4+9=19px`，`player.css:16-22`）、`.player-topbar`（`40px`，`player.css:32-41`）、`.player-console`（`360×800` 约 `172px`，`393×852` 与 `412×915` 约 `191px`，`player.css:218-225, 643-658`）及底部 `18px` 内边距后，`.player-center-stage` 可用净高分别为 `517px`（800）、`550px`（852）、`613px`（915）。而内部四组件（`.book-cover--lg` 高 `202.7/221.3/232.0px`，`base.css:698-700`；`.player-title-group` 单行标题 `48px` / 双行 `75px`，`player.css:109-130`；`.speaker-capsule` `34px`，`player.css:134`；`.player-dialogue-quote` `44px`，`player.css:200-202`）合计仅 `328.7 / 347.3 / 358.0px`。当前 `.player-center-stage` 设置 `gap: clamp(9px, 1.5cqh, 15px)`（`player.css:70`）并依赖首尾 `margin-top/bottom: auto`（`player.css:83-89`），存在两处明确比例瑕疵：1) `1.5cqh` 在 800/852/915 下仅计算为 `12.0px / 12.78px / 13.73px`（上下限 `9px/15px` 从未触达），视口高度增加 `96px` 时组内间距仅增长 `1.7px`，其余富余空间全部被首尾 `auto` 均分吸收，导致顶部（topbar 至封面）与底部（台词至控制舱）各出现高达 `76.1px`（800）、`82.2px`（852）、`106.9px`（915）的对称大留白，外留白与内间距比高达 `6.3:1 ~ 7.8:1`，视觉上四元素在屏幕中央过度紧抱、上下悬空；2) `.book-cover--lg` 底部带有 `0 24px 48px -12px` 投影（`base.css:702`），而 `.player-title-group` 与封面之间仅有 `12~13.7px`，书名紧贴压入封面阴影边缘，且“封面→书名”与“书名→角色胶囊→台词”使用完全相同的窄间距，缺乏主视觉与信息区之间的呼吸层次。
- **改进建议**：在 `prototype/src/styles/player.css` 中对 `.player-center-stage` 与 `.player-title-group` 做纯比例微调（不改动任何玻璃层级与三档布局尺寸）：
1. 将 `.player-center-stage`（`player.css:64-73`）的 `gap` 从 `clamp(9px, 1.5cqh, 15px)` 调整为 `gap: clamp(14px, 2.4cqh, 22px)`（在 800/852/915 下分别为 `19.2px / 20.4px / 22.0px`），并增加轻度下沉配重的安全内边距 `padding: clamp(4px, 0.8cqh, 8px) 0 clamp(14px, 2.6cqh, 26px);`，将外留白/内间距比收敛至均衡的 `~2.8:1 ~ 3.8:1`，同时保持封面视觉重心微微上提、台词与控制舱留白略高于顶栏留白（852 下顶距 `~60.8px`、底距 `~76.2px`；915 下顶距 `~83.9px`、底距 `~100.4px`）。
2. 为 `.player-title-group`（`player.css:103-107`）增加 `margin-top: clamp(2px, 0.5cqh, 5px);`（约 `4px ~ 4.6px`），使“封面→书名”总间距达到 `23.2px / 24.7px / 26.6px`，恰当避开 `.book-cover--lg` 的底部投影落区并与下方 `19~22px` 的胶囊/台词节奏形成主次区分；经核算即便在 `360×800` 遇到双行长书名（`+27px`）时上下仍保留 `42.7px / 57.1px` 余量，零溢出风险。
- **设计师评估（采纳并落地）**：经独立核算 `.device-screen`（`container-type: size`）下 360×800 / 393×852 / 412×915 三档视口高度，原 `.player-center-stage` 的 `gap: clamp(9px, 1.5cqh, 15px)` 仅展开为 12.0~13.7px，导致组内四元素过紧抱团、首尾 `auto` 留白高达 76~107px（外留白/内间距比失衡至 6.3:1~7.8:1），且书名紧贴 `.book-cover--lg` 底部投影边缘。采纳建议对 `.player-center-stage`（`padding: clamp(4px, 0.8cqh, 8px) 0 clamp(14px, 2.6cqh, 26px); gap: clamp(14px, 2.4cqh, 22px);`）与 `.player-title-group`（`margin-top: clamp(2px, 0.5cqh, 5px);`）做纯比例微调：收敛外留白与组内间距比、在封面投影区与信息区之间建立主次呼吸层次，并使视觉重心微微上提；即便在 360×800 遇双行标题也仍留有充足上下余量，零溢出且不触及任何玻璃层级、三档 0px 布局恒定或 TS 逻辑。
- **落地结果**：prototype/src/styles/player.css (.player-center-stage L64-74, .player-title-group L104-109)

## 第 021 轮 · [微组件令牌统一] 为全站小关闭钮、小圆形工具钮与胶囊徽标建立统一光学令牌
- **审查文件**：`prototype/src/styles/tokens.css`, `prototype/src/components/LiquidGlassDefs.tsx`, `design/design-tokens.json`, `design/design-system.md`, `design/navigation-comparison.md`, `design/information-architecture.md`
- **独立审查发现（medium）**：经逐行核查负责范围内的 `prototype/src/styles/tokens.css`、`prototype/src/components/LiquidGlassDefs.tsx`、`design/design-tokens.json`、`design/design-system.md`、`design/navigation-comparison.md` 与 `design/information-architecture.md`（并对照各容器样式中的实际消费情况），发现当前系统已完备定义了 L1 容器的 `--lg-press-scale`（`0.96 / 0.975 / 0.985`，`tokens.css` L211/251/284）与 SVG 折射滤镜（`LiquidGlassDefs.tsx` L19–76 保持纯粹无色光学解耦，两份导航/IA 基线文档亦严守四条铁律），但在**微组件（小关闭钮、小圆形工具钮、胶囊徽标）光学交互令牌层存在真实缺失**：

1. **`tokens.css` 缺少微按钮按压缩放与悬浮反馈透明度令牌**：
   - `tokens.css` `:root`（L60–68 `/* Motion */`）仅定义缓动与时长，未提供 `--press-micro: 0.94` 及悬浮反馈透明度/微底色令牌（如 `--hover-opacity-micro`、`--micro-hover-bg`、`--micro-active-bg`）。
   - 受此缺失影响，全站小关闭钮与小圆形工具钮被迫各自硬编码：`base.css` `.ghost-icon-btn:active`（L922）、`navigation.css` `.mini-player__fold-btn:active`（L180）、`agent.css` `.agent-ctx-clear:active`（L124）与 `.circle-utility-btn:active`（L417）、`player.css` `.transport-icon-btn:active`（L335）均写死 `scale(0.92)`（过深抖动），而 `navigation.css` `.orb-well-action:active`（L498）为 `0.96`、`player.css` `.console-action-pill:active`（L392）为 `0.97`、`bookshelf.css` `.hero-recovery-well__close`（L268–278）与 `agent.css` `.unified-input-pill__mic` / `.unified-input-pill__send`（L563–601）甚至完全缺少 `:active` 与 `:hover` 反馈。

2. **悬浮反馈不透明度/底色跨容器割裂**：
   - `navigation.css` `.orb-well-action:hover`（L494）硬编码 `opacity: 0.94`，而 `.ghost-icon-btn:hover`（`base.css` L926）、`.mini-player__fold-btn:hover`（`navigation.css` L176）、`.agent-ctx-clear:hover`（`agent.css` L119）直接复用 `background: var(--well-bg)`。当关闭钮或工具钮嵌套在 L3 `.lg-well` 内部时（如 `.hero-recovery-well__close` 或 `.orb-audio-well` 内控件），复用 `--well-bg` 会与底槽自身背景同色消融，无法形成有效悬浮层次；且 `circle-utility-btn`、`transport-icon-btn` 缺少统一的悬浮态。

3. **胶囊徽标光学令牌未收口且文档/JSON 未同步**：
   - 全站胶囊徽标（`base.css` `.subtle-pill` L929、`.specimen-badge` L610、`navigation.css` `.orb-audio-well__status-pill` L423、`player.css` `.lock-toggle-pill` L506 / `.retry-action-pill` L538、`agent.css` `.pill-select-btn` L432）缺少统一的浅/深色柔和底色与微边框光学令牌。
   - `design/design-tokens.json`（`motion` L310–322、`color.light/dark` L26–83、`accessibility` L363–399）与 `design/design-system.md`（L23、L62–71）均尚未收录微组件交互与徽标光学令牌。

注：`LiquidGlassDefs.tsx`、`design/navigation-comparison.md` 与 `design/information-architecture.md` 结构清晰且与四条铁律完全一致，无需改动。
- **改进建议**：保持 0px 布局与尺寸不变（三档 Liquid Glass、三级同心容器、纯晶多功能球与纯净阅读正文均零变更），在目标文件执行以下精确令牌统一：

1. **`prototype/src/styles/tokens.css`**：
   - 在 `:root` 的 `/* Motion */` 区块（L60–68 后）新增微交互与微徽标几何/光学令牌：
     ```css
     --press-micro: 0.94;
     --hover-opacity-micro: 0.88;
     --hover-opacity-cta: 0.92;
     --micro-badge-h: 22px;
     --micro-badge-px: 8px;
     ```
   - 在 `[data-mode='light']`（L131 后）与 `[data-mode='dark']`（L184 后）分别补充微按钮悬浮/按压底色及胶囊徽标光学令牌：
     - Light：`--micro-hover-bg: rgba(15, 24, 42, 0.065);`、`--micro-active-bg: rgba(15, 24, 42, 0.11);`、`--micro-badge-bg: rgba(15, 24, 42, 0.055);`、`--micro-badge-border: rgba(15, 24, 42, 0.08);`
     - Dark：`--micro-hover-bg: rgba(255, 255, 255, 0.09);`、`--micro-active-bg: rgba(255, 255, 255, 0.15);`、`--micro-badge-bg: rgba(255, 255, 255, 0.085);`、`--micro-badge-border: rgba(255, 255, 255, 0.12);`
   - 在 `@media (prefers-contrast: more)`（L372–388）与 `@media (forced-colors: active)`（L402–410）补充零偏移回退覆写：
     - `prefers-contrast: more` 下同步加深 `--micro-badge-border`（Light `rgba(17, 22, 32, 0.28)` / Dark `rgba(255, 255, 255, 0.32)`）并将 `--hover-opacity-micro` 提升至 `0.94`；
     - `forced-colors: active` 下将 `--micro-hover-bg: Highlight`、`--micro-badge-bg: ButtonFace`、`--micro-badge-border: CanvasText`。
   - （供后续消费层统一接入：全站 `.ghost-icon-btn`、`.hero-recovery-well__close`、`.mini-player__fold-btn`、`.agent-ctx-clear`、`.circle-utility-btn`、`.transport-icon-btn`、`.unified-input-pill__mic` 等小关闭钮与小圆形工具钮统一消费 `transform: scale(var(--press-micro))`、`background: var(--micro-hover-bg)` 与 `opacity: var(--hover-opacity-micro)`；实色胶囊按钮统一消费 `opacity: var(--hover-opacity-cta)` 与 `transform: scale(var(--press-micro))`。）

2. **`design/design-tokens.json`**：
   - 在 `motion`（L310–322）新增 `"pressMicro": 0.94`、`"hoverOpacityMicro": 0.88`、`"hoverOpacityCta": 0.92`；
   - 在 `color.light` / `color.dark` 及 `accessibility.moreContrast` / `forcedColors` 中镜像同步 `microHoverBg`、`microActiveBg`、`microBadgeBg`、`microBadgeBorder`，确保 JSON 令牌与 `tokens.css` 1:1 映射。

3. **`design/design-system.md`**：
   - 在第 1 节与第 2.1 节末尾补充「微组件统一光学令牌」说明（小关闭钮、小圆形工具钮统一按压缩放 `--press-micro: 0.94`、悬浮反馈透明度 `--hover-opacity-micro: 0.88` / `--micro-hover-bg` 及胶囊徽标 `--micro-badge-bg` / `--micro-badge-border`），明确与 L1 大容器 `--lg-press-scale`（`0.96–0.985`）的层级区分。

4. **`prototype/src/components/LiquidGlassDefs.tsx`、`design/navigation-comparison.md`、`design/information-architecture.md`**：
   - 保持当前最优实现，不做修改。
- **设计师评估（采纳并落地）**：经逐行核查确认：当前全站已具备完整的 L1 容器 --lg-press-scale（0.96/0.975/0.985）与 SVG 无色折射滤镜，但微组件（小关闭钮、小圆形工具钮与胶囊徽标）确实缺乏统一光学交互令牌，导致下游样式各自硬编码 scale(0.92/0.96/0.97) 并直接复用 --well-bg（嵌套在 L3 .lg-well 内时会同色消融）。本次在严格限定的可编辑文件内完成零布局偏移的微组件光学令牌收口：在 tokens.css 补充 --press-micro (0.94)、--hover-opacity-micro (0.88)、--hover-opacity-cta (0.92)、--micro-badge-h (22px)、--micro-badge-px (8px)，以及浅/深色 --micro-hover-bg、--micro-active-bg、--micro-badge-bg、--micro-badge-border 和 prefers-contrast: more / forced-colors: active 无障碍覆写；在 design-tokens.json 与 design-system.md 实现 1:1 镜像与层级区分说明；LiquidGlassDefs.tsx、navigation-comparison.md 与 information-architecture.md 保持现状最优未改。100% 保持三档 0px 布局恒定、纯晶功能球与三级同心光学体系不变。
- **落地结果**：prototype/src/styles/tokens.css (:root L68-72, [data-mode='light'] L138-142, [data-mode='dark'] L197-201, @media (prefers-contrast: more) L389-411, @media (forced-colors: active) L432-435); design/design-tokens.json (color.light/dark L54-57/87-90, motion L330-332, accessibility.moreContrast/forcedColors L375-414); design/design-system.md (第1节 L25, 第2.1节 L74, 第2.2节 L81-82)

## 第 022 轮 · [跨容器小按钮统一] 迷你播放条播停钮/收起钮与快捷菜单内小按钮尺寸圆角统一
- **审查文件**：`prototype/src/components/Icons.tsx`, `prototype/src/components/BottomNavigation.tsx`, `prototype/src/styles/navigation.css`
- **独立审查发现（medium）**：经逐行核查 BottomNavigation.tsx、navigation.css 与 Icons.tsx，跨容器小按钮在按压反馈、圆角阶梯及 L3 光学层级上存在 3 处真实微瑕疵：
1. 【播停钮缺少按压反馈与阴影】（核心问题）`navigation.css` L139-151 的 `.mini-player__play-btn`（同时复用于迷你播放条 `BottomNavigation.tsx` L323 与快捷菜单 `.orb-audio-well__top` L184）尺寸为 `34px × 34px`、`border-radius: 50%`，但完全缺失 `transition`、`:hover` 与 `:active` 按压缩放；同排相邻的 `.mini-player__fold-btn`（L166, L179-181）与 `.orb-menu` 关闭钮 `.ghost-icon-btn--xs`（`base.css` L907, L921-923）均有 `transition: background 150ms ease, transform 140ms var(--ease-snappy)` 与 `:active { transform: scale(0.92); }`，`.orb-well-action`（L484, L497-499）也有 `:active { transform: scale(0.96); }`。此外 `.mini-player__play-btn` 使用 `--ink-cta` 实色胶囊底却未携带 `box-shadow: var(--ink-cta-shadow)`（与 `.orb-well-action--primary` L490、`.btn-ink`、`base.css` L856 不一致）。
2. 【微圆角与次级按钮跨容器口径差异】`.orb-menu` 外框为 `border-radius: 24px; padding: 12px`（L371-372），其内 `.orb-audio-well` 正确使用同心内圆角 `12px`（L411），`.orb-well-action` 使用 `--r-xs` `8px`（L473），但 `.orb-menu__item`（L510）使用了非 token 的 `border-radius: 11px`（既非同心 `12px` 也非 `--r-sm: 10px`）。同时，同为次级圆形幽灵图标钮，`.mini-player__fold-btn` 为 `28px × 28px`（L159-160，`ChevronDownIcon size={16}`），而 `.orb-menu` 关闭钮 `.ghost-icon-btn--xs` 为 `26px × 26px`（`base.css` L910-912，`CloseIcon size={14}`）。
3. 【快捷菜单次按钮 L3 凹槽套凹槽】`BottomNavigation.tsx` L207 的「全屏播放器」按钮 `.orb-well-action` 赋予了 `lg-well`，直接嵌套在父容器 `.orb-audio-well.lg-well`（L166）之内，形成 L3 凹槽嵌套凹槽（展开态时左侧「收起听书浮条」为凸起 `.lg-droplet`，右侧「全屏播放器」反呈下凹 `.lg-well`）。
（`Icons.tsx` 中 `PlayIcon`/`PauseIcon`/`ChevronDownIcon`/`CloseIcon` 均已 `snap(size)` + `opticalStroke(s)` + `.crisp-svg`，`.icon-play` 在 `navigation.css` L153-155 有 `translate3d(1px, 0, 0)` 视觉居中补偿，图标锐度与对齐良好。）
- **改进建议**：建议执行以下局部精准微调（零布局偏移，不破坏三档 Liquid Glass 与现有排版）：
1. 在 `navigation.css` `.mini-player__play-btn`（L139-151）补齐按压与悬浮反馈及主墨水阴影：
   - 增加 `box-shadow: var(--ink-cta-shadow);` 与 `transition: transform 140ms var(--ease-snappy), opacity 150ms ease;`
   - 新增 `.mini-player__play-btn:hover { opacity: 0.92; }` 与 `.mini-player__play-btn:active { transform: scale(0.92); }`（与同容器 `.mini-player__fold-btn`、`.ghost-icon-btn--xs` 保持一致的 `0.92` 按压回弹手势）。
2. 统一 `.orb-menu` 内小按钮圆角与 L3 层级：
   - 将 `navigation.css` L510 `.orb-menu__item` 的 `border-radius: 11px;` 调整为 `border-radius: 12px;`（严格满足外框 `24px - 12px` 同心圆角；或使用 `--r-sm: 10px` 与 `.seg-capsule__btn` 对齐，推荐同心 `12px`）。
   - 将 `BottomNavigation.tsx` L207 「全屏播放器」按钮由 `className="orb-well-action lg-well"` 改为 `className="orb-well-action lg-droplet"`（避免 `.lg-well` 内再套 `.lg-well`，与收起态的 `.orb-well-action--primary` 及展开态的「收起听书浮条」`.lg-droplet` 保持同层 L3 凸起操作钮统一性）。
3. （可选对齐）若希望迷你播放条收起钮与 `.orb-menu` 关闭钮保持完全一致的像素框体，可将 `.mini-player__fold-btn`（`navigation.css` L159-160）微调为 `26px × 26px`、`::after { inset: -7px; }` 并配 `<ChevronDownIcon size={15} />`，或保留 `28px`/`26px` 各自 6px 内边距，优先确保第 1、2 项落地。
- **设计师评估（采纳并落地）**：独立核查确认审查意见中的 3 项核心微瑕疵均属实且可在零布局偏移与严格同心光学约束下精准修复：1) 为复用于迷你播放条与快捷菜单的 .mini-player__play-btn 补齐 box-shadow: var(--ink-cta-shadow) 与 transition / :hover (opacity: 0.92) / :active (scale(0.92))，与同排 .mini-player__fold-btn、.ghost-icon-btn--xs 及 .orb-well-action--primary、.btn-ink 保持一致的墨水阴影与按压手势；2) 将 .orb-menu__item 圆角由非同心 11px 调整为 12px，严格匹配外框 .orb-menu（24px 圆角 - 12px 内边距）及同级 .orb-audio-well（12px）；3) 将 BottomNavigation.tsx L207「全屏播放器」按钮由 lg-well 改为 lg-droplet，消除 .orb-audio-well.lg-well 内的 L3 凹槽嵌套，使两个快捷操作按钮在 L3 层级保持凸起统一。对于第 3 项可选对齐，保留 .mini-player__fold-btn 28px × 28px（配 16px 图标即 6px 视觉内边距，与 .ghost-icon-btn--xs 26px 配 14px 图标同为 6px 内边距，且热区同为 40px × 40px），避免 2px 布局尺寸变动并维持迷你播放条既有视觉比例。
- **落地结果**：prototype/src/styles/navigation.css (.mini-player__play-btn L139-161, .orb-menu__item L520); prototype/src/components/BottomNavigation.tsx (.orb-well-action L207)

## 第 023 轮 · [跨容器小按钮统一] 书架续跑槽关闭钮、顶栏透彩胶囊与书封耳机小标交互统一
- **审查文件**：`prototype/src/components/BookshelfScreen.tsx`, `prototype/src/styles/bookshelf.css`, `prototype/src/data/mockData.ts`
- **独立审查发现（medium）**：对照 base.css / navigation.css / agent.css / player.css 的跨容器小按钮规范，逐项审查 BookshelfScreen.tsx 与 bookshelf.css 的三处目标控件：

1. `.hero-recovery-well__close`（BookshelfScreen.tsx:288-295，bookshelf.css:268-284）：
   - 交互态缺失：全站同级圆形小按钮（base.css:898-927 `.ghost-icon-btn` / `--xs`、navigation.css:157-181 `.mini-player__fold-btn`、agent.css:98-125 `.agent-ctx-clear`）均统一配置了 `transition`、`:hover { background: var(--well-bg); color: var(--text-primary); }` 与 `:active { transform: scale(0.92); }`，而 `.hero-recovery-well__close` 完全缺少 `transition`、`:hover` 与 `:active` 态，按压/悬停零反馈。
   - 热区微重叠：`.hero-recovery-well`（bookshelf.css:224）仅设 `gap: 6px`，而 `.hero-recovery-well__close::after`（bookshelf.css:280-284）设 `inset: -8px`，向左侧多侵占 2px 落在 `.hero-recovery-well__cta`（「继续 >」）右缘；同时相邻 `.hero-recovery-well__main`（bookshelf.css:227-234）未设 `min-height: 24px` 或上下热区延展，点击高度仅随 16px 行高（对比 navigation.css:71 `.mini-player__main` 使用 `align-self: stretch` 铺满容器）。

2. `.header-pill`（BookshelfScreen.tsx:68-75 / 112-119 / 181-190，bookshelf.css:39-53）：
   - 热区不足 40px：`.header-pill` 视觉高度为 `34px`，`.screen-header`（bookshelf.css:27）为 `min-height: 46px`（上下各有 6px 冗余空间）。站内其它 <40px 胶囊钮均扩出了热区（如 bookshelf.css:200 `.hero-cta-row .btn-ink::after` 扩至 44px、player.css:585 `.btn-ink--sm::after` 扩至 42px、agent.css:548 `.suggestion-pill::after` 扩至 39px），但 `.header-pill` 挂有 `.lg-surface`，其 `::before`/`::after` 已被光学折射层与水波焦散层占用（base.css:392-432），无法直接用 `::after` 扩热区；且缺少 `:hover` 态，仅依赖 `button.lg-surface:active`（base.css:440）。
   - Token 与对齐：三处 Tab（发现/听书/书架）统一使用 `16px` 图标 + `12px` 文案 + `gap: 6px` + `padding: 0 13px`，视觉居中对齐良好；仅 `bookshelf.css:49` 使用字面量 `font-weight: 600` 而非 `var(--fw-semibold)`。

3. `.rack-item__audio-badge` 与 `.rack-item__audio-hit`（BookshelfScreen.tsx:336-353，bookshelf.css:358-415）：
   - 热区略低于 40px 基线：`.rack-item__audio-hit`（bookshelf.css:368-379）为 `36px × 36px`（`right: 3px; bottom: 3px`），比全站圆形小按钮 40px 基线（`.mini-player__fold-btn` 40px、`.ghost-icon-btn--xs` 40px、`.player-glass-icon-btn` 40px）小 4px。
   - 视觉对齐与光学层：内嵌 `28px × 28px` 的 `.rack-item__audio-badge`（bookshelf.css:390-414）在封面右下角 `11px` 圆角内保持 7px 边距，`:active` 统一使用 `scale(var(--lg-press-scale))`，`focus-visible` 准确落于 badge 外圈，`::before`/`::after` 对 Real/Natural/Soft 及深浅色模式做了适配且三档切换 0px 偏移；仅缺桌面悬停微反馈。
- **改进建议**：保持三档 Liquid Glass（Real/Natural/Soft）与既有布局尺寸 0px 偏移的前提下，做如下精确微调：

1. 统一 `.hero-recovery-well__close` 交互态与热区边界（`prototype/src/styles/bookshelf.css`）：
   - 在 `.hero-recovery-well__close`（L268-278）补充与 `.agent-ctx-clear` / `.mini-player__fold-btn` 一致的过渡与状态：
     `transition: color 150ms ease, background 150ms ease, transform 140ms var(--ease-snappy);`
     新增 `.hero-recovery-well__close:hover { color: var(--text-primary); background: var(--well-bg); }` 与 `.hero-recovery-well__close:active { transform: scale(0.92); }`。
   - 将 `.hero-recovery-well__close::after`（L280-284）改为 `inset: -8px -8px -8px -5px;`（37px × 40px），消除向左侧 `.hero-recovery-well__cta` 侵占的 2px 重叠；同时给 `.hero-recovery-well__main`（L227-234）补充 `min-height: 24px;`（或 `margin: -7px 0 -7px -11px; padding: 7px 0 7px 11px;`）使左半主按钮纵向热区覆盖整条续跑槽而布局尺寸不变。

2. 扩展 `.header-pill` 纵向点击热区而不破坏 `.lg-surface::after` 焦散层（`BookshelfScreen.tsx` & `bookshelf.css`）：
   - 参照 `.rack-item__audio-hit > .rack-item__audio-badge` 的外层热区包装模式：在 `BookshelfScreen.tsx`（L68-75, L112-119, L181-190）将 `<button className="header-pill lg-surface">` 调整为 `<button type="button" className="header-pill-hit" ...><span className="header-pill lg-surface">...</span></button>`（或为 `.header-pill` 补 `font-weight: var(--fw-semibold);`）。
   - 在 `bookshelf.css` 新增 `.header-pill-hit`（`display: inline-flex; align-items: center; padding: 5px 0; margin: -5px 0; flex-shrink: 0;` -> 44px 纵向热区、0px 视觉与布局位移），把 `:focus-visible` 环委托至 `.header-pill`（`outline: none` on hit wrapper, `outline: 2px solid var(--focus-ring-color); outline-offset: 2px;` on `.header-pill`），补齐 `.header-pill-hit:active .header-pill { transform: scale(var(--lg-press-scale)); }`，并在 `@media (hover: hover)` 下为 `.header-pill-hit:hover .header-pill` 增加轻量边界提亮（如 `filter: brightness(1.02)` 或增强外阴影层次，不改动宽高与边框像素）。

3. 将 `.rack-item__audio-hit` 扩至 40px 基线同时保持 badge 位置 0px 偏移（`prototype/src/styles/bookshelf.css` L368-379）：
   - 将 `.rack-item__audio-hit` 从 `right: 3px; bottom: 3px; width: 36px; height: 36px;` 调整为 `right: 1px; bottom: 1px; width: 40px; height: 40px;`（`1 + (40 - 28)/2 = 7px`，`28px` 耳机徽标视觉坐标完全不变，触控热区达到跨容器统一的 `40px × 40px`），并在 `@media (hover: hover)` 补充 `.rack-item__audio-hit:hover .rack-item__audio-badge { transform: scale(1.04); }`。
- **设计师评估（采纳并落地）**：经对照 base.css、navigation.css 与 agent.css 核验，三项跨容器小按钮统一建议均能实质提升触控热区、悬停/按压微反馈及焦点环一致性，且严格保持三档 Liquid Glass（Real/Natural/Soft）与既有布局尺寸 0px 偏移：
1. 续跑槽关闭钮与主区域（bookshelf.css）：为 `.hero-recovery-well__close` 补齐与 `.agent-ctx-clear` / `.mini-player__fold-btn` 一致的 `transition`、`:hover` 与 `:active { transform: scale(0.92); }`；将 `::after` 改为 `inset: -8px -8px -8px -5px;` 消除左侧 2px 侵占，并为 `.hero-recovery-well__main` 扩展纵向内边距热区（`min-height: 38px; margin: -7px 0 -7px -11px; padding: 7px 0 7px 11px;`）覆盖整条续跑槽。
2. 顶栏透彩胶囊（BookshelfScreen.tsx & bookshelf.css）：在发现/听书/书架三处顶栏胶囊外层采用 `.header-pill-hit` 包装 `<span className="header-pill lg-surface">`，在保留 `.lg-surface::before/::after` 光学折射与焦散层的前提下将纵向热区扩至 44px（`padding: 5px 0; margin: -5px 0;`），将 `font-weight` 统一为 `var(--fw-semibold)`，委托 `:focus-visible` 环至 `.header-pill`，补回 `.header-pill-hit:active .header-pill` 缩放并在 `@media (hover: hover)` 下通过 `box-shadow` 提亮外缘（避免在 `.lg-surface` 上使用 `filter` 影响 `::before` 的 `backdrop-filter`）。
3. 书封耳机小标（bookshelf.css）：将 `.rack-item__audio-hit` 由 `right: 3px; bottom: 3px; width: 36px; height: 36px;` 调整为 `right: 1px; bottom: 1px; width: 40px; height: 40px;`，使 28px 徽标视觉坐标保持 7px 边距不变的同时满足 40px 跨容器圆形小按钮基线，并在 `@media (hover: hover)` 下补充早于 `:active` 的 `.rack-item__audio-badge` 悬停微放反馈。
- **落地结果**：prototype/src/components/BookshelfScreen.tsx (lines 68-77, 114-123, 185-196: .header-pill-hit wrapper around .header-pill.lg-surface); prototype/src/styles/bookshelf.css (lines 39-80: .header-pill-hit / .header-pill token & hover/active/focus-visible; lines 254-265 & 299-325: .hero-recovery-well__main & .hero-recovery-well__close; lines 409-449: .rack-item__audio-hit & .rack-item__audio-badge)

## 第 024 轮 · [跨容器小按钮统一] Agent 面板试听圆钮、锁定圆钮、选用胶囊与上下文清除钮统一
- **审查文件**：`prototype/src/components/AgentSheet.tsx`, `prototype/src/styles/agent.css`
- **独立审查发现（medium）**：经核查 AgentSheet.tsx、agent.css 及跨容器复用方 PlayerScreen.tsx，三类小按钮在图标字号（均统一为 14px：`CloseIcon size={14}`、`VolumeIcon size={14}`、`LockIcon/UnlockIcon size={14}`、紧凑 `WaveBars` 14×10px）与基础激活色彩语言上整体协调，但存在以下真实微瑕疵：
1. `.pill-select-btn`（`agent.css` L432-448）与同组 `.circle-utility-btn`（`agent.css` L393-430）及 `.agent-ctx-clear`（`agent.css` L98-125）在结构与触控规范上不统一：
   - 缺少 `position: relative` 与 `::after` 触控热区扩展：`.circle-utility-btn` 为 `34×34px` 且通过 `::after { inset: -5px -4px }` 扩至 `42×44px`，`.agent-ctx-clear` 为 `22×22px` 且通过 `::after { inset: -9px -7px }` 扩至 `36×40px`；而 `.pill-select-btn` 仅 `height: 28px` 却无任何 `::after` 热区扩展，纵向可点区只有 `28px`。
   - 缺少 `display: inline-flex; align-items: center; justify-content: center; white-space: nowrap; flex-shrink: 0;`（依赖原生 `<button>` 基线居中，中文在 `height: 28px; line-height: 1` 下不同字体易出现 0.5-1px 垂直偏心）。
   - 缺少过渡与按压反馈：`.circle-utility-btn` 与 `.agent-ctx-clear` 均配有 `color/background/transform` 过渡和 `:active { transform: scale(0.92); }`，`.pill-select-btn` 仅继承 `.lg-well` 的 `background/box-shadow` 过渡且完全没有 `:active` 缩放反馈。
2. `AgentSheet.tsx` L573-579 中 `.pill-select-btn` 跨容器状态语义与 `PlayerScreen.tsx` L565-576 不一致：`PlayerScreen.tsx` 带有 `aria-pressed={isCurrent}` 及 `if (!isCurrent)` 守卫，而 `AgentSheet.tsx` L573-579 遗漏 `aria-pressed={isCurrent}` 且点击已选中的「当前」胶囊仍会调用 `onSwapCharacterVoice`，导致 `App.tsx` L189 重复弹出切换成功 toast。
3. `.circle-utility-btn.is-active` / `.is-locked`（`agent.css` L420-430）虽然在 L405 声明了 `box-shadow var(--dur-fast) ease` 过渡且置 `border-color: transparent`，但未像 `.pill-select-btn.is-selected`（L447）那样清除 `box-shadow: none`，致使 `.lg-well` 的深色内凹阴影（尤其深色模式下 `inset 0 1.5px 4px rgba(2, 5, 12, 0.34)`）仍叠加在 `--accent-soft` / `--sem-success-bg` 激活态上，边缘略显发灰。
4. `.agent-ctx-clear`（`agent.css` L98-125）`22×22px` 置于 `30px` 高 `.agent-ctx-capsule` 内（上下内距 `3px`），`margin-right: -5px` 使右侧内距为 `6px`，整体可用；若微调为 `margin-right: -7px` 可与上下 `3px` 同心内边距更接近（右侧 `4px`）。
- **改进建议**：1. 在 `prototype/src/styles/agent.css` 中补全 `.pill-select-btn`（L432-440）与 `.circle-utility-btn`（L420-430）的跨容器一致性（0px 视觉尺寸偏移，严格保留 L3 `.lg-well` 与三档透彩几何不变）：
   - `.pill-select-btn` 增加 `position: relative; display: inline-flex; align-items: center; justify-content: center; white-space: nowrap; flex-shrink: 0;` 及 `transition: background var(--dur-fast) ease, border-color var(--dur-fast) ease, box-shadow var(--dur-fast) ease, color var(--dur-fast) ease, transform var(--dur-fast) var(--ease-snappy);`；
   - 新增 `.pill-select-btn::after { content: ''; position: absolute; inset: -7px -3px; }`（将热区扩至约 42px 高，且 `4px + 3px = 7px < 10px` 安全不侵入 `.hairline-row__controls` 间距）；
   - 新增 `.pill-select-btn:active { transform: scale(0.95); }`；
   - `.circle-utility-btn.is-active` 与 `.circle-utility-btn.is-locked` 补充 `box-shadow: none;`，使激活语义染色纯净并兑现 L405 的 `box-shadow` 过渡。
2. 在 `prototype/src/components/AgentSheet.tsx` L573-579 对齐 `PlayerScreen.tsx` L565-576：为 `.pill-select-btn` 补充 `aria-pressed={isCurrent}`，并在 `onClick` 中增加 `if (!isCurrent)` 守卫，避免重复触发声线切换与冗余 toast。
- **设计师评估（采纳并落地）**：采纳并落地跨容器小按钮统一微调（0px 视觉尺寸与三档透彩几何零变动）：1) 在 agent.css 中为 .circle-utility-btn.is-active 与 .is-locked 补齐 box-shadow: none，清除 .lg-well 深色内凹阴影对激活语义染色（--accent-soft / --sem-success-bg）的叠加，同时兑现已有的 box-shadow 过渡；2) 为 .pill-select-btn 补充 position: relative、inline-flex 垂直/水平居中、white-space: nowrap、flex-shrink: 0、五属性过渡、::after { inset: -7px -3px } 触控热区扩展（纵向扩至 42px，且与 .circle-utility-btn::after 的 -4px 在 10px 间距中留有 3px 安全间隔）以及 :active { transform: scale(0.95); }；3) 在 AgentSheet.tsx L573-584 为「当前/选用」胶囊补充 aria-pressed={isCurrent} 与 onClick if (!isCurrent) 守卫，与 PlayerScreen.tsx 保持跨容器交互与无障碍语义一致并杜绝重复 toast。未对 .agent-ctx-clear 的 margin-right: -5px 做额外偏移改动，避免过度雕琢。
- **落地结果**：prototype/src/styles/agent.css (L420-464: .circle-utility-btn.is-active/.is-locked box-shadow: none, .pill-select-btn flex centering/transitions/::after hit-area/:active); prototype/src/components/AgentSheet.tsx (L573-584: .pill-select-btn aria-pressed={isCurrent} + if (!isCurrent) guard)

## 第 025 轮 · [跨容器小按钮统一] 播放器子抽屉内试听/锁定/选用/重试小按钮与 Agent 面板 100% 对齐
- **审查文件**：`prototype/src/components/PlayerScreen.tsx`, `prototype/src/styles/player.css`, `prototype/src/App.tsx`, `prototype/src/styles/base.css`
- **独立审查发现（medium）**：在审查范围内核对 `PlayerScreen.tsx`、`player.css`、`base.css`、`App.tsx` 并与 `AgentSheet.tsx` / `agent.css` 对照，发现试听圆钮（`.circle-utility-btn`）与选用胶囊（`.pill-select-btn`）虽已直接复用 `agent.css` 类名，但播放器子抽屉内仍存在 4 处真实的跨容器小按钮不统一瑕疵：

1. **锁定胶囊与选用胶囊细节未对齐（`PlayerScreen.tsx:532-541`、`player.css:506-522` vs `agent.css:432-448`）**：
   - `.lock-toggle-pill.is-locked` 仅覆盖了 `background: var(--sem-success-bg); color: var(--sem-success); border-color: transparent;`，漏掉了 `box-shadow: none;`（对比 `agent.css:447` 的 `.pill-select-btn.is-selected` 明确清空了 `box-shadow`），导致锁定态绿色胶囊上仍残留 `.lg-well` 的 `--well-shadow` 内凹暗影。
   - `.lock-toggle-pill` 为 `padding: 0 10px; font-weight: var(--fw-semibold);` 且缺 `line-height: 1; justify-content: center;`（对比 `.pill-select-btn` 的 `padding: 0 11px; line-height: 1;` 与未选态 `--fw-medium` -> 选态 `--fw-semibold` 阶梯）。
   - `PlayerScreen.tsx:535` 使用内联 `style={{ flexShrink: 0, whiteSpace: 'nowrap' }}`，且 `player.css:506-522` 缺少 `position: relative` + `::after` 44px 触控热区扩展、缺少 `transition` 与 `:active` 按压缩放反馈（对比 `agent.css:410-418` 的 `.circle-utility-btn`）。

2. **重试小按钮阶梯孤立（`PlayerScreen.tsx:647-656`、`player.css:538-549`）**：
   - 同处 `.focal-plaque > .hairline-list > .hairline-row` 右侧的交互按钮 `.retry-action-pill` 设为 `height: 26px; padding: 0 9px; font-size: 11px;`，与 `.pill-select-btn` / `.lock-toggle-pill` 的 `28px / 0 11px / 12px` 阶梯差 2px 高度与 1px 字号，且缺少 `line-height: 1; flex-shrink: 0; white-space: nowrap; position: relative;`、`::after` 触控扩展及 `transition` / `:active` 反馈。

3. **焦点卡片底部全宽按钮同心圆角分叉（`PlayerScreen.tsx:583-593` vs `agent.css:233-237`）**：
   - `PlayerScreen.tsx:585` 在 `.focal-plaque.lg-plaque` 内渲染 `<button className="btn-well lg-well btn-full">`，但 `agent.css:233-237` 只对 `.focal-plaque .btn-ink.btn-full` 覆写了 `border-radius: var(--r-well)`（14px，与 22px 卡片 + 14px 内边距保持同心），未覆盖 `.btn-well.btn-full`，导致播放器内该按钮退回 `base.css:837` 的 `border-radius: var(--r-pill)`（9999px），与 Agent 面板卡片同位按钮几何语言分裂。

4. **跨容器小按钮/关闭按钮触控热区与选态阴影细节（`base.css:898-936`、`player.css:415-494`、`agent.css:420-448`）**：
   - `main.tsx` 中 `player.css` 在 `agent.css` 之后加载。`agent.css:420-430` 的 `.circle-utility-btn.is-active` / `.is-locked` 同样残留了 `.lg-well` 的 `box-shadow`；`.pill-select-btn` 缺少 `display: inline-flex; align-items: center; justify-content: center; flex-shrink: 0; white-space: nowrap; position: relative;`、`:active` 反馈与 `::after` 扩展热区；`PlayerScreen.tsx:419-426, 451-458, 486-493, 606-613` 的 `.ghost-icon-btn`（`base.css:898-908`）为 `34px` 且无 `flex-shrink: 0` 与 `::after` 扩展（对比 `agent.css:134-145` 为 `38px` + `inset: -3px`）。
- **改进建议**：1. **统一 `base.css` 共享按钮基座（`base.css:898-936`）**：
   - 为 `.ghost-icon-btn` 补充 `flex-shrink: 0;`，并为其非 `--xs` 默认尺寸或 `.player-subsheet .ghost-icon-btn` 补充 `::after { content: ''; position: absolute; inset: -5px; }`（将 34px 扩展至 44×44px 触控热区）。
   - 为 `.subtle-pill` 补充 `display: inline-flex; align-items: center; line-height: 15px; flex-shrink: 0;` 以消除行高漂移。
   - 在 `base.css` 中补充 `.focal-plaque .btn-well.btn-full { border-radius: var(--r-well); }`（与 `agent.css:233` 的 `.focal-plaque .btn-ink.btn-full` 完全同心对齐）。

2. **对齐 `PlayerScreen.tsx` 与 `player.css` 内的胶囊/圆钮规范**：
   - 移除 `PlayerScreen.tsx:535` 的内联 `style={{ flexShrink: 0, whiteSpace: 'nowrap' }}`，改由 `player.css` 的 `.lock-toggle-pill` 声明：
     `position: relative; height: 28px; padding: 0 11px; border-radius: var(--r-pill); color: var(--text-secondary); font-size: 12px; line-height: 1; font-weight: var(--fw-medium); display: inline-flex; align-items: center; justify-content: center; gap: 4px; flex-shrink: 0; white-space: nowrap; transition: background var(--dur-fast) ease, color var(--dur-fast) ease, border-color var(--dur-fast) ease, box-shadow var(--dur-fast) ease, transform var(--dur-fast) var(--ease-snappy);`
     并补充 `.lock-toggle-pill::after { content: ''; position: absolute; inset: -8px -4px; }`、`.lock-toggle-pill:active { transform: scale(0.95); }`，以及 `.lock-toggle-pill.is-locked { background: var(--sem-success-bg); color: var(--sem-success); font-weight: var(--fw-semibold); border-color: transparent; box-shadow: none; }`。
   - 将 `player.css:538-549` 的 `.retry-action-pill` 统一至相同交互胶囊阶梯：`position: relative; height: 28px; padding: 0 11px; border-radius: var(--r-pill); background: var(--sem-error-bg); color: var(--sem-error); font-size: 12px; line-height: 1; font-weight: var(--fw-semibold); display: inline-flex; align-items: center; justify-content: center; gap: 4px; flex-shrink: 0; white-space: nowrap; transition: opacity var(--dur-fast) ease, transform var(--dur-fast) var(--ease-snappy);`，并补充 `::after { content: ''; position: absolute; inset: -8px -4px; }` 与 `:active { transform: scale(0.95); }`。
   - 在 `base.css`（或 `player.css` 后置覆写）为共享交互小组件 `.pill-select-btn` 补齐 `position: relative; display: inline-flex; align-items: center; justify-content: center; flex-shrink: 0; white-space: nowrap; transition: background var(--dur-fast) ease, color var(--dur-fast) ease, border-color var(--dur-fast) ease, box-shadow var(--dur-fast) ease, transform var(--dur-fast) var(--ease-snappy);`、`::after { content: ''; position: absolute; inset: -8px -4px; }`、`:active { transform: scale(0.95); }`，并为 `.circle-utility-btn.is-active` 补充 `box-shadow: none;`，确保播放器『角色与声线』抽屉与 Agent 面板同功能按钮在静态光学与按压手感上 100% 一致（0px 影响三档透彩几何不变性）。
- **设计师评估（采纳并落地）**：The audit findings are accurate and directly align the player sub-sheets' small action buttons with the Agent panel's optical, typographic, and tactile grammar without altering three-tier glass layout geometry. Specifically: clearing residual `.lg-well` inner shadows on active/locked pills and circular utility buttons, unifying `.lock-toggle-pill` and `.retry-action-pill` to the 28px/12px pill ladder with medium-to-semibold weight progression, matching `.focal-plaque .btn-well.btn-full` concentric `var(--r-well)` radius to `.focal-plaque .btn-ink.btn-full`, stabilizing `.subtle-pill` alignment, and expanding touch hit-targets to 44px via `::after` (scoped with `:where(:not(.lg-surface))` on `.ghost-icon-btn` so `.lg-surface::after` caustics on the specimen close button remain untouched).
- **落地结果**：1) prototype/src/styles/base.css: added `.focal-plaque .btn-well.btn-full { border-radius: var(--r-well); }` (L874-876), `flex-shrink: 0` & `.ghost-icon-btn:where(:not(.lg-surface))::after { inset: -5px }` (L902-919), `display: inline-flex; align-items: center; line-height: 15px; flex-shrink: 0` on `.subtle-pill` (L940-951), `.circle-utility-btn.is-active, .circle-utility-btn.is-locked { box-shadow: none; }` (L958-961), and shared `.pill-select-btn` flex alignment, transitions, `:active` scale, and `::after` 44px hit-target expansion (L963-986). 2) prototype/src/styles/player.css: unified `.lock-toggle-pill` / `.lock-toggle-pill.is-locked` (L506-545) and `.retry-action-pill` (L561-588) to the 28px / 0 11px / 12px pill ladder with `line-height: 1`, `box-shadow: none` on locked state, 44px `::after` hit targets, and `:active` press scale. 3) prototype/src/components/PlayerScreen.tsx: removed redundant inline `style={{ flexShrink: 0, whiteSpace: 'nowrap' }}` on `.lock-toggle-pill` (L532-537).

## 第 026 轮 · [进度与分段组件规范] 设计系统文档同步记录全站统一进度槽与分段器规范
- **审查文件**：`prototype/src/styles/tokens.css`, `prototype/src/components/LiquidGlassDefs.tsx`, `design/design-tokens.json`, `design/design-system.md`, `design/navigation-comparison.md`, `design/information-architecture.md`
- **独立审查发现（medium）**：检查 design/design-system.md 及其对应样式实现后，发现全站统一进度组件（.well-progress / .optical-scrubber）与跨容器分段控制器（.seg-capsule）在设计系统文档中存在规范缺失与口径冲突：
1. 进度与分段组件缺少独立设计语言章节：design-system.md 仅在 L54 表格泛称“分段控制器底座、胶囊滑轨底槽、模式切换槽”，L70 顺带提及 .seg-capsule__btn 的 --r-sm (10px)，L136 仅用“自定义光学进度轨”一笔带过，完全未建档说明三类全站高频 L3 复用组件（BookshelfScreen/AgentSheet 的 .well-progress、PlayerScreen 的 .optical-scrubber、BottomNavigation/AgentSheet 跨容器复用的 .seg-capsule）的几何尺寸、同心圆角、交互热区、双层缓冲语义与无障碍契约。
2. 进度条用色规范与实际实现直接冲突：design-system.md L127（4.1 节）声明“仅在发声声波、选中指示、焦点环与进度条使用晴岚蓝（--accent-primary）”，但实际全站线性进度组件统一采用 --ink-cta 墨韵实心填充：.well-progress__fill（base.css:891）、.optical-scrubber__fill（player.css:272）、.optical-scrubber__knob::after（player.css:295）及 .mini-player__progress-fill（navigation.css:207）均使用 var(--ink-cta)；--accent-primary 仅用于未加载/缓冲之外的多功能球收折环形进度弧 .multifunc-orb__ring-progress（navigation.css:319）及焦点环/声波。
3. .lg-droplet 圆角口径存在歧义：design-system.md L72 将 --r-pill (9999px) 笼统对应“凸起液滴滑块（.lg-droplet）”，未区分全胶囊/圆形液滴（.dual-dock__indicator 为 9999px、.optical-scrubber__knob 为 50%）与矩形凹槽内嵌液滴（.seg-capsule__btn.is-selected.lg-droplet 在 agent.css:491 保持 10px，即 --r-sm，匹配 14px --r-well 减 3px padding 的同心公式）。
4. （附带观察）design-system.md L3 仍引用已拆分的 components.css，而非当前的 base.css / navigation.css / bookshelf.css / player.css / agent.css。
- **改进建议**：在 design/design-system.md 中补齐与代码 100% 同步的规范说明（保持三档玻璃 0px 布局偏移与 L1→L2→L3 同心语法不变）：
1. 在第 2.1 节圆角表（L70-72）精确区分液滴圆角适用对象：--r-sm (10px) 明确标注为“.seg-capsule__btn（含 .is-selected.lg-droplet 选中态，匹配 14px --r-well 内缩 3px padding）”；--r-pill (9999px) 明确标注为“胶囊液滴滑块（如 .dual-dock__indicator）”，圆形拖拽点（.optical-scrubber__knob）标注为 50%。
2. 在第 2 节新增「2.3 全站进度槽与分段控制器组件规范」小节，明确三大统一组件原语：
   - 静态/合成进度槽（.well-progress.lg-well + .well-progress__fill，base.css:879-893）：height: 6px; padding: 1px; border-radius: 99px（L3 凹雕槽），内部填充 height: 100%; border-radius: 99px; background: var(--ink-cta)（与迷你播放器底部 2px 嵌入微轨 .mini-player__progress-track 形成“6px L3 展示槽 vs 2px 嵌入微轨”分层）。
   - 双层光学拖拽进度轨（.optical-scrubber，player.css:229-314）：32px 触控热区（.optical-scrubber__hit，margin: -7px 0，role="slider"）包裹与 .well-progress 等高的 6px .optical-scrubber__rail.lg-well；双层轨道底层为已缓存/已生成缓冲条 .optical-scrubber__cached（--divider-strong），顶层为已播进度 .optical-scrubber__fill（--ink-cta）；配 14×14px 圆形 .optical-scrubber__knob.lg-droplet（内嵌 6×6px --ink-cta 实心锚点，left: clamp(7px, playedPct%, calc(100% - 7px)) 防裁切，按压 scale(1.12)，聚焦环 2.5px --accent-primary）；时间/状态行 .optical-scrubber__times 使用 11px (--fs-xs) --text-secondary + tabular-nums。
   - 跨容器分段控制器（.seg-capsule.lg-well + .seg-capsule__btn，agent.css:482-502，跨 L1 .orb-menu.lg-surface-sheet 与 L2 .focal-plaque.lg-plaque 复用）：三列等分 grid，padding: 3px，border-radius: var(--r-well) (14px)；按钮 height: 28px; border-radius: var(--r-sm) (10px); font-size: 12px (--fs-sm); line-height: 1; font-weight: var(--fw-medium) (500); color: var(--text-secondary)；选中态 .is-selected.lg-droplet 叠加 L3 液滴材质，字重升阶为 var(--fw-semibold) (600)、文本色升至 var(--text-primary)；互斥单选场景用 role="radiogroup"/role="radio"（如章节范围），模式/档位组用 role="group"/aria-pressed（如质感切换）。
3. 修正第 4.1 节 L127 用色分工：将“进度条使用晴岚蓝”精确修正为“线性进度填充统一使用 --ink-cta（玄墨/润白）保持克制主墨韵，--divider-strong 承担已缓存缓冲轨；--accent-primary 仅用于发声声波、文本选中/角色状态、焦点环及收折态多功能球环形进度弧（.multifunc-orb__ring-progress）”。
4. 同步更新 L3 顶部样式索引链接，将不存在的 components.css 替换为实际拆分后的 base.css、navigation.css、bookshelf.css、player.css、agent.css。
- **设计师评估（采纳并落地）**：独立核验原型样式与组件源码（main.tsx、base.css、player.css、agent.css、navigation.css 及对应 TSX 组件）后，确认审查意见指出的 4 项文档口径冲突与缺失均属实。已在严格限定的设计文档 design/design-system.md 内完成精准同步修订，使设计系统文档与三档 0px 布局恒定及 L1→L2→L3 同心光学语法 100% 对齐，未触及任何代码逻辑或越界文件。
- **落地结果**：design/design-system.md (L3 索引链接, L70-72 第 2.1 节圆角表, L85-99 新增第 2.3 节全站进度槽与分段控制器组件规范, L143 第 4.1 节用色分工)

## 第 027 轮 · [容器内分段器统一] 多功能球菜单内三档透彩分段器 (.seg-capsule) 凹槽与滑块精度
- **审查文件**：`prototype/src/components/Icons.tsx`, `prototype/src/components/BottomNavigation.tsx`, `prototype/src/styles/navigation.css`
- **独立审查发现（optimal）**：已对照审查 prototype/src/components/BottomNavigation.tsx、prototype/src/styles/navigation.css、prototype/src/components/Icons.tsx，并与 Agent 面板（prototype/src/components/AgentSheet.tsx 与 prototype/src/styles/agent.css）及 tokens.css / base.css 逐像素核验：
1. 凹槽与滑块跨容器 100% 统一：BottomNavigation.tsx (L264-286) 的 .orb-menu__tier 直接复用 .seg-capsule.lg-well 与 .seg-capsule__btn(.is-selected.lg-droplet)，与 AgentSheet.tsx (L425-438) 完全同源；navigation.css 对 .seg-capsule 及 .seg-capsule__btn 无任何覆盖（仅在 L539-551 定义外层 .orb-menu__tier 与 .orb-menu__tier-label）。
2. 高度、内边距与同心圆角精度：在 agent.css (L482-502) 与 base.css (L453-464) 共同作用下，轨道内边距精确为 padding: 3px，外边框 1px solid var(--well-border)，滑块按钮 height: 28px（轨道总外高 1+3+28+3+1 = 36px）；轨道圆角为 var(--r-well) (14px)，滑块圆角为 10px，严格符合 tokens.css (L51-54) 定义的 4px 同心内缩（14px - 1px border - 3px padding = 10px）。
3. 像素对齐与透彩三档零偏移：.orb-menu 宽 256px、边框 1px、内边距 12px（navigation.css L380-382），分段器净内宽为 256 - 2 - 24 - 2 - 6 = 222px，repeat(3, 1fr) 下每档滑块精确为整数 74px 宽；“真实 / 自然 / 柔和”两字中文 12px 字号无折行或亚像素挤压，且 Real / Natural / Soft 三档切换仅变化光学变量与阴影，几何尺寸 0px 偏移。
4. 三级同心光学层级与层级遮挡安全：.orb-menu (.lg-surface-sheet) 的直接子元素由 base.css (L434-438) 置为 z-index: 2，位于 ::before 折射层 (z-index: 0) 与 ::after 焦散层 (z-index: 1) 之上，L1 浮层 -> L3 .lg-well 凹槽 -> L3 .lg-droplet 凸起液滴滑块清晰无串层。
- **改进建议**：Already optimal — preserve current design
- **设计师评估（审定最优（保持克制））**：独立审查确认当前【多功能球菜单内三档透彩分段器 (.seg-capsule) 凹槽与滑块精度】已处于最佳平衡状态，保持克制不做冗余改动以防过度设计。
- **落地结果**：Verified optimal — 保持当前高完成度实现

## 第 028 轮 · [容器内进度条统一] 书架 Hero 进度槽与听书中心合成进度槽的光学凹雕质感统一
- **审查文件**：`prototype/src/components/BookshelfScreen.tsx`, `prototype/src/styles/bookshelf.css`, `prototype/src/data/mockData.ts`
- **独立审查发现（low）**：经核查 `prototype/src/components/BookshelfScreen.tsx`、`prototype/src/styles/bookshelf.css` 与 `prototype/src/data/mockData.ts`（及共享基底 `base.css`）：
1. **两处 `.well-progress` 光学凹槽本体高度、圆角与过渡已高度统一**：听书中心合成进度槽（`BookshelfScreen.tsx:162-167`）与书架 Hero 进度槽（`BookshelfScreen.tsx:246-251`）均直接使用 `.well-progress.lg-well` 与 `.well-progress__fill`，仅在 `bookshelf.css:196-199` 通过 `.hero-progress-line .well-progress { width: auto; flex: 1; }` 适配弹性行宽；两者共享相同的 `height: 6px`、`padding: 1px`、`border-radius: 99px`、`lg-well` 内凹阴影边框以及 `transition: width 320ms ease`，且在 Real / Natural / Soft 三档 Liquid Glass 与 `360x800` 紧凑视口（`bookshelf.css:555-557`）下保持 0px 几何偏移。
2. **右侧百分比数字存在轻微亚像素垂直偏移与数字特性缺失**：在 `bookshelf.css:189-211` 中，`.hero-progress-line` 采用 `align-items: center` 将 `6px` 高度（偶数）的 `.well-progress` 与 `line-height: 15px`（奇数，`font-size: 11px`）的 `.hero-progress-pct` 居中对齐，产生 `(15 - 6) / 2 = 4.5px` 的半像素折算偏移，且 `15px` 行框底部的降部留白使 `6px` 进度槽在视觉上略低于 `24%` / `7%` 等数字的字高中心；同时 `.hero-progress-pct`（`bookshelf.css:210`）仅声明了 `font-variant-numeric: tabular-nums;`，未复用 `tokens.css:37-39` 已定义的 `var(--font-num-variant)`（`tabular-nums lining-nums`）与 `var(--font-features-num)`。
3. **补充微瑕**：`BookshelfScreen.tsx:162` 与 `:246` 两处 `.well-progress` 缺少 `role="progressbar"` 与 `aria-valuenow` / `aria-valuemin` / `aria-valuemax` 语义属性（不影响视觉但可完善无障碍同步）。
- **改进建议**：在保持两处 `.well-progress.lg-well` 共享基底（`6px` 槽高、`99px` 圆角、`320ms ease` 过渡）完全不变的前提下，对 `prototype/src/styles/bookshelf.css` 第 201-211 行 `.hero-progress-pct` 做如下精确微调以消除半像素偏移并统一等高数字特性（三档 Liquid Glass 下 0px 差异）：

```css
.hero-progress-pct {
  flex-shrink: 0;
  min-width: 34px;
  text-align: right;
  font-size: 11px;
  line-height: 14px;
  letter-spacing: var(--ls-numeric);
  font-weight: var(--fw-semibold);
  color: var(--text-secondary);
  font-variant-numeric: var(--font-num-variant);
  font-feature-settings: var(--font-features-num);
}
```
说明：`line-height: 14px` 与 `6px` 轨道形成 `(14 - 6) / 2 = 4px` 整像素对齐，`lining-nums` 确保百分比数字与水平凹槽视觉中心对齐。可选在 `BookshelfScreen.tsx:162` 与 `:246` 的 `.well-progress` 上补充 `role="progressbar"`、`aria-valuemin={0}`、`aria-valuemax={100}` 与对应的 `aria-valuenow`（零布局影响）。
- **设计师评估（采纳并落地）**：经核查 base.css、tokens.css、bookshelf.css 与 BookshelfScreen.tsx，两处 .well-progress.lg-well 光学凹槽基底（6px 槽高、1px 内边距、99px 圆角、320ms ease 过渡）已高度统一且在 Real/Natural/Soft 三档透彩与 360x800 紧凑视口下保持稳定。采纳独立审查建议：(1) 将 .hero-progress-pct 行高从 15px 微调为 14px，与 6px 进度槽形成 (14 - 6) / 2 = 4px 整像素垂直居中对齐，消除 4.5px 半像素偏移，并复用 tokens.css 的 --font-num-variant（tabular-nums lining-nums）与 --font-features-num（'tnum' 1, 'lnum' 1）使百分比数字与凹槽中心平齐；(2) 为听书中心合成进度槽与书架 Hero 进度槽补充标准 ARIA progressbar 语义属性，零几何及三档布局偏移。
- **落地结果**：prototype/src/styles/bookshelf.css (.hero-progress-pct, L201-212): line-height: 15px -> 14px, font-variant-numeric: var(--font-num-variant), font-feature-settings: var(--font-features-num); prototype/src/components/BookshelfScreen.tsx (.well-progress.lg-well, L162-169 & L253-260): added role="progressbar", aria-label, aria-valuemin={0}, aria-valuemax={100}, aria-valuenow.

## 第 029 轮 · [容器内小组件统一] Agent 面板内状态微标 (.subtle-pill / .inline-role-tag) 层级克制性
- **审查文件**：`prototype/src/components/AgentSheet.tsx`, `prototype/src/styles/agent.css`
- **独立审查发现（medium）**：在 AgentSheet.tsx 与 agent.css 中，卡片右上角状态胶囊 (.subtle-pill) 与列表行内角色身份微标 (.inline-role-tag) 存在层级克制性与几何参数不协调问题：
1. 字号与视觉层级未拉开：agent.css:367 将 .inline-role-tag 设为 font-size: 11px，与卡片右上角状态胶囊 .subtle-pill（base.css:945 的 11px）同级，导致「原作角色 / 原创主角 / 全书叙述」与卡片级状态「同人 96%」字号持平，且仅比下方 12px 音色描述（.hairline-row__desc）小 1px；同时 AgentSheet.tsx:395 为 .inline-role-tag 叠加了 .lg-well，使被动文本标签带上 L3 凹槽边框与双层内阴影，与右侧交互圆钮（.circle-utility-btn.lg-well）及卡片状态胶囊竞争视觉权重，未复用 tokens.css:141-142/200-201 已定义的被动微标语义变量（--micro-badge-bg / --micro-badge-border）。
2. 圆角与内边距失调：agent.css:371-372 中 .inline-role-tag 使用硬编码 border-radius: 6px 与较紧的 padding: 0 6px（高 18px），与同卡片内 999px 圆角胶囊（.subtle-pill、.mix-preview-pill）及全站最小圆角阶梯（tokens.css:52 --r-xs: 8px / --r-pill: 9999px）割裂，呈现偏方正的小框感。
3. 右上角状态胶囊高度存在 2px 漂移：base.css:940-956 中 .subtle-pill 依赖 padding: 3px 9px + line-height: 15px 撑出 21px 高度，致使 AgentSheet.tsx:370 无边框的 .subtle-pill.subtle-pill--accent（「同人 96%」）实高 21px 且缺少 tabular-nums，而 AgentSheet.tsx:313/521/536 带 .lg-well 1px 边框的 .subtle-pill 实高 23px，两者均未对齐 tokens.css:71 的 --micro-badge-h: 22px。
- **改进建议**：1. 在 prototype/src/components/AgentSheet.tsx 第 395 行移除 .inline-role-tag 上的 lg-well 类名，改为纯被动微标语义：
   `<span className="inline-role-tag">{ch.roleLabel}</span>`
2. 在 prototype/src/styles/agent.css 中统一卡片状态胶囊高度并收敛行内角色微标的层级、圆角与内边距（不改变任何玻璃档位布局尺寸，0px 偏移）：
   - 新增面板内 .subtle-pill 统一规则（对齐 --micro-badge-h: 22px 与数字等宽）：
     ```css
     .agent-sheet .subtle-pill {
       height: var(--micro-badge-h);
       padding: 0 9px;
       border-radius: var(--r-pill);
       font-size: var(--fs-xs);
       line-height: 1;
       font-variant-numeric: tabular-nums;
     }

     .agent-sheet .subtle-pill--accent {
       border: 1px solid transparent;
     }
     ```
   - 调整 prototype/src/styles/agent.css 第 363-374 行 .inline-role-tag，降阶至 10px（--fs-2xs）、采用全胶囊圆角 --r-pill 与 0 7px 内边距，并使用 --micro-badge-bg / --micro-badge-border 实现克制扁平衬底：
     ```css
     .inline-role-tag {
       display: inline-flex;
       align-items: center;
       justify-content: center;
       height: 18px;
       padding: 0 7px;
       border-radius: var(--r-pill);
       background: var(--micro-badge-bg);
       border: 1px solid var(--micro-badge-border);
       font-size: var(--fs-2xs);
       font-weight: var(--fw-medium);
       line-height: 1;
       color: var(--text-secondary);
       white-space: nowrap;
       flex-shrink: 0;
     }
     ```
   调整后形成清晰的层级阶梯：卡片标题 15px → 角色名 13px → 音色说明 12px → 卡片右上角状态胶囊 11px/22px（L3 .lg-well 或 --accent-soft）→ 行内角色身份微标 10px/18px（轻量 --micro-badge 衬底）。
- **设计师评估（采纳并落地）**：经核查 AgentSheet.tsx、agent.css、base.css 与 tokens.css，独立审查指出的三处层级与几何不一致均属实且值得收敛：1) 移除 AgentSheet.tsx:395 被动标签 .inline-role-tag 上的 .lg-well，避免与右侧可交互 .circle-utility-btn.lg-well 争夺 L3 凹槽光学权重，并改用 tokens.css 已定义的 --micro-badge-bg / --micro-badge-border；2) 将 .inline-role-tag 字号降阶至 --fs-2xs (10px)、圆角统一为 --r-pill、内边距放宽至 0 7px，消除 6px 硬编码圆角与 11px 同级拥挤感，建立 15px 卡片标题 → 13px 角色名 → 12px 音色说明 → 11px/22px 状态胶囊 → 10px/18px 行内角色微标的清晰视觉阶梯；3) 在 .agent-sheet 作用域内将 .subtle-pill 高度统一对齐 --micro-badge-h (22px)、补充 tabular-nums，并为 .subtle-pill--accent 补齐 1px transparent 边框，消除无边框态 (21px) 与 .lg-well 态 (23px) 的 2px 高度漂移，且全程不改变任何玻璃档位尺寸或容器布局。
- **落地结果**：prototype/src/components/AgentSheet.tsx#L395 (移除 .inline-role-tag 上的 lg-well 类名); prototype/src/styles/agent.css#L228-L239 (新增 .agent-sheet .subtle-pill 与 .agent-sheet .subtle-pill--accent 统一高度 22px 与 tabular-nums); prototype/src/styles/agent.css#L376-L391 (重构 .inline-role-tag 为 --fs-2xs / --r-pill / --micro-badge-bg & --micro-badge-border / padding: 0 7px)

## 第 030 轮 · [容器内小组件统一] 基础公共微组件 (.btn-ink / .btn-well / .subtle-pill / .ghost-icon-btn) 跨页一致性
- **审查文件**：`prototype/src/components/PlayerScreen.tsx`, `prototype/src/styles/player.css`, `prototype/src/App.tsx`, `prototype/src/styles/base.css`
- **独立审查发现（medium）**：围绕 base.css 中 4 个跨页基础微组件 (.btn-ink / .btn-well / .subtle-pill / .ghost-icon-btn) 在 PlayerScreen.tsx、player.css、App.tsx 及各页局部样式中的实际渲染尺寸与圆角进行逐行审查，发现以下 4 处真实高度或圆角/命中区不一致：

1. **.subtle-pill 与 .subtle-pill--accent 高度差 2px + 缺等宽数字**
   - `base.css:940-956` 中 `.subtle-pill` 未设固定高度与透明描边，仅靠 `padding: 3px 9px; line-height: 15px` 撑开（21px）。
   - 在 `PlayerScreen.tsx:640-644` 章节目录抽屉及 `AgentSheet.tsx:313, 370, 521, 536` 中：`.subtle-pill.lg-well` 因 `.lg-well`（`base.css:455`）带 `1px` 边框，实测高度 **23px**；而同列相邻的 `.subtle-pill.subtle-pill--accent`（`合成 72%` / `同人 96%`）无边框，实测高度 **21px**，且未使用 `tokens.css:71` 已定义的 `--micro-badge-h: 22px`、`var(--r-pill)` 及 `font-variant-numeric: tabular-nums`。

2. **.btn-ink / .btn-well / .btn-full 圆角归属分裂与跨页高度不一致**
   - `base.css:833-846` 定义 `.btn-ink, .btn-well` 为 `height: 36px; padding: 0 15px; border-radius: var(--r-pill); font-size: 13px`，缺少 `line-height: 1;`（同组小胶囊均显式设置 `line-height: 1`）。
   - `base.css:874-876` 仅将 `.focal-plaque .btn-well.btn-full` 设为 `border-radius: var(--r-well)`（14px，供 `PlayerScreen.tsx:584` 使用），而同属 `.focal-plaque` 的 `.btn-ink.btn-full` 却被拆分到 `agent.css:233`；且 `agent.css:234-236` 仅对 `.focal-card__actions` 内的 `.btn-ink/.btn-well` 改为 `--r-well`，同一 `.focal-plaque` 内其余紧凑 `.btn-ink/.btn-well`（`AgentSheet.tsx:477, 525, 599, 618, 629`）仍保持 `--r-pill`。
   - `360x800` 下高度不统一：`agent.css:669-671` 将 `.agent-sheet .focal-plaque .btn-ink.btn-full` 压为 `36px`，而 `PlayerScreen.tsx:584`（`.focal-plaque .btn-well.btn-full`）与 `BookshelfScreen.tsx:209, 215` 仍保持 `40px`；同时 `bookshelf.css:219-225, 559-563` 局部覆写 `.hero-cta-row` 内 `.btn-ink/.btn-well` 为 `32px`（`360x800` 下 `30px`），与 `base.css:859` 的 `.btn-ink--sm`（`30px`，无 `.btn-well--sm` 对等类）及 `player.css:619-628` 独享的 `.reader-preview-bar .btn-ink--sm::after` 扩展热区分散。

3. **.ghost-icon-btn 跨页尺寸与冗余覆盖不一致**
   - `base.css:902-938` 定义 `.ghost-icon-btn` 为 `34px × 34px`（`inset: -5px` 凑足 44px 热区），`PlayerScreen.tsx:421, 453, 488, 607` 与 `App.tsx:713`（阅读预览栏）均使用 `34px`。
   - 但 `agent.css:134-149` 局部将 `.agent-topbar__actions .ghost-icon-btn` 覆写为 `38px × 38px`（且重复声明 `position/transition/:active`），使其比同级抽屉关闭按钮高出 4px，且与左侧 `30px` 高的 `.agent-ctx-capsule` 形成 +8px 视觉落差；`App.tsx:536` 的 `.specimen-screen .ghost-icon-btn.lg-surface` 为 `34px` 且因 `.lg-surface` 跳过 `::after` 热区扩展，实际可点热区仅 `34px`（同为玻璃圆形返回按钮的 `player.css:32-34` `.player-glass-icon-btn.lg-surface` 为 `40px`）。
   - `base.css:558-560` 与 `player.css:615-617` 均存在冗余的 `.ghost-icon-btn { flex-shrink: 0; }`（`base.css:910` 已声明）。

4. **附带跨文件样式碎片（涉及 .pill-select-btn）**
   - `base.css:963-986` 定义了 `.pill-select-btn` 骨架与 `::after { inset: -8px -4px }`，而 `agent.css:434-464`（被 `PlayerScreen.tsx:566` 与 `AgentSheet.tsx:575` 共用）又完整重声明 `.pill-select-btn` 并改写 `::after { inset: -7px -3px }`，两处职责重叠。
- **改进建议**：建议以 `base.css` 为唯一尺寸与圆角真源（SSOT），在不改变三档 Liquid Glass 几何与 `0px` 布局偏移前提下做如下外科收敛：

1. **统一 `base.css` `.subtle-pill`（消除 21px/23px 高度跳变）**：
   - 将 `base.css:940-951` 调整为：
     ```css
     .subtle-pill {
       height: var(--micro-badge-h);
       padding: 0 9px;
       border: 1px solid transparent;
       border-radius: var(--r-pill);
       display: inline-flex;
       align-items: center;
       justify-content: center;
       font-size: 11px;
       line-height: 1;
       font-weight: 600;
       font-variant-numeric: tabular-nums;
       color: var(--text-secondary);
       white-space: nowrap;
       flex-shrink: 0;
     }
     ```
   - 效果：`PlayerScreen.tsx:640-644` 中 `.subtle-pill.lg-well` 与 `.subtle-pill.subtle-pill--accent`（及 `AgentSheet.tsx:313, 370`）全部严格锁齐至 `22px` 高度。

2. **统一 `base.css` 与 `player.css` 中的 `.btn-ink` / `.btn-well` / `.btn-full`**：
   - `base.css:833-846` 为 `.btn-ink, .btn-well` 补充 `line-height: 1; flex-shrink: 0;`。
   - `base.css:859-863` 扩展为同时覆盖 `.btn-ink--sm, .btn-well--sm`（`position: relative; height: 30px; padding: 0 12px; font-size: 12px;`），并将 `player.css:619-628` 的 `::after { content: ''; position: absolute; inset: -6px -4px; }` 收拢至 `base.css` 的 `.btn-ink--sm::after, .btn-well--sm::after`（移除 `player.css:619-628` 局部重复规则）。
   - `base.css:874-876` 将 `.focal-plaque .btn-well.btn-full` 合并为 `.focal-plaque .btn-ink.btn-full, .focal-plaque .btn-well.btn-full { border-radius: var(--r-well); }`，让 `PlayerScreen.tsx:584` 与 `AgentSheet.tsx:329, 467` 共享同一圆角规则；同步将 `agent.css:669-671` 对 `.btn-ink.btn-full` 的 `36px` 特判移回或统一为 `40px`（或对 `PlayerScreen` / `AgentSheet` 内的 `.focal-plaque .btn-full` 统一采用 `36px` @ `360x800`）。

3. **统一 `.ghost-icon-btn` 跨页尺寸与清理冗余规则**：
   - 删除 `base.css:558-560`（`.specimen-screen .ghost-icon-btn { flex-shrink: 0; }`）与 `player.css:615-617`（`.reader-preview-bar .ghost-icon-btn { flex-shrink: 0; }`）。
   - `App.tsx:536` 的 `.specimen-screen .ghost-icon-btn.lg-surface` 建议与 `PlayerScreen.tsx` 顶栏 L1 圆形玻璃按钮（`.player-glass-icon-btn` `40px × 40px`）对齐，或在 `base.css` 为 `.specimen-screen .ghost-icon-btn.lg-surface` 补齐 `40px × 40px` 满足 ≥40px 触控热区（同时协调移除 `agent.css:134-149` 对 `.agent-topbar__actions .ghost-icon-btn` 的 `38px` 局部覆盖，回归 `base.css` 统一的 `34px` + `44px` 命中热区）。

4. **下沉 `.pill-select-btn` 公共定义**：
   - 将 `agent.css:434-472` 中与 `PlayerScreen.tsx:566` 共用的 `.pill-select-btn` 尺寸（`height: 28px; padding: 0 11px; border-radius: var(--r-pill); font-size: 12px; line-height: 1;`）与态样式收拢至 `base.css:963`，统一 `::after { inset: -8px -4px; }` 与 `player.css:506, 561` 保持一致。
- **设计师评估（部分采纳精修）**：严格在允许编辑文件范围内完成了 base.css 为唯一真源的微组件收敛：(1) .subtle-pill 统一锁定为 var(--micro-badge-h) (22px)、var(--r-pill)、line-height: 1 与 tabular-nums，并用低优先级 :where(.subtle-pill) { border: 1px solid transparent; } 保留 .lg-well 边框的同时消除 21px/23px 高度差；(2) 为 .btn-ink/.btn-well 补充 line-height: 1 与 flex-shrink: 0，补齐 .btn-well--sm 并把 .btn-ink--sm::after 扩展热区收拢至 base.css（同步删除 player.css 中 .reader-preview-bar 的重复规则），合并 .focal-plaque .btn-ink.btn-full / .btn-well.btn-full 的 --r-well 圆角规则并在 360x800 下统一高度为 36px；(3) 删除 base.css 与 player.css 中冗余的 .ghost-icon-btn { flex-shrink: 0; }，将 .specimen-screen .ghost-icon-btn.lg-surface 对齐至 40px×40px（与顶栏 .player-glass-icon-btn 一致且满足 ≥40px 触控热区，同时避免 :hover 背景渗入 .lg-surface）；(4) 将 .pill-select-btn 完整公共尺寸与 .is-selected 状态收拢至 base.css。因 agent.css 不在允许编辑文件列表内，agent.css 中的局部覆盖（.agent-topbar__actions .ghost-icon-btn 38px 与 .pill-select-btn::after）未做修改。三档 Liquid Glass 几何与既有布局保持不变。
- **落地结果**：prototype/src/styles/base.css:558-562 (.specimen-screen .ghost-icon-btn.lg-surface 40px×40px), 835-890 (.btn-ink/.btn-well line-height:1 + flex-shrink:0, .btn-ink--sm/.btn-well--sm + ::after 扩展热区, .focal-plaque .btn-ink.btn-full/.btn-well.btn-full 圆角合并), 950-1022 (.ghost-icon-btn:where(:not(.lg-surface)):hover, .subtle-pill 锁定 --micro-badge-h 22px + :where(.subtle-pill) 透明描边 + tabular-nums, .pill-select-btn 完整公共定义与 .is-selected), 1052-1054 ([data-viewport='360x800'] .focal-plaque .btn-full 36px); prototype/src/styles/player.css:615 (移除 .reader-preview-bar 下冗余的 .ghost-icon-btn 与 .btn-ink--sm 局部规则)

## 第 031 轮 · [同心曲率审计] 复核全局 --r-sheet / --r-card / --r-plaque / --r-well 数学同心链
- **审查文件**：`prototype/src/styles/tokens.css`, `prototype/src/components/LiquidGlassDefs.tsx`, `design/design-tokens.json`, `design/design-system.md`, `design/navigation-comparison.md`, `design/information-architecture.md`
- **独立审查发现（medium）**：经逐行核查 `tokens.css`、`design-tokens.json`、`design-system.md`、`LiquidGlassDefs.tsx`、`navigation-comparison.md`、`information-architecture.md` 并交叉比对全站样式（`base.css`、`bookshelf.css`、`agent.css`、`player.css`、`navigation.css`），发现全局同心圆角链在公式定义、令牌注释与实际嵌套实现之间存在以下真实数学脱节：

1. **公式遗漏 `- border`（`1px`）且“层级阶梯”与“物理缩进”混为一谈**：
   - `design/design-system.md` L60 仅写为 `R_inner = R_outer - padding`，遗漏了全站 L1（`.lg-surface` / `.lg-surface-sheet`，`base.css` L383）、L2（`.lg-plaque`，`base.css` L447）与 L3（`.lg-well`，`base.css` L455）均自带的 `border: 1px solid ...`。
   - `prototype/src/styles/tokens.css` L51 注释写为 `/* Concentric Border Radii: +6px container step (32->26->20->14->8) & 4px well micro-inset (14->10) */`（步长方向符号写为 `+6px` 而括号内为递减序列），将「跨容器尺寸级差（`32/26/20/14/8` 每次减 `6px`）」直接等同于物理同心缩进；而 `design/design-tokens.json` L266-269 同时声明 `"cardPadding": "18px"`、`"plaquePadding": "14px"`、`"concentricStep": "6px"`、`"wellInset": "4px"`，缺失 `1px` 边框基准令牌且未区分两者语义。

2. **实际嵌套算式与 `32 → 26 → 20 → 14 → 8` 阶梯不闭合**：
   - **Sheet (`32px`) → Plaque (`--r-plaque: 20px`)**：`agent.css` L16/L155 中 `.agent-sheet`（`--r-sheet: 32px`, `border: 1px`）内有 `.agent-body` `padding: 4px var(--page-px) 14px`（水平 `18px`，`360×800` 下 `15px`），按严密公式 `R_inner = 32 - 18 - 1 = 13px`（窄屏 `16px`），与 `--r-plaque: 20px` 不符；且 `agent.css` L197 的 `.focal-plaque` 仍硬编码 `border-radius: 22px`（直接违背 `design-system.md` L62“避免 20px 与 22px 双轨碰撞”规范，导致 `--r-plaque` 在 CSS 中零引用）。
   - **Plaque (`20px`) → Well (`--r-well: 14px`)**：按 `plaquePadding: 14px` 与 `1px` 边框计算，`20 - 14 - 1 = 5px`（即使用 `22px` 也为 `7px`），并非 `--r-well: 14px`。仅当 `padding + border = 6px`（如 `5px` 内边距 + `1px` 边框）时，`-6px` 阶梯才满足严格同心公式。
   - **Card (`--r-card: 26px`) → 内嵌 Well**：`bookshelf.css` L245-249 `.hero-recovery-well` 严格执行 `calc(var(--r-card) - var(--hero-pad) - 1px)`（得出 `9px`，`360×800` 下 `11px`）；而 `player.css` L219-222 `.player-console` 注释写 `28px outer - 14px padding = 14px inner wells!`，既硬编码偏离阶梯的 `28px`（`360×800` L670 切回 `var(--r-card)` `26px` + `padding: 12px`），又忽略了 `.lg-surface` `1px` 边框（实际同心内径应为 `28 - 14 - 1 = 13px`，窄屏 `26 - 12 - 1 = 13px`）。
   - **Orb Menu (`24px`) → Audio Well (`12px`)**：`navigation.css` L381-382/L421 `.orb-menu` 为 `24px` + `padding: 12px` + `1px` 边框，按公式内凹槽应为 `24 - 12 - 1 = 11px` 而非 `12px`。
   - **Well (`--r-well: 14px`) → Droplet (`--r-sm: 10px`)**：`agent.css` L499-508 `.seg-capsule.lg-well`（`14px`，`border: 1px`，`padding: 3px`）内嵌 `.seg-capsule__btn`（`10px`），恰好满足 `14 - 3 - 1 = 10px`（`--r-sm`），但 `design-system.md` L70 漏写 `1px` 边框，误述为“匹配 `14px` `--r-well` 内缩 `3px` padding”。

3. **其余范围文件核查**：`LiquidGlassDefs.tsx` SVG 滤镜参数、`navigation-comparison.md` 与 `information-architecture.md` 无曲率自相矛盾；本维度的瑕疵集中在圆角令牌语义与嵌套公式严密性。
- **改进建议**：在严格遵守 0px 布局偏移（Real/Natural/Soft 几何完全一致）与 L1→L2→L3 三级同心容器体系的前提下，对本范围文件做如下精确收敛与公式修正：

1. **`prototype/src/styles/tokens.css`（L51-58）**：
   - 将 L51 注释拆分为「容器尺寸级差」与「严密同心计算式」两层表达，并补充 `--vessel-border: 1px;`（与 `base.css` `.lg-surface` / `.lg-plaque` / `.lg-well` 的 `1px` 边框对齐，0px 布局变动）：
     ```css
     /* Concentric Border Radii
        - Vessel tier scale (-6px step): Sheet 32px -> Card 26px -> Plaque 20px -> Well 14px -> XS 8px
        - Strict nested corner formula: R_inner = max(var(--r-xs), R_outer - padding - var(--vessel-border))
        - L3 Well -> Droplet micro-inset: 14px (--r-well) - 3px padding - 1px border = 10px (--r-sm) */
     --vessel-border: 1px;
     --r-xs: 8px;
     --r-sm: 10px;
     --r-well: 14px;
     --r-plaque: 20px;
     --r-card: 26px;
     --r-sheet: 32px;
     --r-pill: 9999px;
     ```

2. **`design/design-tokens.json`（L244-270）**：
   - 在 `spacing` 对象中补充 `"vesselBorder": "1px"`，并将 `"concentricStep": "6px"` 与 `"wellInset": "4px"` 语义明确标注/拆分为：`"vesselScaleStep": "6px"`（保留 `"concentricStep": "6px"` 兼容若需）及 `"wellPadding": "3px"` + `"wellInset": "4px"`（`3px padding + 1px border`），使 JSON 令牌与 `14 - 3 - 1 = 10` 及 `cardPadding: 18px` / `plaquePadding: 14px` 在数学上互不冲突。

3. **`design/design-system.md`（L56-73）**：
   - 将 L60 公式修正为：
     $$R_{\text{inner}} = \max\big(8\text{px},\ R_{\text{outer}} - \text{padding} - \text{border}\big)\quad(\text{其中 L1/L2/L3 容器 } \text{border} = 1\text{px})$$
   - 在 L62「步长约定」中明确区分**「视觉容器规格阶梯」**与**「转角贴合计算」**：
     - 独立容器规格采用 `-6px` 级差（`--r-sheet: 32px` → `--r-card: 26px` → `--r-plaque: 20px` → `--r-well: 14px` → `--r-xs: 8px`）；
     - 当内嵌子控件贴近外框转角（如 `.hero-recovery-well` 于 `16px`/`14px` padding 内、`.seg-capsule__btn` 于 `3px` padding + `1px` border 内）时，必须以 `R_outer - padding - 1px` 计算真实同心圆角（如 `26 - 16 - 1 = 9px`、`14 - 3 - 1 = 10px`），L2 牌匾 `.focal-plaque` 应统一消费 `var(--r-plaque)`（`20px`）避免 `20px/22px` 双轨碰撞；
   - 将 L70 的 `匹配 14px --r-well 内缩 3px padding` 补全为 `匹配 14px --r-well 内缩 3px padding + 1px border（14 - 3 - 1 = 10px）`。

（注：跨文件落地时，后续可顺带将 `agent.css` L197 `.focal-plaque` 的 `22px` 收敛为 `var(--r-plaque)`、`player.css` L219-221 的 `28px` 与 `navigation.css` L381/L421 的 `24px/12px` 按 `R_outer - padding - 1px` 对齐。）
- **设计师评估（采纳并落地）**：接受并精确落地同心曲率数学链收敛建议：1) 核实 base.css 中 L1/L2/L3 容器均带有 1px 边框，且 bookshelf.css .hero-recovery-well 已使用 calc(var(--r-card) - var(--hero-pad) - 1px)，而 tokens.css、design-tokens.json 与 design-system.md 原先遗漏 1px 边框并将「-6px 容器规格阶梯」与「物理同心内缩」混述；2) 仅在限定允许文件内补充 --vessel-border / vesselBorder / vesselScaleStep / wellPadding 并将公式与文档修正为 R_inner = max(8px, R_outer - padding - border)，严格保持三档材质 0px 布局恒定与三级同心光学架构；3) 其余允许文件（LiquidGlassDefs.tsx、navigation-comparison.md、information-architecture.md）经核查无曲率数学矛盾，未做无效修改；agent.css / player.css / navigation.css 越出本轮允许编辑范围，保留至跨文件落地轮次处理。
- **落地结果**：prototype/src/styles/tokens.css (:root L51-56, added --vessel-border: 1px and clarified tier-scale vs strict nested concentric corner formula comments); design/design-tokens.json (spacing L263-273, added vesselBorder, vesselScaleStep, wellPadding alongside concentricStep and wellInset); design/design-system.md (L60-64, L72, L100, updated concentric formula to R_inner = max(8px, R_outer - padding - border), distinguished vessel tier scale from corner-fitting calculation, and aligned 14px - 3px - 1px = 10px documentation)

## 第 032 轮 · [同心曲率审计] 多功能球快捷菜单 (.orb-menu 24px) 与内部音频凹槽 (.orb-audio-well) 同心度
- **审查文件**：`prototype/src/components/Icons.tsx`, `prototype/src/components/BottomNavigation.tsx`, `prototype/src/styles/navigation.css`
- **独立审查发现（medium）**：在 navigation.css（第 376–495 行）中，.orb-menu 及其内部 .orb-audio-well、.orb-well-action 与底部 .seg-capsule 存在两处同心曲率失配：
1. 【显著失配】.orb-audio-well（L420-422）为 border-radius: 12px; padding: 10px;（且 .lg-well 含 1px border），按同心公式 R_inner = R_outer - padding（计入边框为 12 - 1 - 10 = 1px，不计边框为 12 - 10 = 2px），但其内部双操作钮 .orb-well-action（L481-483）却使用了 border-radius: 8px;，与理论同心半径偏差 6~7px，导致按钮四角与凹槽四角之间出现对角间隙外鼓的“双圆角挤压”视觉瑕疵（同期顶部 .book-cover--xs 在 base.css L685 为 border-radius: 10px，同样在 12px 凹槽+10px 内边距下呈非同心）。
2. 【次级失配】.orb-menu（L381-382）为 border-radius: 24px; padding: 12px;，内推同心半径为 12px（计入 1px border 为 11px），与 .orb-audio-well（12px）和 .orb-menu__item（L520，12px）基本一致，但底部的透彩质感分段胶囊 .seg-capsule.lg-well（定义于 agent.css L503）继承了 border-radius: var(--r-well)（14px），比 24px - 12px = 12px 多出 2px，导致菜单底角与分段胶囊外角曲率不完全平行。
另外，Icons.tsx（整数 snap 与光学描边补偿）及 BottomNavigation.tsx（280ms 长按/右键菜单、无内套蓝球单晶球体与无障碍属性）在各自维度表现良好。
- **改进建议**：在 prototype/src/styles/navigation.css 中做如下精确同心收敛（保持 .orb-menu 24px 外圆角与三档 Liquid Glass 0px 几何不变）：
1. .orb-menu（L382）：将 padding: 12px; 调整为 padding: 10px;（24px - 10px = 14px = var(--r-well)，使底部的 .seg-capsule 14px 与上方的 .orb-audio-well 均与 .orb-menu 24px 外角严格同心）。
2. .orb-audio-well（L421-422）：将 border-radius: 12px; padding: 10px; 调整为 border-radius: var(--r-well); padding: 8px;（即 14px 圆角 + 8px 内边距，既保持 38px 小封面四周充足呼吸感，又统一了凹槽层级 token）。
3. .orb-well-action（L483）：将 border-radius: 8px; 调整为 border-radius: 6px;（严格满足 14px - 8px = 6px 同心曲率，消除对角缝隙挤压；或若需保留 --r-xs: 8px 按钮圆角，也可对应将 .orb-audio-well 内边距收紧为 padding: 6px;，同样满足 14px - 6px = 8px）。
- **设计师评估（采纳并落地）**：经核查 tokens.css、base.css、agent.css 与 navigation.css：.orb-menu 原先 24px 圆角配 12px 内边距仅内推 12px（计入 1px 边框为 11px），与底部 .seg-capsule.lg-well 的 var(--r-well)（14px）存在 2px 曲率错位；同时 .orb-audio-well 原先 12px 圆角 + 10px 内边距（理论内半径 2px，计边框 1px）包裹 8px 圆角的 .orb-well-action，确存在对角双圆角挤压失配。将 .orb-menu padding 收敛为 10px（24 - 10 = 14px = var(--r-well)），使上部的 .orb-audio-well（统一使用 var(--r-well) 即 14px）与底部的 .seg-capsule（14px）均与外框 24px 保持同心平行；并将 .orb-audio-well padding 调整为 8px（与自身 gap: 8px 一致，形成 10px -> 8px -> 6px 的递进嵌套节奏，且保持 216px 内宽使双按钮单行排版充裕），同时将 .orb-well-action 圆角收敛为 6px（14 - 8 = 6px），消除对角缝隙挤压。改动完全保持三档 Liquid Glass 0px 几何恒定、纯晶无色功能球与三级同心光学体系，且仅涉及允许文件 prototype/src/styles/navigation.css。
- **落地结果**：prototype/src/styles/navigation.css (.orb-menu L382 padding: 12px -> 10px; .orb-audio-well L421-422 border-radius: 12px -> var(--r-well), padding: 10px -> 8px; .orb-well-action L483 border-radius: 8px -> 6px)

## 第 033 轮 · [同心曲率审计] 空书架卡片、发现页卡片与听书页卡片内部按钮圆角协调性
- **审查文件**：`prototype/src/components/BookshelfScreen.tsx`, `prototype/src/styles/bookshelf.css`, `prototype/src/data/mockData.ts`
- **独立审查发现（medium）**：经核查 prototype/src/styles/bookshelf.css、BookshelfScreen.tsx 与 Agent (agent.css/base.css) / 播放器 (player.css) 的同心圆角体系，发现 .glass-vessel-card (border-radius: var(--r-card) = 26px，1px .lg-surface 边框) 在空书架、发现页与听书页卡片的内部按钮及内边距上存在 3 处同心曲率断层：
1. 空书架卡片全宽按钮退化为全胶囊：BookshelfScreen.tsx L207-227 的 .empty-state-card 继承 .glass-vessel-card (26px) 并在 bookshelf.css L495 设置 padding: 28px 20px。其内部 .empty-actions 中的 .btn-ink.btn-full 与 .btn-well.lg-well.btn-full (height: 40px) 因 base.css L887-890 仅对 .focal-plaque .btn-full 覆盖了 border-radius: var(--r-well) (14px)，导致在书架空态卡片内仍沿用 base.css L839 的 border-radius: var(--r-pill) (等效 20px 圆角)，20px 饱满胶囊底角嵌套在 26px 卡片角且水平(20px)/底边(28px)留白不等，产生同心挤压与视觉外鼓。
2. 发现页卡片与听书页卡片底角 CTA 未同心收敛：BookshelfScreen.tsx L89-103 (发现页 .glass-vessel-card > .btn-ink) 与 L152-180 (听书页 .glass-vessel-card > .card-action-row > .btn-ink) 均紧贴 26px 外框左下角 (padding: 16px)，按钮高 36px 却保持 var(--r-pill) (18px 视觉半径)，按 R_outer - pad - border = 26 - 16 - 1 = 9px（或参考 agent.css L246-250 / player.css L373 统一的 --r-well 14px）而言，18px 胶囊圆角大于容器内角曲率，与 Agent .focal-card__actions / 播放器 .console-action-pill 统一收敛至圆角矩形的原则不一致。
3. 凹槽对比：hero 卡片底部的 .hero-recovery-well (bookshelf.css L249) 已正确使用 calc(var(--r-card) - var(--hero-pad) - 1px) (默认 9px / 360x800 下 11px)，.well-progress (base.css L893-900) 为 6px 高细轨使用 99px（等效 3px）亦无冲突，唯独上述 3 张 .glass-vessel-card 的主按钮与空态内边距尚未纳入同心规则。
- **改进建议**：在 prototype/src/styles/bookshelf.css 中为 .glass-vessel-card 内部按钮与空态卡片边距补齐同心约束（保持三档 Liquid Glass 零几何偏移，仅微调内角曲率与空态底边/侧边留白）：
1. 规范 .empty-state-card (bookshelf.css L489-496) 侧边与底边内边距与 .glass-vessel-card (16px) 对齐，保留顶部呼吸空间：将 `padding: 28px 20px;` 调整为 `padding: 26px 16px 16px;`。
2. 在 bookshelf.css 中 .glass-vessel-card 区块（L87 后）补充卡片级 CTA 同心圆角规则，与 agent.css L246-250 (.focal-plaque .btn-full / .focal-card__actions) 及 player.css L373 (.console-action-pill) 保持同一套 var(--r-well) (14px) 按钮语言（若需严格遵循 26 - 16 - 1 数学外减则可用 `calc(var(--r-card) - 12px)` = `var(--r-well)` 即 14px，兼顾 40px 按钮饱满度与同心协调）：
```css
.glass-vessel-card .btn-full,
.glass-vessel-card .card-action-row .btn-ink,
.glass-vessel-card > .btn-ink {
  border-radius: var(--r-well);
}
```
（可选进一步统一：若希望发现页与听书页卡片底部的主操作视觉重心与空书架卡片完全一致，可在 BookshelfScreen.tsx L95 及 L176 的 `.btn-ink` 上追加 `btn-full` 或保持当前左对齐宽度的同时通过上述 CSS 统一收敛至 `var(--r-well)`。）
- **设计师评估（采纳并落地）**：经核查 bookshelf.css、BookshelfScreen.tsx 与 base.css/agent.css/player.css 的同心圆角规则：1) .empty-state-card 原先 padding: 28px 20px 与 .glass-vessel-card 的 16px 边距不一致，且内部 40px 高 .btn-full 沿用 var(--r-pill) (20px) 在 26px 卡片内形成外鼓；2) 发现页 .glass-vessel-card > .btn-ink 与听书页 .glass-vessel-card .card-action-row .btn-ink 也沿用全胶囊圆角，未与 Agent (.focal-plaque .btn-full / .focal-card__actions) 及播放器 (.console-action-pill) 的 var(--r-well) (14px) 统一。现将 .empty-state-card 侧底留白对齐至 16px（padding: 26px 16px 16px），并将空书架全宽按钮及发现/听书卡片底部 CTA 收敛为 var(--r-well)，同时保持 .hero-showcase 封面旁紧凑胶囊与三档 Liquid Glass 几何不变。
- **落地结果**：prototype/src/styles/bookshelf.css: L93-97 added `.glass-vessel-card .btn-full, .glass-vessel-card .card-action-row .btn-ink, .glass-vessel-card > .btn-ink { border-radius: var(--r-well); }`; L501 updated `.empty-state-card` padding from `28px 20px` to `26px 16px 16px`

## 第 034 轮 · [同心曲率审计] Agent 底部一体式输入胶囊 (.unified-input-pill) 与内部发送圆钮同心贴合
- **审查文件**：`prototype/src/components/AgentSheet.tsx`, `prototype/src/styles/agent.css`
- **独立审查发现（medium）**：对 `prototype/src/components/AgentSheet.tsx`（L655–686）与 `prototype/src/styles/agent.css`（L595–647、L695–697）结合全局盒模型（`base.css` L10–14 `box-sizing: border-box` 及 L445–450 `.lg-plaque` 的 `border: 1px solid var(--lg-border)`）进行同心曲率审计，发现两处几何偏心瑕疵：

1. **标准视口存在 1px 同心偏移（`agent.css` L595–602、L632–642）**：
   - `.unified-input-pill` 挂载了 `.lg-plaque`，拥有 `1px` 边框与 `box-sizing: border-box`，因此 `height: 46px` 的外圆弧半径为 `23px`、内净高（padding-box）为 `44px`（内圆弧半径 `22px`），内外圆弧圆心均位于 `(right - 23px, top + 23px)`。
   - 右侧 `.unified-input-pill__send` 为 `34px × 34px`（半径 `17px`），在 `44px` 内净高垂直居中时，距内边框上下边距为 `(44 - 34) / 2 = 5px`（距外沿 `6px`）；但 `padding-right: 6px` 使按钮距内边框右侧为 `6px`（距外沿 `7px`），圆心横坐标落于 `right - 1 - 6 - 17 = right - 24px`，相对胶囊右端圆心向内偏心 `1px`（上下内隙 `5px` vs 右侧内隙 `6px`）。

2. **360×800 紧凑视口存在 3px 严重偏心（`agent.css` L695–697）**：
   - `[data-viewport='360x800'] .unified-input-pill` 将胶囊高度缩减为 `height: 42px`（外圆弧半径 `21px`，内净高 `40px`，内圆弧半径 `20px`，圆心位于 `right - 21px`），但未同步调整 `padding-right: 6px` 与 `.unified-input-pill__send` 的 `34px × 34px` 尺寸。
   - 结果导致发送圆钮上下内隙仅 `(40 - 34) / 2 = 3px`（距外沿 `4px`），而右侧内隙仍为 `6px`（距外沿 `7px`），圆心仍停留在 `right - 24px`，相对胶囊半圆中心横向偏心达 `3px`，形成明显的右宽上下窄 2:1 不对称压迫感。

（注：三档 Liquid Glass 切换均使用统一 `1px` 边框，修复后在 Real / Natural / Soft 下仍保持 0px 尺寸漂移。）
- **改进建议**：在 `prototype/src/styles/agent.css` 中做两处精确几何同心修正（`AgentSheet.tsx` 无需改动 DOM 结构）：

1. **标准视口（`agent.css` L597）**：将 `.unified-input-pill` 的 `padding-right` 从 `6px` 调整为 `5px`：
   ```css
   .unified-input-pill {
     height: 46px;
     padding: 0 5px 0 10px;
     border-radius: var(--r-pill);
     display: flex;
     align-items: center;
     gap: 6px;
   }
   ```
   修正后计算：`1px (border) + 5px (padding-right) = 6px` 外沿距，`23px - 6px = 17px` 半径，发送圆钮（`34×34`）上下右三侧内隙严格同为 `5px`（外隙同为 `6px`），圆心精确重合于 `(right - 23px, top + 23px)`。

2. **360×800 紧凑视口（`agent.css` L695–697）**：在保持按钮体量协调的前提下，将发送圆钮同步收敛为 `32px × 32px`（与左侧 `.unified-input-pill__mic` 一致，半径 `16px`）并将 `padding-right` 设为 `4px`（外沿距 `1 + 4 = 5px`，`21 - 5 = 16px` 半径）：
   ```css
   [data-viewport='360x800'] .unified-input-pill {
     height: 42px;
     padding: 0 4px 0 9px;
   }

   [data-viewport='360x800'] .unified-input-pill__send {
     width: 32px;
     height: 32px;
   }
   ```
   修正后计算：`40px` 内净高对应上下右三侧内隙严格同为 `4px`（外隙同为 `5px`），圆心精确重合于 `(right - 21px, top + 21px)`，彻底消除 3px 偏心。
- **设计师评估（采纳并落地）**：审查意见中的几何计算准确：.unified-input-pill 挂载 .lg-plaque（base.css L445-448 含 1px 边框且全局 box-sizing: border-box）。标准视口 46px 高度（内净高 44px、外半径 23px）下将 padding-right 从 6px 改为 5px 后，34×34 发送圆钮的上下右三侧内隙严格统一为 5px（外隙 6px），圆心与胶囊右端圆心完全重合；360×800 紧凑视口 42px 高度（内净高 40px、外半径 21px）下将 padding 调整为 0 4px 0 9px 并同步将发送圆钮收敛为 32×32（与左侧语音圆钮等大），三侧内隙严格统一为 4px（外隙 5px），彻底消除 3px 横向偏心，且不破坏三档 Liquid Glass 0px 布局恒定与三级同心光学规范。
- **落地结果**：prototype/src/styles/agent.css: .unified-input-pill (L595-602, padding-right 6px -> 5px); [data-viewport='360x800'] .unified-input-pill & .unified-input-pill__send (L695-703, padding: 0 4px 0 9px and send button 32px x 32px)

## 第 035 轮 · [同心曲率审计] 播放器子抽屉 (.player-subsheet) 内选项网格与角色卡片同心曲率
- **审查文件**：`prototype/src/components/PlayerScreen.tsx`, `prototype/src/styles/player.css`, `prototype/src/App.tsx`, `prototype/src/styles/base.css`
- **独立审查发现（medium）**：1. 选项按钮外框与抽屉同心关系：`.player-subsheet`（`player.css:418`）顶部圆角 `var(--r-sheet)`（`32px`）、边框 `1px`，`.subsheet-body`（`player.css:428`）左右内边距 `var(--page-px)`（`18px`，`360x800` 下 `base.css:1044` 为 `15px`）、底部内边距 `24px`（扣除底部 `9px` 的 `.android-home-pill` 占位后余 `15px` 视觉留白）。据此推算 `.choice-pill` 理想同心圆角约为 `32 - 18 - 1 = 13px`（底部贴合 `.device-screen` `36px` 圆角下 `36 - 24 = 12px` ~ `36 - 19 = 17px`），当前 `.choice-pill`（`player.css:463-468`）高 `42px`、`border-radius: var(--r-well)`（`14px`，占高比 1/3）与抽屉外框比例基本协调。
2. 角色/队列卡片内按钮同心曲率失配（主要瑕疵）：同处于 `.player-subsheet` 内的 `.focal-plaque`（`PlayerScreen.tsx:524, 615`，样式在 `agent.css:196-202`）外圆角为 `22px`、边框 `1px`、内边距 `14px`，严格同心公式 `R_inner = 22 - 14 - 1 = 7px`（接近 `var(--r-xs)` `8px`），但 `base.css:887-890` 对 `.focal-plaque .btn-well.btn-full`（`PlayerScreen.tsx:584`「让 Agent 匹配其他声线」）强制使用 `border-radius: var(--r-well)`（`14px`），比理论同心半径大出一倍（`+7px`），导致按钮四角与卡片 `22px` 转角产生视觉挤角（对比 `player.css:219-222` `.player-console` 严格遵守 `28 - 14 = 14px`）。
3. 选中态光学内高光残留与反馈缺失：`player.css:470-474`（`.choice-pill.is-selected`）与 `player.css:500-504`（`.cast-tab-pill.is-selected`）复用了 `.lg-plaque`（`base.css:445-450`）的 `box-shadow: var(--lg-plaque-rim), ...`，但选中态仅覆写 `background: var(--ink-cta)` 与 `border-color: transparent` 而未重置 `box-shadow`（`base.css:1016-1022` `.pill-select-btn.is-selected` 与 `player.css:539-545` `.lock-toggle-pill.is-locked` 均显式置 `box-shadow: none`），导致浅色 Real/Natural 模式下深色按钮顶边残留 `--lg-plaque-rim` 的亮白/青色内描边；同时 `.choice-pill` 缺少 `font-variant-numeric: tabular-nums`（用于 `0.8x`~`1.8x` 对齐）及 `:active` 微缩反馈。
4. 语速网格末行孤立缺角：`PlayerScreen.tsx:45` `SPEEDS = [0.8, 1.0, 1.2, 1.5, 1.8]` 为 5 项，在 `.choice-grid`（`player.css:457-461` `repeat(2, 1fr)`）下第 3 行仅左侧有 `1.8x`、右侧留空，破坏了抽屉底部左右对称的同心角落地基。
- **改进建议**：1. 修复角色卡片全宽按钮同心半径（`prototype/src/styles/base.css:887-890`）：
   将 `.focal-plaque .btn-ink.btn-full, .focal-plaque .btn-well.btn-full` 的 `border-radius: var(--r-well);` 调整为 `border-radius: var(--r-xs);`（`8px`，贴合 `22px - 14px - 1px = 7px` 的真实同心内曲率，0px 布局尺寸变化）。
2. 修复选项与角色标签选中态边缘高光残留并补齐触感与数字对齐（`prototype/src/styles/player.css:463-504`）：
   - 为 `.choice-pill` 增加 `font-variant-numeric: tabular-nums;` 与 `transition: background var(--dur-fast) ease, color var(--dur-fast) ease, border-color var(--dur-fast) ease, box-shadow var(--dur-fast) ease, transform var(--dur-fast) var(--ease-snappy);` 及 `.choice-pill:active { transform: scale(0.97); }`。
   - 为 `.choice-pill.is-selected`（`player.css:470-474`）和 `.cast-tab-pill.is-selected`（`player.css:500-504`）补充 `box-shadow: var(--ink-cta-shadow);`（或 `box-shadow: none;`），消除 `--lg-plaque-rim` 亮白内线残留。
3. 补齐语速网格底部同心对称性（`prototype/src/styles/player.css:463` 附近）：
   新增 `.choice-pill:last-child:nth-child(odd) { grid-column: 1 / -1; }`，在不增删任何业务语速档位的前提下让末行 `1.8x` 横跨两列，使抽屉底部左右圆角与 `.subsheet-body` 边距完全对称贴合。
- **设计师评估（采纳并落地）**：经逐项核验后采纳并落地：1) `.focal-plaque` 为 `22px` 外圆角、`14px` 内边距与 `1px` 边框，理论同心内半径为 `7px`，`base.css:887-890` 将 `.focal-plaque .btn-well.btn-full` 收口至 `var(--r-xs)`（`8px`），消除 `14px` 圆角挤角且 0px 布局变化（注：`agent.css:246` 不在允许编辑白名单内，其 `.focal-plaque .btn-ink.btn-full` 保持未动，不影响 `.player-subsheet` 内的 `.btn-well.btn-full` 生效）；2) `.choice-pill.is-selected` 改用 `box-shadow: var(--ink-cta-shadow)`，`.cast-tab-pill.is-selected` 因位于 `overflow-x: auto` 横向容器内改用 `box-shadow: none` 避免阴影裁切并消除 `--lg-plaque-rim` 内高光残留，同时为两者补齐与 `.lock-toggle-pill` 一致的 `:active` 微缩反馈与 `.choice-pill` 的 `tabular-nums` 对齐；3) `.choice-pill:last-child:nth-child(odd)` 使 5 项语速网格末行 `1.8x` 横跨两列，保持抽屉底部左右同心对称且 4 项定时网格不受影响。三档透彩 0px 布局恒定。
- **落地结果**：prototype/src/styles/base.css:887-890 (.focal-plaque .btn-ink.btn-full, .focal-plaque .btn-well.btn-full -> border-radius: var(--r-xs)); prototype/src/styles/player.css:463-531 (.choice-pill tabular-nums/transition/:active/last-odd full-span, .choice-pill.is-selected box-shadow: var(--ink-cta-shadow), .cast-tab-pill transition/:active, .cast-tab-pill.is-selected box-shadow: none)

## 第 036 轮 · [边框与发丝线] 浅深模式下 1px 玻璃描边与发丝分割线透明度统一校准
- **审查文件**：`prototype/src/styles/tokens.css`, `prototype/src/components/LiquidGlassDefs.tsx`, `design/design-tokens.json`, `design/design-system.md`, `design/navigation-comparison.md`, `design/information-architecture.md`
- **独立审查发现（medium）**：针对 `prototype/src/styles/tokens.css`、`prototype/src/components/LiquidGlassDefs.tsx`、`design/design-tokens.json`、`design/design-system.md`、`design/navigation-comparison.md`、`design/information-architecture.md` 审查【边框与发丝线】维度，发现两处真实细节瑕疵：

1. **暗色 Real 档 `--lg-border` 透明度显著偏高，形成粗重亮框且破坏暗夜三档阶梯**：
   - `tokens.css` 中 `--divider`（浅 `rgba(17, 22, 32, 0.075)` L115 / 深 `rgba(255, 255, 255, 0.085)` L174）与 `--divider-strong`（浅 `0.13` L116 / 深 `0.15` L175）在 L1/L2 面板及阅读器纯色底上的发丝分隔均克制细腻；浅色 Real/Natural 档在 `--lg-border`（`0.76` L221 / `0.70` L263）基础上于 `--lg-shadow` 前置 `0 0 0 0.5px rgba(18, 36, 68, 0.08)`（L228）与 `0 0 0 0.5px rgba(20, 36, 66, 0.07)`（L268）冷墨极细外廓，Soft 档用 `rgba(18, 24, 36, 0.075)`（L301），浅色三档边缘界定柔和无脏线。
   - 但在暗色模式下，`--lg-border` 梯度出现明显断崖跳变：Soft 档为 `rgba(210, 230, 255, 0.075)`（L316）、Natural 档为 `rgba(210, 230, 255, 0.12)`（L283），而 `[data-glass='real'][data-mode='dark']` 却跃升至 `rgba(220, 238, 255, 0.26)`（L243）——达到 Natural 档的 **2.17 倍**、Soft 档的 **3.47 倍**，甚至与 `@media (prefers-contrast: more)` 暗色 `--divider`（`0.26`，L410）同强，且远高于 `--divider-strong`（`0.15`）与 `--droplet-border`（`0.16`，L198）。
   - 因 `base.css:447` 的 L2 `.lg-plaque` 直接复用 `1px solid var(--lg-border)`，L1 `.lg-surface`/`.lg-surface-sheet` 还叠加 `--lg-meniscus`（顶沿 `0.34`，L245）与 `--lg-caustic-opacity: 0.66`（L250），`0.26` 描边在 `#0A0F17`–`#17263D` 深底上对浮层、内牌匾及 `.rack-item__audio-badge` / `.multifunc-orb__tucked-cap` 等微圆标形成偏硬亮框。

2. **`tokens.css` 与 `design/design-tokens.json`、`design/design-system.md` 光学描边/填充令牌存在多处漂移**：
   - `design-tokens.json` 中 `liquidGlass.real.light.border` 仍为 `rgba(255, 255, 255, 0.68)`（L149，vs `tokens.css` L221 `0.76`），`real.dark.border` 为 `rgba(255, 255, 255, 0.20)`（L163，vs L243 `rgba(220, 238, 255, 0.26)`），`natural.dark.border` 为 `rgba(255, 255, 255, 0.18)`（L200，vs L283 `rgba(210, 230, 255, 0.12)`），`soft.dark.border` 为 `rgba(255, 255, 255, 0.08)`（L237，vs L316 `rgba(210, 230, 255, 0.075)`）。
   - `design-tokens.json` 的 `liquidGlass.real.light.shadow`（L151）与 `liquidGlass.natural.light.shadow`（L188）遗漏了 `tokens.css` L228/L268 的 `0 0 0 0.5px` 外缘发丝阴影；此外 `real.light` / `real.dark` / `natural.dark` 的 `fill`、`sheetFill`、`plaqueFill`、`plaqueRim`、`causticOpacity` 在 `design-tokens.json` 与 `design-system.md`（L21-22）均未与 `tokens.css` 当前值完全同步。
   - `LiquidGlassDefs.tsx`、`navigation-comparison.md`、`information-architecture.md` 在边框与发丝线维度无缺陷。
- **改进建议**：在严格保持三档 0px 布局/盒模型不变、L1→L2→L3 三级同心体系、纯晶多功能球及阅读器零玻璃红线的前提下，执行如下外科手术式校准：

1. **收敛 `prototype/src/styles/tokens.css` 暗色 Real 档 `--lg-border`（L243）**：
   - 将 `[data-glass='real'][data-mode='dark']` 的 `--lg-border` 从 `rgba(220, 238, 255, 0.26)` 下调校准为 `rgba(215, 234, 255, 0.18)`（保持冷月光色调与 L1 `0.5px`/`1px` 晶莹切边，与 Natural 档 `0.12`、Soft 档 `0.075` 构成平滑的 `0.18 → 0.12 → 0.075` 暗夜光学梯次，同时避免压过 `--divider-strong` `0.15` 与 `--droplet-border` `0.16` 产生粗重亮框）。
   - 保留浅深模式 `--divider`（浅 `0.075` / 深 `0.085`）、`--divider-strong`（浅 `0.13` / 深 `0.15`）及浅色 Real/Natural `--lg-shadow` 前置 `0 0 0 0.5px` 冷墨外轮廓不变。

2. **1:1 同步 `design/design-tokens.json` 与 `design/design-system.md`**：
   - 更新 `design-tokens.json` 中 `liquidGlass.real.dark.border` 为 `"rgba(215, 234, 255, 0.18)"`、`liquidGlass.natural.dark.border`（L200）为 `"rgba(210, 230, 255, 0.12)"`、`liquidGlass.soft.dark.border`（L237）为 `"rgba(210, 230, 255, 0.075)"`、`liquidGlass.real.light.border`（L149）为 `"rgba(255, 255, 255, 0.76)"`。
   - 同步补齐 `design-tokens.json` `liquidGlass.real.light.shadow`（L151）与 `liquidGlass.natural.light.shadow`（L188）中与 `tokens.css` 一致的 `0 0 0 0.5px ...` 发丝轮廓阴影，并对齐 `tokens.css` 与 `design-tokens.json` / `design-system.md`（L21-22）中 Real / Natural 档的分层填充与焦散不透明度数值。
- **设计师评估（采纳并落地）**：1. 收敛暗色 Real 档 `--lg-border` 从 `rgba(220, 238, 255, 0.26)` 至 `rgba(215, 234, 255, 0.18)`，消除深底浮层、L2 内牌匾与微圆标上的粗重亮框，同时与 Natural 档 `0.12`、Soft 档 `0.075` 形成平滑的 `0.18 → 0.12 → 0.075` 暗夜光学梯次，不再压过 `--divider-strong`（`0.15`）与 `--droplet-border`（`0.16`），且三档保持 0px 布局与盒模型恒定。2. 将 `design/design-tokens.json` 与 `design/design-system.md` 中漂移的 `border`、`0 0 0 0.5px` 外缘发丝阴影、`fill/sheetFill/plaqueFill`、`plaqueRim`、`meniscusRimLight`、`saturate` 与 `causticOpacity` 1:1 同步至 `tokens.css` 现行基准。
- **落地结果**：prototype/src/styles/tokens.css ([data-glass='real'][data-mode='dark'] --lg-border L243 -> rgba(215, 234, 255, 0.18)); design/design-tokens.json (liquidGlass.real/natural/soft border, shadow, fill, meniscusRimLight, plaqueRim, causticOpacity, backdrop L140-241); design/design-system.md (Section 1 table L20-22)

## 第 037 轮 · [边框与进度贴合] 迷你播放条底部 2px 进度条与 22px 圆角底边的光学贴合细节
- **审查文件**：`prototype/src/components/Icons.tsx`, `prototype/src/components/BottomNavigation.tsx`, `prototype/src/styles/navigation.css`
- **独立审查发现（optimal）**：已逐行审查 `prototype/src/styles/navigation.css`、`prototype/src/components/BottomNavigation.tsx` 与 `prototype/src/components/Icons.tsx` 中迷你播放条底部进度条与 22px 圆角底边的几何及光学贴合细节：
1. **圆角几何与水平内缩**：`.mini-player`（`navigation.css` L16-33）外圆角 `border-radius: 22px`，叠加 `.lg-surface`（`base.css` L383）的 `1px` 边框后，内侧 padding-box 圆角半径为 `21px`，底部水平直线段起点位于内侧 `x = 21px` 处。当前 `.mini-player__progress-track`（`navigation.css` L193-203）已设置为 `left: 22px; right: 22px;`（比早期 18px 更进一步，已完全跨过 `21px` 圆角切点并留出 `1px` 安全余量；在 `y = 2px~4px` 高度处距离圆角内弧边缘超过 `10px`），彻底避免进度条两端触碰或戳破 `22px` 圆角弧线及 `--lg-meniscus` 底部弧形高光，在 Scheme A、Scheme B 及 `360x800` 紧凑视口下均保持严谨贴合。
2. **垂直韵律与玻璃下沿融合**：`.mini-player` 高度 `--mini-player-h: 58px`（内高 `56px`），内部 `.book-cover--xs`（`38px`）垂直居中后底边距内边框 `9px`；进度条设置 `bottom: 2px; height: 2px;`，上方与封面保留 `5px` 呼吸间距，下方与 `1px` `--lg-border` 之间保留 `2px` 玻璃底唇缓冲。轨道采用 `background: var(--divider)`（Light `0.075` / Dark `0.085`）与 `border-radius: 99px; overflow: hidden;`，与三档 Liquid Glass（Real / Natural / Soft）的折射弯月面自然融合而不生硬；填充条 `.mini-player__progress-fill`（L205-210）使用 `var(--ink-cta)` 与 `99px` 胶囊端头，并在 `BottomNavigation.tsx` L343-348 以 `Math.min(100, Math.max(4, progressRatio * 100))` 保证最小 4% 完整圆角形态及 `aria-hidden="true"` 语义克制。
3. **层叠与跨档一致性**：`navigation.css` 在 `main.tsx` 中位于 `base.css` 之后，`.mini-player__progress-track` 继承 `.lg-surface > *` 的 `z-index: 2`（稳居 `::before` 折射层 `z-index: 0` 与 `::after` 焦散层 `z-index: 1` 之上）且保持 `position: absolute` 与 `pointer-events: none`，三档玻璃切换保持 0px 布局偏移。
- **改进建议**：Already optimal — preserve current design
- **设计师评估（审定最优（保持克制））**：独立审查确认当前【迷你播放条底部 2px 进度条与 22px 圆角底边的光学贴合细节】已处于最佳平衡状态，保持克制不做冗余改动以防过度设计。
- **落地结果**：Verified optimal — 保持当前高完成度实现

## 第 038 轮 · [书封边框细节] 书架封面硬壳高光内边与选中态外光圈之间的呼吸间隙
- **审查文件**：`prototype/src/components/BookshelfScreen.tsx`, `prototype/src/styles/bookshelf.css`, `prototype/src/data/mockData.ts`
- **独立审查发现（medium）**：在 `prototype/src/styles/bookshelf.css` 第 395-397 行中，选中态书封通过 `.rack-item.is-selected .book-cover { box-shadow: var(--cover-shadow-selected); }`（引用 `tokens.css` 第 126-130 行浅色与第 185-189 行深色定义）绘制外圈，存在 3 处在不同底色下可感知的微距瑕疵：
1. **伪透明 2px 间隔环在非纯色丝绸/光晕底色上产生“贴纸描边感”且发生蓝色渗色**：`--cover-shadow-selected` 第一层使用固定半透明实色 `0 0 0 2px rgba(246, 249, 253, 0.88)`（浅色）与 `0 0 0 2px rgba(10, 15, 23, 0.90)`（深色）模拟 2px 呼吸间隙。但书架底图（`App.tsx` 第 482-512 行 `.silk-backdrop` 与 `.cover-aura-glow`）在 `book-rack-grid` 区域呈 `#C8DDF4` / `#BED6F0` 蓝调丝带与各书专属光晕（如《长安十二时辰》暖赭 `#7C3E32/#B38754`、《深空余烬》暮紫 `#7A5B94`）渐变，并非纯 `#F6F9FD` 或 `#0A0F17`。浅色模式下固定泛白 2px 环在深蓝丝带与暖色光晕上会显出明显的粉白抠图边；同时因 `0.88`/`0.90` 不透明环叠压在同源 `0 0 0 3.5px` 蓝/冰蓝环之上，约 10%~12% 的蓝色直接渗入 2px 呼吸间隙使其发灰发蓝。
2. **深色模式底边暗色内 bevel 与暗色 2px 环粘连**：`base.css` 第 676-679 行 `.book-cover::after` 硬壳底边为 `inset 0 -1px 0 rgba(0, 0, 0, 0.24)`，当深色封面（如 `mockData.ts` 中 `mysteries` `#3D2E2A`、`changan` `#241B19`、`dune` `#242936`）叠加 `rgba(10, 15, 23, 0.90)` 2px 环时，书封底缘与暗色间隔环融成一团较宽的黑沟，与顶部 `rgba(255, 255, 255, 0.22)` 高光内边形成上下呼吸间隙不均。
3. **非整像素 1.5px 外环厚度（`3.5px - 2px`）**：`0 0 0 3.5px` 在 1x DPR 或桌面缩放预览下易产生四边 1px/2px 不对称栅格化；而 `bookshelf.css` 第 399-404 行 `@media (forced-colors: active)` 已验证 `.book-cover` 使用原生 `outline + outline-offset: 2px` 可精确贴合 `4px 11px 11px 4px` 非对称硬壳圆角且保持真正透明间隙。
- **改进建议**：在 `prototype/src/styles/bookshelf.css` 第 395-404 行将选中态呼吸间隙与蓝/冰蓝外环改为真正的透明 `outline-offset: 2px` + 整像素 `2px` 同心外环（保留 `box-shadow` 仅负责悬浮投影与柔和色晕，且 0px 布局偏移）：

```css
.rack-item .book-cover {
  outline: 2px solid transparent;
  outline-offset: 2px;
  transition:
    box-shadow var(--dur-normal) var(--ease-spring),
    outline-color var(--dur-normal) var(--ease-spring);
}

[data-mode='light'] .rack-item.is-selected .book-cover {
  box-shadow:
    0 16px 30px -8px rgba(18, 36, 68, 0.30),
    0 4px 12px -2px rgba(37, 99, 235, 0.16);
  outline-color: rgba(37, 99, 235, 0.68);
}

[data-mode='dark'] .rack-item.is-selected .book-cover {
  box-shadow:
    0 18px 34px -8px rgba(0, 0, 0, 0.68),
    0 0 18px -4px rgba(114, 174, 255, 0.24);
  outline-color: rgba(114, 174, 255, 0.78);
}

@media (forced-colors: active) {
  [data-mode] .rack-item.is-selected .book-cover {
    outline: 2px solid Highlight;
    outline-offset: 2px;
  }
}
```

效果说明：
1. 2px 呼吸间隙完全透明，无论底色处于冷蓝丝带、暖赭/暮紫光晕或深/浅模式，均由真实背景自然透出，彻底消除粉白贴纸边、黑沟粘连与 12% 蓝环渗色；
2. 整像素 `2px` `outline` 严格沿 `.book-cover--shelf` 的 `4px 11px 11px 4px` 同心外扩至 `6px 13px 13px 6px`，且与 `.rack-item__select-btn:focus-visible`（`outline-offset: 5px`）分属不同节点互不覆盖，同时通过 `[data-mode] .rack-item.is-selected .book-cover` 对齐权重保证 `forced-colors: active` 正常生效。
- **设计师评估（采纳并落地）**：采纳独立审查意见：原实现通过 --cover-shadow-selected 的半透明实色内环（rgba(246,249,253,0.88) / rgba(10,15,23,0.90)）叠压 3.5px 蓝环模拟 2px 呼吸间隙，在 .silk-backdrop 与 .cover-aura-glow 的冷蓝丝带及暖色光晕上会产生贴纸描边感与蓝环渗色，深色模式下还会与 .book-cover::after 底部 0.24 黑边粘连，且 1.5px 非整像素外环在 1x DPR 下易出现栅格化不均。现改为 .rack-item .book-cover 使用真正透明的 outline-offset: 2px 呼吸间隙与整像素 2px outline（box-shadow 仅保留悬浮投影与柔和色晕），并同步对齐 [data-mode] .rack-item.is-selected .book-cover 在 forced-colors: active 下的选择器权重。该微调不改变盒模型尺寸（三档 0px 布局恒定），与外层 .rack-item__select-btn:focus-visible（outline-offset: 5px）节点分离互不覆盖，且仅修改允许文件 prototype/src/styles/bookshelf.css。
- **落地结果**：prototype/src/styles/bookshelf.css lines 395-422 (.rack-item .book-cover, [data-mode='light'|'dark'] .rack-item.is-selected .book-cover, @media (forced-colors: active) [data-mode] .rack-item.is-selected .book-cover)

## 第 039 轮 · [输入框边框细节] Agent 输入胶囊默认边框、悬停态与聚焦态边框高光平滑过渡
- **审查文件**：`prototype/src/components/AgentSheet.tsx`, `prototype/src/styles/agent.css`
- **独立审查发现（medium）**：对 prototype/src/styles/agent.css (L595-647, L695-703) 与 prototype/src/components/AgentSheet.tsx (L655-686) 的微距检查发现以下真实瑕疵：
1. 聚焦与悬停边框光学反馈缺失：AgentSheet.tsx:656 使用 `<form className="unified-input-pill lg-plaque">`，但 agent.css:595-647 中完全未定义 `.unified-input-pill:hover` 与 `.unified-input-pill:focus-within` 样式；同时 `.unified-input-pill__field` (agent.css:624) 设置了 `outline: none;`，覆盖了 base.css:336-339 的全局 `:focus-visible` 焦点环，导致点击或键盘聚焦输入框时胶囊边框没有任何视觉提亮或聚焦提示。
2. 过渡属性缺少 box-shadow：`.unified-input-pill` 依赖 base.css:445-450 的 `.lg-plaque`（其 `transition` 仅包含 `background var(--dur-normal) ease, border-color var(--dur-normal) ease`），遗漏了对 `box-shadow` 的过渡声明；若后续补充聚焦光晕或高光提亮，会产生阴影跳变。
3. 跨三档玻璃材质默认边框与防双层粗框风险：在 `data-glass="soft"` 与深色 `natural/soft` 下 `--lg-border` 对比度极淡（tokens.css:283, 301, 316 为 `0.075`–`0.12`），而在浅色 `real/natural` 下 `--lg-border` 已是高透白边（`0.76`/`0.70`）。若在 `:focus-within` 上直接叠加 `outline` 或高不透明度外扩 `box-shadow`，或当用户 Tab 聚焦内部的 `.unified-input-pill__mic` / `.unified-input-pill__send`（继承 base.css:336 的 `2px` outline + `2px` offset，在 360x800 下外径达 40px 紧贴 42px 胶囊）时同时触发外框高亮，均会形成突兀的双层粗框。
- **改进建议**：在 prototype/src/styles/agent.css 的 `.unified-input-pill` 区块（L595 起）做如下定点外科优化（保持 `border-width: 1px` 恒定，三档玻璃 0px 布局偏移，且不产生双层粗框）：
1. 为 `.unified-input-pill` 补充包含 `box-shadow` 的平滑过渡，并在 `@media (hover: hover)` 下添加仅针对非聚焦态的轻量光学边框提亮：
```css
.unified-input-pill {
  height: 46px;
  padding: 0 5px 0 10px;
  border-radius: var(--r-pill);
  display: flex;
  align-items: center;
  gap: 6px;
  transition:
    background var(--dur-normal) ease,
    border-color var(--dur-fast) ease,
    box-shadow var(--dur-fast) ease;
}

@media (hover: hover) {
  .unified-input-pill:hover:not(:focus-within) {
    border-color: color-mix(in srgb, var(--focus-ring-color) 26%, var(--lg-border));
    box-shadow: var(--lg-plaque-rim), 0 8px 22px -8px rgba(15, 24, 42, 0.11);
  }
}
```
2. 为 `.unified-input-pill:focus-within`（且排除子按钮自身触发 `:focus-visible` 时的重叠双环）提供单层融边光学提亮，直接复用 tokens.css:113/172 已定义但未启用的 `--focus-ring-halo` 与 `--lg-plaque-rim`：
```css
.unified-input-pill:focus-within:not(:has(button:focus-visible)) {
  border-color: color-mix(in srgb, var(--focus-ring-color) 58%, var(--lg-border));
  box-shadow:
    var(--lg-plaque-rim),
    0 0 0 2px var(--focus-ring-halo),
    0 8px 22px -8px rgba(15, 24, 42, 0.12);
}

.unified-input-pill__mic:focus-visible,
.unified-input-pill__send:focus-visible {
  outline-offset: 1px;
}

@media (forced-colors: active) {
  .unified-input-pill:focus-within:not(:has(button:focus-visible)) {
    border-color: Highlight;
    box-shadow: 0 0 0 1px Highlight;
  }
}
```
（保留 `.unified-input-pill__field` 的 `outline: none`，由外层胶囊统一承接平滑单层光学高光，消除双层粗框。）
- **设计师评估（采纳并落地）**：经逐行核对 tokens.css、base.css、agent.css 与 AgentSheet.tsx，独立审查意见的 3 项发现均成立且修改方案精准克制：
1. 补齐光学过渡与悬停态反馈：`.lg-plaque`（base.css:445-450）的 transition 确实缺少 `box-shadow`；在 `.unified-input-pill` 补充 `background`、`border-color` 与 `box-shadow` 的平滑过渡，并在 `@media (hover: hover)` 下为非聚焦态添加 `color-mix(in srgb, var(--focus-ring-color) 26%, var(--lg-border))` 与轻量投影提亮，解决三档玻璃（尤其 soft 与暗色 natural）下无悬停光学反馈的问题。
2. 统一单层聚焦高光并消除双层粗框：`.unified-input-pill__field` 保留 `outline: none`，由外层胶囊通过 `.unified-input-pill:focus-within:not(:has(button:focus-visible))` 承接单层高光，复用 tokens.css 已定义的 `--focus-ring-color`、`--focus-ring-halo` 与 `--lg-plaque-rim`；当 Tab 聚焦内部语音/发送按钮时，外框光晕自动抑制且按钮 `outline-offset` 收敛为 `1px`（在 360×800 42px 高胶囊内 32px 按钮外径为 38px，与内壁留出余量不粘连）。
3. 兼顾高对比度与红线约束：补充 `@media (forced-colors: active)` 的 `Highlight` 聚焦态；`border-width` 保持 1px 恒定，三档玻璃布局 0px 偏移，未触及允许列表外的任何文件。
- **落地结果**：prototype/src/styles/agent.css (.unified-input-pill, @media (hover: hover), :focus-within, @media (forced-colors: active), and .unified-input-pill__mic/send:focus-visible at L595-678)

## 第 040 轮 · [滑块与轨道边框] 播放器光学进度槽 (.optical-scrubber__rail) 与液滴滑块边界融合
- **审查文件**：`prototype/src/components/PlayerScreen.tsx`, `prototype/src/styles/player.css`, `prototype/src/App.tsx`, `prototype/src/styles/base.css`
- **独立审查发现（low）**：1) 左端双层圆角裁切挤压与抗锯齿渗边（prototype/src/styles/player.css:250-274）：
- `.optical-scrubber__rail.lg-well`（player.css:250-256 + base.css:453-458）高度为 `6px`、带 `1px` 边框（内容内高仅 `4px`，内圆角半径 `2px`），且已设置 `border-radius: 99px; overflow: hidden;`。
- 然而 `.optical-scrubber__cached`（player.css:258-265）与 `.optical-scrubber__fill`（player.css:267-274）均在四角设置了 `border-radius: 99px;`。
- 在小百分比 `< 3%`（以 393px 视口内轨宽 ~327px、360px 视口 ~304px 计，约 `0~9.8px`；尤其在 `0% < width < 1.3%` 即 `< 4px` 时），CSS 圆角重叠收缩规则会将其四角半径等比压扁至 `width / 2 < 2px`，与父槽 `2px` 的左端半圆裁切不一致，导致左端出现新月形细缝/被掐尖的垂直窄条；同时即使在 `1.3%~3%` 区间，父槽、`cached`（`--divider-strong`）与 `fill`（`--ink-cta`）三层在 `left: 0` 处叠合同一 `border-radius: 99px` 弧线，易产生亚像素抗锯齿边缘灰晕渗色，且动态宽度变化时在 `overflow: hidden` 圆角边界上偶发 1px 角落毛刺。

2) 左端起点 `0%` 与 `< 2.2%` 滑块边界透底融合瑕疵（prototype/src/components/PlayerScreen.tsx:283-291 + prototype/src/styles/player.css:276-296 + prototype/src/styles/tokens.css:138,197）：
- 液滴滑块 `.optical-scrubber__knob.lg-droplet` 直径 `14px`、中心实心点 `6px`，位置按 `left: clamp(7px, ${playedPct}%, calc(100% - 7px))` 钳位。当 `0% < playedPct < ~2.2%`（填充宽度 `0~7px`）时，滑块停驻在 `left: 7px`（覆盖 `0~14px`），而 `.optical-scrubber__fill` 右端停在 `0~7px` 之间——尚未到达 `6px` 中心点或刚露在滑块左侧半透明液滴环（深色模式下 `--droplet-bg: rgba(255, 255, 255, 0.14)`，浅色模式下 `0.82`）正下方，透过无模糊的液滴外环可直接看到轨道左端内填充条的截断边界。

经检查 `App.tsx`、`base.css`、`tokens.css` 其余尺寸与三档透彩切档逻辑，无布局偏移问题，三级同心容器与纯净阅读画布均符合铁律。
- **改进建议**：在 `prototype/src/styles/player.css` 中做以下 0px 布局偏移的精细修整：

1. 将 `.optical-scrubber__cached` 与 `.optical-scrubber__fill` 的 `border-radius: 99px;` 改为 `border-radius: 0 99px 99px 0;`（仅右侧保留胶囊半圆，左端保持直角并完全交由父级 `.optical-scrubber__rail` 的 `overflow: hidden; border-radius: 99px;` 进行单次同心圆角裁切），彻底消除 `0%~3%` 区间左端圆角收缩掐尖与三层弧线抗锯齿渗边；同时在 `.optical-scrubber__rail` 增加 `transform: translateZ(0);`（或 `isolation: isolate;`）固化圆角合成层，避免播放推进动画期间 `overflow: hidden` 出现 1px 角部毛刺：
```css
.optical-scrubber__rail {
  position: relative;
  width: 100%;
  height: 6px;
  border-radius: 99px;
  overflow: hidden;
  transform: translateZ(0);
}

.optical-scrubber__cached {
  position: absolute;
  left: 0;
  top: 0;
  bottom: 0;
  background: var(--divider-strong);
  border-radius: 0 99px 99px 0;
}

.optical-scrubber__fill {
  position: absolute;
  left: 0;
  top: 0;
  bottom: 0;
  background: var(--ink-cta);
  border-radius: 0 99px 99px 0;
}
```

2. （可选微调，改善 `0%~2.2%` 滑块压边透底）在 `.optical-scrubber__knob` 上补充轻量内部微模糊 `backdrop-filter: blur(4px); -webkit-backdrop-filter: blur(4px);`（仅作用于 `14px` 局部滑块自身，不影响三档透彩全局布局尺寸），柔化 `0% < playedPct < 2.2%` 时填充条右端在液滴半透明环下方穿过的硬切边缘，提升滑块与轨道边界融合度。
- **设计师评估（采纳并落地）**：经独立评估，审查建议精准命中两处 0px 布局偏移的光学与渲染细节瑕疵，已全部采纳落地：1) 在 .optical-scrubber__rail (L250-L257) 补充 transform: translateZ(0) 固化圆角合成层，并将 .optical-scrubber__cached (L259-L266) 与 .optical-scrubber__fill (L268-L275) 改为 border-radius: 0 99px 99px 0，由父级槽体统一完成左端单次同心圆角裁切，消除 0%~3% 窄宽区间 CSS 圆角重叠收缩掐尖及三层弧线叠加导致的抗锯齿渗边与 1px 角部毛刺；2) 在 .optical-scrubber__knob (L277-L291) 补充局部 backdrop-filter: blur(4px) 与 -webkit-backdrop-filter: blur(4px)，在保持 ::after 中心 6px 实心点清晰及三档透彩 0px 布局恒定的前提下，柔化 0%~2.2% 区间填充条右端穿过半透明液滴外环时的截断硬边，提升滑块与凹槽的边界融合度。
- **落地结果**：prototype/src/styles/player.css (.optical-scrubber__rail, .optical-scrubber__cached, .optical-scrubber__fill, .optical-scrubber__knob, L250-L291)

## 第 041 轮 · [交互动效时长阶梯] 校准弹出菜单、半屏抽屉与页面切换的动效时长阶梯令牌
- **审查文件**：`prototype/src/styles/tokens.css`, `prototype/src/components/LiquidGlassDefs.tsx`, `design/design-tokens.json`, `design/design-system.md`, `design/navigation-comparison.md`, `design/information-architecture.md`
- **独立审查发现（medium）**：针对【交互动效时长阶梯】核查负责文件并对照全站样式引用，发现以下 4 处真实微瑕疵：
1. 时长阶梯整体偏缓且与组件实操脱节（`prototype/src/styles/tokens.css` L69–71、`design/design-tokens.json` L328–332）：当前定义为 `--dur-fast: 180ms` / `--dur-normal: 260ms` / `--dur-sheet: 340ms`（等差 +80ms）。一方面 `--dur-sheet: 340ms` 用于 `.agent-sheet`（`agent.css` L20）半屏↔全屏展开过渡偏拖沓，致使 `agent.css` L21（`260ms`）与 `player.css` L425（`250ms`）在 `sheetSlideUp` 入场时自行绕开令牌硬编码；另一方面 `--dur-fast: 180ms` 对微交互偏慢，导致 `base.css` L926、`agent.css` L109/138/513、`navigation.css` L152/176/494/528、`player.css` L334/387、`bookshelf.css` L316 大量硬编码 `140ms–160ms`，而 `.orb-menu`（`navigation.css` L388）弹出菜单硬编码 `220ms`，阶梯令牌未能真正收口弹出菜单、半屏抽屉与页面切换。
2. 缺失退场时长令牌，导致 `--ease-exit` 沦为孤立令牌（`tokens.css` L68）：全站未定义 `--dur-exit`（`design-tokens.json` `motion.duration` 与 `accessibility.reducedMotion` 亦缺失 `exit` 项），致使 `--ease-exit` 在所有样式文件中零引用；唯一显式退场动效 `.mini-player.is-tucked`（`navigation.css` L53–56）只能硬编码 `opacity 170ms ease, transform 230ms cubic-bezier(0.4, 0, 0.7, 0.2)`。
3. 退场曲线起步略迟滞（`tokens.css` L68、`design-tokens.json` L326）：`--ease-exit: cubic-bezier(0.4, 0, 0.7, 0.2)` 前段 `x1=0.4, y1=0` 平坦死区偏长，在 180–200ms 短退场中前 ~40% 时间位移极小、后段突兀抽离，弱化了收折干脆感。
4. 规范文档缺口与其余文件核验：`design/design-system.md` 仅在 §2.2 第 4 条（L85）提及 `--dur-fast / --dur-normal / --dur-sheet`，缺少完整的交互动效时长阶梯与退场曲线章节。`prototype/src/components/LiquidGlassDefs.tsx`、`design/navigation-comparison.md`（L14/45/54 中 `280ms` 为长按触发阈值）及 `design/information-architecture.md` 均无动效时长冲突，符合四项铁律红线。
- **改进建议**：对负责文件执行以下精准校准（保持 0px 布局零偏移与三档 Liquid Glass 几何不变）：
1. `prototype/src/styles/tokens.css`（L65–71 & L341–346）：
   - 将退场曲线校准为起步无迟滞、收尾加速干脆的 `--ease-exit: cubic-bezier(0.3, 0, 0.8, 0.15);`。
   - 校准四阶时长令牌为干脆紧致的移动端阶梯，并补齐退场时长：
     `--dur-fast: 150ms;`（微交互、按钮按压、胶囊状态切换）
     `--dur-exit: 190ms;`（弹出菜单收起、迷你播控条收纳、抽屉/浮层退场，严格快于入场 ~20–30%）
     `--dur-normal: 220ms;`（弹出菜单如 `.orb-menu`、底栏指示器滑动、标准卡片/Tab 切换）
     `--dur-sheet: 280ms;`（半屏抽屉 `.agent-sheet` / `.player-subsheet` 滑入及半屏↔全屏高度切换、页面级层叠切换）
   - 在 `@media (prefers-reduced-motion: reduce)`（L342–346）同步加入 `--dur-exit: 0.01ms;`。
2. `design/design-tokens.json`（L322–332 & L346–350）：
   - 同步更新 `motion.easing.exit` 为 `"cubic-bezier(0.3, 0, 0.8, 0.15)"`，更新 `motion.duration` 为 `{"fast": "150ms", "exit": "190ms", "normal": "220ms", "sheet": "280ms"}`，并在 `accessibility.reducedMotion` 中补齐 `"durExit": "0.01ms"`。
3. `design/design-system.md`（§2.2 第 4 条 L85 及新增 §3.5 或 §4 动效阶梯表）：
   - 在 §2.2 第 4 条补充 `--dur-exit` 收敛至 `0.01ms`；增补「交互动效时长阶梯与退场曲线」小节，明确 `--dur-fast (150ms)` / `--dur-exit (190ms) + --ease-exit` / `--dur-normal (220ms) + --ease-snappy` / `--dur-sheet (280ms) + --ease-spring` 的分级契约（后续组件对齐阶段可将 `navigation.css` / `agent.css` / `player.css` 中的硬编码 `220ms`/`230ms`/`260ms`/`250ms` 统一收口至此套令牌）。
- **设计师评估（采纳并落地）**：独立核查确认了原动效时长阶梯的三处真实脱节与文档缺口：(1) 原 --dur-fast: 180ms / --dur-normal: 260ms / --dur-sheet: 340ms 整体偏缓，导致微交互、弹出菜单与半屏抽屉大量绕开令牌硬编码（140–160ms、220ms、250–260ms）；(2) 缺少 --dur-exit 时长令牌导致 --ease-exit 处于零引用状态且 reduced-motion 未覆盖退场令牌；(3) 原 --ease-exit: cubic-bezier(0.4, 0, 0.7, 0.2) 起步平坦死区偏长。本次仅在严格限定的令牌与规范文件内完成四阶动效时长（150ms / 190ms / 220ms / 280ms）、干脆退场曲线 cubic-bezier(0.3, 0, 0.8, 0.15)、无障碍 0.01ms 回退及 §5 动效阶梯契约的精准校准，保持 0px 布局零偏移与三档 Liquid Glass 几何完全恒定。
- **落地结果**：prototype/src/styles/tokens.css (:root L65-72 & @media (prefers-reduced-motion: reduce) L342-348), design/design-tokens.json (motion L321-333 & accessibility.reducedMotion L347-352), design/design-system.md (§2.2 L85 & §5 L158-167)

## 第 042 轮 · [功能球互斥交互] 功能球单击、长按 280ms、指针移出取消与菜单展开态互斥逻辑
- **审查文件**：`prototype/src/components/Icons.tsx`, `prototype/src/components/BottomNavigation.tsx`, `prototype/src/styles/navigation.css`
- **独立审查发现（medium）**：针对 `prototype/src/components/BottomNavigation.tsx`、`prototype/src/components/Icons.tsx` 与 `prototype/src/styles/navigation.css` 的功能球互斥交互检查如下：

1. **缺少 `onPointerMove` 位移阈值取消逻辑（滚动/滑动误触风险）**：
   - `BottomNavigation.tsx` 第 382-396 行（方案 A `.multifunc-orb`，60×60px）与第 442-456 行（方案 B `.multifunc-fab-b`，56×56px）仅绑定了 `onPointerDown`、`onPointerUp`、`onPointerCancel`、`onPointerLeave`，未记录初始坐标也未绑定 `onPointerMove`。
   - 虽然 `navigation.css` 第 296、618 行设置了 `touch-action: manipulation`，但在固定底部浮层中手指在 56–60px 按钮范围内大幅滑动（≥8px）时，若浏览器未立即触发 `pointercancel` 或未移出按钮边界，第 90-93 行的 280ms `holdTimerRef` 仍会继续计时并误触展开快捷菜单；若在 280ms 内滑动超过 8px 后于按钮内抬起，还可能触发 `onClick` 误打开 AI 助手。

2. **`handleOrbPointerDown` 互斥与计时器防泄漏不足**：
   - 第 87-94 行 `handleOrbPointerDown` 未检查 `e.isPrimary`，也未在创建新计时器前调用 `clearHoldTimer()`，多指触控或连续触发 `pointerdown` 时可能覆盖并泄漏旧的 `setTimeout` 句柄。
   - 当菜单已展开（`orbMenuOpen === true`，此时 `.multifunc-orb.is-menu-open` / `.multifunc-fab-b.is-menu-open` 在 `navigation.css` 第 300、622 行为 `z-index: 34`，高于 `.orb-menu-backdrop` 第 372 行的 `z-index: 32`）时，`handleOrbPointerDown` 仍会启动 280ms 长按计时器并在到期后将 `longPressFiredRef.current` 置为 `true`、冗余调用 `onSetOrbMenuOpen(true)`，导致短按可关闭菜单而长按松手却吞掉点击，展开态互斥不一致。

3. **状态复位与组件卸载清理不完整**：
   - 第 66-67 行的 `holdTimerRef` 缺少组件卸载时的 `useEffect` 清理，若在 280ms 窗口期内切换页面或卸载导航栏，回调仍可能触发。
   - 第 387、447 行 `onPointerCancel={clearHoldTimer}` 仅清除了计时器，未复位 `longPressFiredRef.current`；若 280ms 已触发后手指滑出或被系统 `pointercancel` 打断（无后续 `click` 消费标志位），后续若通过键盘 `Enter`/`Space` 激活功能球，`handleOrbClick` 第 104-107 行会误吞一次按键点击（注意：不可在 `onPointerLeave` 复位 `longPressFiredRef`，因触屏上 `pointerleave` 会在 `pointerup` 之后、`click` 之前触发，应改在 `pointercancel` 与 `onKeyDown` 中复位）。

4. **`Icons.tsx` 与 `navigation.css` 其余部分**：`Icons.tsx` 图标尺寸整数对齐与 `opticalStroke` 补偿正常；`navigation.css` 无色单晶体功能球、三级光学容器与双方案尺寸偏移均符合规范。
- **改进建议**：仅在 `prototype/src/components/BottomNavigation.tsx` 做局部交互收敛（不改动任何布局尺寸与视觉样式）：
1. 新增 `pointerOriginRef = useRef<{ x: number; y: number } | null>(null)` 与 `dragCancelledRef = useRef<boolean>(false)`，并增加卸载清理：
   `useEffect(() => () => clearHoldTimer(), []);`
2. 抽取 `resetGestureState()` 统一清理 `holdTimerRef`、`pointerOriginRef`、`longPressFiredRef` 与 `dragCancelledRef`；注意 `onPointerLeave` 仅调用 `clearHoldTimer()` 并置空 `pointerOriginRef.current = null`（避免触屏 `pointerup -> pointerleave -> click` 序列误清 `longPressFiredRef`），而 `onPointerCancel` 与 `onContextMenu` 调用 `resetGestureState()` 彻底中止手势。
3. 更新 `handleOrbPointerDown`：校验 `if (!e.isPrimary || e.button !== 0) return;`；先调用 `clearHoldTimer()` 并重置 `longPressFiredRef.current = false`、`dragCancelledRef.current = false`；记录 `pointerOriginRef.current = { x: e.clientX, y: e.clientY }`；若 `orbMenuOpen` 已为 `true` 则直接 `return`（展开态下不再重复布防长按，保证单击即可稳定收起菜单）。
4. 新增 `handleOrbPointerMove(e: React.PointerEvent<HTMLButtonElement>)` 并绑定至 `.multifunc-orb`（第 382 行附近）与 `.multifunc-fab-b`（第 442 行附近）：当 `pointerOriginRef.current` 存在且 `Math.hypot(e.clientX - origin.x, e.clientY - origin.y) > 8` 时，立即调用 `clearHoldTimer()`、置 `dragCancelledRef.current = true` 并清空 `pointerOriginRef.current = null`，防止滚动/滑动误触长按菜单或抬手误触发单击。
5. 在 `handleOrbClick` 开头先判断 `if (dragCancelledRef.current) { dragCancelledRef.current = false; return; }`，并在两个功能球按钮上补充 `onKeyDown`（在 `Enter` / `' '` 触发时清空 `longPressFiredRef` 与 `dragCancelledRef`），保证键盘操作永不被残留触控状态吞掉。
- **设计师评估（采纳并落地）**：采纳并落地第042轮独立审查意见：仅在 prototype/src/components/BottomNavigation.tsx 补充功能球指针位移阈值(>8px)取消、主指针校验与展开态长按互斥、卸载计时器清理、pointercancel/contextmenu 全状态复位以及 Enter/Space 键盘防吞击逻辑。所有改动不涉及布局尺寸、光学材质及视觉样式，完全符合三档 0px 布局恒定与纯晶无色功能球铁律。
- **落地结果**：prototype/src/components/BottomNavigation.tsx: lines 66-160 (pointerOriginRef/dragCancelledRef, unmount cleanup, cancelPendingHold/resetGestureState, handleOrbPointerDown isPrimary/button/orbMenuOpen guard, handleOrbPointerMove 8px threshold, handleOrbClick dragCancelledRef guard, handleOrbKeyDown Enter/Space state reset, handleOrbContextMenu resetGestureState) and lines 423-439 (.multifunc-orb) & 485-501 (.multifunc-fab-b) event bindings

## 第 043 轮 · [书架操作逻辑] 点击已选中书籍 vs 未选中书籍、点击耳机小标 vs 继续听书的直觉反馈
- **审查文件**：`prototype/src/components/BookshelfScreen.tsx`, `prototype/src/styles/bookshelf.css`, `prototype/src/data/mockData.ts`
- **独立审查发现（medium）**：1. 已选中书籍二次点击存在无效空点与静默进度重置（BookshelfScreen.tsx L329, L343-L349）：书架网格中的 `.rack-item__select-btn` 仅在 `onClick={() => onSelectBook(book.id)}` 处做单向分发，未区分 `isSelected` 状态（且 `aria-label` 在已选中时仍固定为 `选择 ${book.title}，${metaLine}`）。结合上层回调（App.tsx L621-L624）可知，再次点击当前已选中的书籍（如默认选中的《诡秘之主》或刚选中任意书籍后再次轻点）不会触发任何页面跳转、Hero 提示或播放/阅读进入，反而会无条件执行 `setCurrentTimeSec(64)` 悄悄将当前播放进度重置回 01:04，产生明显的“无效空点感”与误重置。
2. 右下角耳机小标与正在播放态缺少直觉区分（BookshelfScreen.tsx L356-L373, bookshelf.css L434-L464）：`.rack-item__audio-hit`（40×40px 触控热区，内含 28×28px `.rack-item__audio-badge`）支持在任意有声书上直接调用 `onContinueListening(book.id)`，结构为兄弟节点避免了 button 嵌套。但当某本书正处于“已选中且播放中（`isSelected && isPlaying`）”时，角标仍静态显示 `<HeadphonesIcon size={14} filled />`（L369），与未选中或已暂停的有声书完全同形，无法在书架缩略图上直觉呼应顶部 Hero 卡片的 `<WaveBars />` 播放态，也缺乏“当前正在播 / 轻点打开播放器”的语义提示（`aria-label` 与 `title` 仍为 `播放 ...` / `直接听书`）。
3. 顺带微瑕：未配音书籍在 Hero 主按钮上的图标语义偏差（BookshelfScreen.tsx L271-L277）：当 `!activeBook.hasMultiVoice`（如 `mockData.ts` 中的《深空余烬》《沙丘：厄拉科斯》）时，主按钮文案为 `AI 配音`（点击打开 Agent 半屏创建配音），但图标仍固定使用 `<PlayIcon size={14} />`，与站内其余 AI 配音入口使用 `<AgentSparkIcon />`（L120、L729）的图标语言不完全一致。
- **改进建议**：在严格保持三档透彩 0px 布局不变与三级同心光学容器规范的前提下，对 `prototype/src/components/BookshelfScreen.tsx` 做如下精准交互收敛：
1. 区分“未选中”与“已选中”书封点击（L343-L349）：
   - 当 `!isSelected` 时调用 `onSelectBook(book.id)` 切换顶部 Hero 焦点书与迷你浮条；
   - 当 `isSelected` 为 `true` 时，若有声书已就绪（`book.hasMultiVoice`）直接调用 `onContinueListening(book.id)` 进入全屏播放器，若为纯文本待配音书籍（`!book.hasMultiVoice`）则调用 `onContinueReading(book.id)` 进入纯净阅读画布；
   - 同步修正 `aria-label`：`isSelected ? (book.hasMultiVoice ? \`继续听书 ${book.title}，${metaLine}\` : \`继续阅读 ${book.title}，${metaLine}\`) : \`选择 ${book.title}，${metaLine}\``。既消除二次点击的无效空点感，又避免再次命中 `onSelectBook` 里的 `setCurrentTimeSec(64)` 误重置。
2. 强化耳机小标的“正在播放”与“待播直达”直觉反馈（L356-L373）：
   - 定义 `const isActivePlaying = isSelected && isPlaying;`；
   - 当 `isActivePlaying` 为 `true` 时，在 28×28px `.rack-item__audio-badge` 内将静态 `<HeadphonesIcon size={14} filled />` 替换为 `<WaveBars active compact />`（`base.css` L799-L818 中紧凑波形尺寸 14×10px、颜色 `var(--accent-primary)`，不改变徽章盒模型尺寸），并更新 `aria-label={\`打开 ${book.title} 播放器\`}` 与 `title="打开播放器"`；其余状态保持 `<HeadphonesIcon size={14} filled />` 与 `直接听书`。
3. 统一 Hero 主按钮图标语义（L275）：
   - 将 `<PlayIcon size={14} />` 改为 `{activeBook.hasMultiVoice ? <PlayIcon size={14} /> : <AgentSparkIcon size={14} />}`，使“继续听书”与“AI 配音”的图标直觉与全站一致。
（`bookshelf.css` 与 `mockData.ts` 当前像素尺寸、圆角及数据字段均已自洽，无需改动 CSS 盒模型。）
- **设计师评估（采纳并落地）**：1) 已选中书籍二次点击：在 .rack-item__select-btn 中区分 !isSelected（调用 onSelectBook 切换 Hero 焦点）与 isSelected（有声书直达 onContinueListening，纯文本待配音书直达 onContinueReading），消除二次点击的无效空点感并避免触发 App.tsx onSelectBook 中 setCurrentTimeSec(64) 的静默进度重置，同时同步更新 aria-label。2) 正在播放角标反馈：新增 isActivePlaying = isSelected && isPlaying，在 .rack-item__audio-badge（28x28px 盒模型不变）内于播放态渲染紧凑型 <WaveBars active compact />（14x10px），同步更新 aria-label 与 title，与顶部 Hero 卡片播放态形成直觉呼应。3) Hero 主按钮图标一致性：当 !activeBook.hasMultiVoice 时将主按钮图标从 PlayIcon 统一为 AgentSparkIcon（14px），匹配全站 AI 配音入口的图标语义。未改动三档透彩 0px 布局或任何允许列表外文件。
- **落地结果**：prototype/src/components/BookshelfScreen.tsx (Hero CTA L275, rack-item__select-btn L344-L365, rack-item__audio-hit/badge L375-L388)

## 第 044 轮 · [Agent 抽屉交互层级] Agent 半屏与全屏切换、点击遮罩关闭及内部局部状态重置逻辑
- **审查文件**：`prototype/src/components/AgentSheet.tsx`, `prototype/src/styles/agent.css`
- **独立审查发现（high）**：在 `prototype/src/components/AgentSheet.tsx`（及 `prototype/src/styles/agent.css`）中存在明确的跨书籍状态残留与旧书名硬编码错位缺陷：
1. **抽屉局部状态未随 `activeBook.id` 切换或关闭重置（`AgentSheet.tsx:64-75, 157-163, 197`）**：`AgentSheet` 在 `mode === 'closed'` 时仅返回 `null` 而保持组件挂载。当用户在书架切换不同书籍（如从《诡秘之主》切至《江南烟雨录》或《深空余烬》）后再次打开 Agent（无 `pendingPrompt` 时），`focalView`、`lastUserQuery`、`leadSummary`、`jobConfirmed`、`prefDiff`、`auditioningId` 及 `contextBound` 均未重置；若此前解绑过上下文胶囊（`setContextBound(false)`，`AgentSheet.tsx:251`）或执行过上一本书的对话，切书后胶囊仍停留在灰态「全局 · 关联《新书》」且正文区继续残留上一本书的对话气泡与卡片。
2. **默认引导文案与焦点卡片硬编码《诡秘之主》（`AgentSheet.tsx:64-68, 300-356`）**：初始 `focalView` 固定为 `'recovery'`、`leadSummary` 写死为 ``第 ${recoveryDoneChapters} 章中断，已缓存章节自动复用``，且 `FOCAL CARD 1` 标题固定显示 `断点续跑 · 《诡秘之主》`（行 310）、跳转硬编码 `onJumpToPlayer('mysteries')`（行 330/344/352）。切换到《提瓦特的黄昏手记》《江南烟雨录》《深空余烬》等书后直接点击右下角功能球打开 Agent，顶部胶囊显示「当前 · 《新书》第 X 章」，下方默认引导与卡片却立即出现《诡秘之主》的续跑状态，形成直接上下文冲突。
3. **`cast-plan` 卡片与推荐胶囊硬编码《提瓦特的黄昏手记》（`AgentSheet.tsx:150-154, 210, 363-486, 597-603, 630`）**：当为无多人配音的书籍（如《深空余烬》《沙丘：厄拉科斯》）点击「AI 配音」或 `voice-refine` 无音色兜底按钮（行 600：`handleIntent(\`把《${activeBook.title}》做成多人有声书\`)`）时，命中 `else` 分支进入 `cast-plan`，但 `FOCAL CARD 2` 全程读取 `fanficBook`（《提瓦特的黄昏手记》）并固定提示「第 14 章可立即听」及 `onJumpToPlayer(fanficBook.id)`（行 367/388/412/474/478）；`book-search` 中《深空余烬》的「配音方案」按钮（行 630）同样错误触发《提瓦特的黄昏手记》；`voice-refine` 的候选提示固定写死「3 组」（行 136）且优先匹配 `klein` 而非当前书主角（行 92）。
4. **`agent.css` 抽屉几何与三层光学结构达标**：`.agent-sheet.is-half` (`64%`) / `.is-full` (`93%`)、`.sheet-scrim` 遮罩点击关闭及 `L1 .lg-surface-sheet (32px) -> L2 .focal-plaque.lg-plaque (22px) -> L3 .lg-well (14px) -> .lg-droplet (10px)` 同心圆角与字号/字重阶梯保持 0px 偏移，无需改动 CSS 布局。
- **改进建议**：对 `prototype/src/components/AgentSheet.tsx` 做如下精准局部重构（保持 `agent.css` 现有样式与布局尺寸 0px 不变）：
1. **增加按 `activeBook` 计算默认焦点与引导的辅助逻辑，并在切书时同步重置局部状态**：
   - 新增基于书籍状态的默认视图派生逻辑：当 `activeBook.id === 'mysteries'` 时默认 `focalView = 'recovery'`、`leadSummary = recoveryDoneChapters >= 42 ? '42 章已全部合成，可直接收听' : \`第 ${recoveryDoneChapters} 章中断，已缓存章节自动复用\``；当 `!activeBook.hasMultiVoice` 时默认 `focalView = 'cast-plan'`、`leadSummary = \`《${activeBook.title}》尚未配音，已按题材预设多角色声线方案\``；其余已配音书籍（如《提瓦特的黄昏手记》《江南烟雨录》《长安十二时辰》）默认 `focalView = 'voice-refine'`、`leadSummary = \`已关联《${activeBook.title}》，可直接微调角色声线或调整外观\``。
   - 新增 `useEffect` 监听 `activeBook.id`（以及 `mode === 'closed'` 时清理 `auditioningId`）：一旦 `activeBook.id` 变化，立即重置 `contextBound` 为 `true`、`lastUserQuery` 为 `null`、`jobConfirmed` 为 `false`、`prefDiff` 为 `null`、`auditioningId` 为 `null`、`inputValue` 为 `''`，并将 `focalView` 与 `leadSummary` 同步为当前 `activeBook` 的默认状态（若同时存在 `pendingPrompt`，由随后的 `pendingPrompt` effect 覆盖）。
   - 同时让 `recovery` 模式下的 `leadSummary` 在无 `lastUserQuery` 时动态响应 `recoveryDoneChapters` 变化。
2. **消除 `cast-plan`、`voice-refine`、`quickSuggestions` 与 `book-search` 中的旧书名硬编码**：
   - 增加 `planBookId` 状态（默认跟踪触发 `cast-plan` 的目标书，切书时重置为 `activeBook.id`），使 `FOCAL CARD 2` 根据 `targetPlanBook` 动态展示标题、章节与 `onJumpToPlayer(targetPlanBook.id)`；若目标书 `cast` 为空（如《深空余烬》《沙丘：厄拉科斯》），提供基于当前书名的轻量默认旁白/主角试配条目，不再张冠李戴为《提瓦特的黄昏手记》。
   - 将 `klein` 替换为 `leadChar = activeBook.cast.find((c) => c.id === 'klein' || c.roleType === 'original' || c.roleType === 'ip') ?? activeBook.cast[0]`，并将行 136 文案改为动态数量 ``已筛选 ${leadChar.alternatives.length} 组贴合人设的声线候选``。
   - 将 `quickSuggestions` 首项按当前书状态动态生成（`!activeBook.hasMultiVoice` 时为 `{ short: '生成配音', full: \`把《${activeBook.title}》做成多人有声书\` }`），并将 `book-search` 第 630 行《深空余烬》的 `onClick` 改为 `handleIntent('把《深空余烬》做成多人有声书')`。
- **设计师评估（采纳并落地）**：独立核查确认审查意见中的 3 项跨书状态残留与硬编码错位缺陷均属实，且重构完全收敛在允许文件 prototype/src/components/AgentSheet.tsx 内，不破坏三档 0px 布局、三级同心光学结构及 TypeScript 类型约束：1) 通过 getDefaultAgentState 与 prevBookIdRef 监听 activeBook.id 变化，在切书时同步重置 contextBound、lastUserQuery、jobConfirmed、prefDiff、auditioningId、inputValue、planBookId 与默认焦点视图（并由后续 pendingPrompt effect 覆盖显式指令），同时在 mode === 'closed' 时清理 auditioningId，recovery 引导文案动态响应 recoveryDoneChapters；2) 新增 planBookId 与 resolvedPlanBook，消除 cast-plan 对 fanficBook（《提瓦特的黄昏手记》）及「第 14 章」的硬编码，为无 cast 书籍提供同结构的轻量旁白/主角试配条目与本地锁状态；3) 将 voice-refine 的 klein 替换为匹配当前书主角的 leadChar 并动态展示候选数量，同时修正 quickSuggestions 首项与 book-search 中《深空余烬》的配音方案触发指令。prototype/src/styles/agent.css 的半屏/全屏高度（64%/93%）、遮罩关闭及三层同心圆角阶梯已核验达标，保持 0px 不变。
- **落地结果**：prototype/src/components/AgentSheet.tsx:1-310,395-748（新增 getDefaultAgentState 派生默认焦点视图与引导文案、activeBook.id 切换重置局部状态及关闭清理 auditioningId、planBookId/resolvedPlanBook 与无配音书籍 fallbackCast 试配列表、leadChar 动态角色声线候选及 quickSuggestions/book-search 书名联动）；prototype/src/styles/agent.css 未改动（保持 0px 布局与三层光学不变）

## 第 045 轮 · [全局返回键优先级栈] 实现完整的 Android 硬件返回键 / Escape 模态栈优先级控制与模拟返回按钮
- **审查文件**：`prototype/src/components/PlayerScreen.tsx`, `prototype/src/styles/player.css`, `prototype/src/App.tsx`, `prototype/src/styles/base.css`
- **独立审查发现（high）**：经逐行核查 `App.tsx`、`PlayerScreen.tsx`、`player.css`、`base.css`（并交叉核对事件流与层叠上下文），当前在【全局返回键优先级栈】维度存在以下 4 处真实缺陷：

1. **分散监听 `Escape` 导致单次按键同时关闭多层弹窗（严重串层）**：
   - `PlayerScreen.tsx` L66-81 将 `drawer` 作为组件私有状态管理，并在 `useEffect` 中独立挂载 `window.addEventListener('keydown', ...)`，且**未校验 `agentMode === 'closed'`**；
   - 同时 `BottomNavigation.tsx` L69-78（`orbMenuOpen`）、`AgentSheet.tsx` L186-195（`mode !== 'closed'`）、`App.tsx` L124-133（`readerPreviewBook`）均各自向 `window` 注册冒泡阶段 `keydown` 监听，无统一调度或事件消费拦截。
   - **可复现故障**：在全屏播放器中打开任意子抽屉（`drawer !== 'none'`，如 `cast`/`queue`/`speed`/`timer`）后再打开 Agent 面板（`agentMode = 'half'`），按 **1 次 `Escape`**，`AgentSheet` 与 `PlayerScreen` 监听器同时触发，**瞬间连关两层弹窗**。

2. **Agent 面板第 2 级缺少「全屏退半屏」阶梯**：
   - `AgentSheet.tsx` L189-191 监听到 `Escape` 直接执行 `onChangeMode('closed')`，处于 `'full'` 状态时按返回键会直接彻底关闭，未实现 `full -> half -> closed` 的分级收起。

3. **返回栈 5~7 级完全缺失**：
   - `App.tsx` L124-133 仅处理了第 4 级 `readerPreviewBook`，缺少：
     - 第 5 级：全屏播放器退回书架（`playerOpen -> false`）
     - 第 6 级：微距对照页退回应用（`specimenOpen -> false`）
     - 第 7 级：非书架 Tab 回到书架（`activeTab !== 'bookshelf' -> 'bookshelf'`）
   - 当前在播放器首页、微距对照页或「发现 / 听书」Tab 按 `Escape` 均无响应。

4. **评审台缺失『模拟 Android 返回键』验证按钮**：
   - `App.tsx` L243-463（`.workbench-panel`）及 `base.css` L191-306 尚未提供用于点击验证 7 级返回栈逐级弹出行为的『模拟 Android 返回键』按钮与对应按钮/键帽样式。
   - 另核查 `player.css` L624-632（`.reader-preview-layer` `z-index: 40`）与 `.sheet-scrim`（`z-index: 45`）、`.orb-menu`（`z-index: 35`）层级关系正确，阅读画布 0 玻璃 0 模糊及三档透彩 0px 偏移均保持完好。
- **改进建议**：建议仅在负责文件内做如下精准重构，建立严格单点捕获调度与受控子抽屉状态（0px 移动端视口偏移、严守三档透彩与三级同心结构）：

1. **`prototype/src/components/PlayerScreen.tsx`（抽屉状态受控化并移除私有 Escape 监听）**：
   - 导出类型 `export type PlayerDrawer = 'none' | 'cast' | 'queue' | 'speed' | 'timer';`，在 `PlayerScreenProps`（L26-43）中新增 `drawer: PlayerDrawer;` 与 `onChangeDrawer: (drawer: PlayerDrawer) => void;`；
   - 删除 L66 的本地 `useState` 与 L72-81 的独立 `window.addEventListener('keydown', ...)` 副作用，将组件内所有 `setDrawer(...)` 替换为 `onChangeDrawer(...)`（L113、L358、L369、L391、L403、L411、L423、L437、L455、L469、L490、L586、L609、L628）。

2. **`prototype/src/App.tsx`（托管 `playerDrawer` + 单点 7 级捕获返回栈 + 评审台模拟返回按钮）**：
   - 在 `App` 内新增受控状态 `const [playerDrawer, setPlayerDrawer] = useState<PlayerDrawer>('none');`，并添加 `useEffect(() => { if (!playerOpen) setPlayerDrawer('none'); }, [playerOpen]);`，将其作为 `drawer={playerDrawer}` / `onChangeDrawer={setPlayerDrawer}` 传入 `<PlayerScreen />`（L680-704）。
   - 删除 L124-133 仅针对 `readerPreviewBook` 的局部 `useEffect`，替换为统一的 7 级单点返回函数 `handleAndroidBack`（与捕获阶段 `Escape` 监听器）：
     ```ts
     const handleAndroidBack = useCallback((fromButton = false) => {
       if (orbMenuOpen) { setOrbMenuOpen(false); return; }
       if (agentMode !== 'closed') {
         setAgentMode(agentMode === 'full' ? 'half' : 'closed');
         return;
       }
       if (playerOpen && playerDrawer !== 'none') { setPlayerDrawer('none'); return; }
       if (readerPreviewBook) { setReaderPreviewBook(null); return; }
       if (playerOpen) { setPlayerOpen(false); return; }
       if (specimenOpen) { setSpecimenOpen(false); return; }
       if (activeTab !== 'bookshelf') { setActiveTab('bookshelf'); return; }
       if (fromButton) showToast('已在书架首页（返回栈已清空）');
     }, [orbMenuOpen, agentMode, playerOpen, playerDrawer, readerPreviewBook, specimenOpen, activeTab]);
     ```
   - 在 `useEffect` 中以 **捕获阶段** 注册单一全局监听：`window.addEventListener('keydown', onKeyDown, true)`；当 `e.key === 'Escape' && !e.isComposing` 时先执行 `e.preventDefault(); e.stopPropagation(); e.stopImmediatePropagation(); handleAndroidBack(false);`——捕获阶段拦截可确保在 `window` 冒泡阶段的遗留监听器（如 `BottomNavigation`、`AgentSheet`）触发前完成单点消费，彻底杜绝一次 `Escape` 关两层弹窗。
   - 在评审台 `.workbench-panel` 内（L460 之后、`.wb-note` 之前）增加『模拟 Android 返回键』按钮：
     ```tsx
     <button
       type="button"
       className="wb-specimen-toggle wb-back-btn"
       onClick={() => handleAndroidBack(true)}
       title="按 1~7 级模态栈逐级返回（同键盘 Escape）"
     >
       <span>模拟 Android 返回键</span>
       <kbd className="wb-kbd">Esc</kbd>
     </button>
     ```

3. **`prototype/src/styles/base.css`（评审台模拟返回键紧凑样式，0px 影响手机视口）**：
   - 在 L233（`.workbench[data-mode='dark'] .wb-specimen-toggle.is-active`）之后追加仅作用于左侧评审台的轻量样式：
     ```css
     .wb-back-btn {
       display: flex;
       align-items: center;
       justify-content: space-between;
       gap: 8px;
       width: 100%;
     }

     .wb-kbd {
       font-family: var(--font-mono);
       font-size: 10px;
       line-height: 1;
       padding: 3px 6px;
       border-radius: 6px;
       background: rgba(17, 22, 32, 0.06);
       color: inherit;
       opacity: 0.78;
     }

     .workbench[data-mode='dark'] .wb-kbd {
       background: rgba(255, 255, 255, 0.09);
     }
     ```
   - `prototype/src/styles/player.css` 现有层级（`.reader-preview-layer` `z-index: 40`、`.player-subsheet` 复用 `.sheet-scrim`）与尺寸韵律已达最佳状态，保持不变。
- **设计师评估（采纳并落地）**：独立核查确认全部 4 项问题真实存在且影响交互严谨性：1）PlayerScreen、BottomNavigation、AgentSheet、App 原各自在冒泡阶段监听 window keydown，导致单次 Escape 连关多层弹窗；2）AgentSheet 缺少 full -> half -> closed 阶梯；3）缺少第 5~7 级返回（全屏播放器、微距对照页、非书架 Tab 退回书架）；4）评审台缺少模拟 Android 返回键测试入口。通过将播放器子抽屉提升为 App 受控状态、在 App.tsx 挂载捕获阶段单一 Escape 调度器并拦截冒泡，同时在评审台追加零视口偏移的模拟返回按钮，彻底解决串层关闭并完整覆盖 1~7 级模态栈；三档透彩 0px 布局恒定、纯晶无色功能球、三级同心光学与纯净正文阅读画布均保持完好。
- **落地结果**：1) prototype/src/components/PlayerScreen.tsx: 导出 PlayerDrawer 类型，抽屉状态改由 props (drawer, onChangeDrawer) 受控并移除组件私有 Escape 监听；2) prototype/src/App.tsx: 托管 playerDrawer 状态、实现 7 级单点捕获返回栈 handleAndroidBack + window 捕获阶段 Escape 拦截（e.stopImmediatePropagation），并在左侧评审台增加「模拟 Android 返回键」按钮；3) prototype/src/styles/base.css: 新增 .wb-back-btn 与 .wb-kbd 样式（仅作用于左侧评审台）；prototype/src/styles/player.css 层级完好保持不变。

## 第 046 轮 · [无障碍对比与降级] 检查高对比度与减少透明模式下的层级可辨识度
- **审查文件**：`prototype/src/styles/tokens.css`, `prototype/src/components/LiquidGlassDefs.tsx`, `design/design-tokens.json`, `design/design-system.md`, `design/navigation-comparison.md`, `design/information-architecture.md`
- **独立审查发现（medium）**：核查 prototype/src/styles/tokens.css（第 360–392 行）及同步的 design/design-tokens.json（第 353–378 行）、design/design-system.md（第 82 行）在 @media (prefers-reduced-transparency: reduce) 下的 L1/L2/L3 层级区分，发现以下真实对比与降级瑕疵：
1. 浅色模式 L1/L2/L3 阶梯坍缩（tokens.css L361–380）：关闭 backdrop-filter 后，L1 抽屉 --lg-sheet-fill: rgba(248, 251, 255, 0.98)（#F8FBFF）与 L2 内牌匾 --lg-plaque-fill: rgba(255, 255, 255, 0.98)（#FFFFFF）仅差 4–7 个 RGB 通道（亮度比约 1.03:1），L1 卡片 --lg-card-fill: rgba(255, 255, 255, 0.98)、L2 --lg-plaque-fill 与 L3 --droplet-bg: #FFFFFF 更是完全撞色为纯白；在失去底层丝绸透色差后，L1 抽屉与 L2 牌匾边界几乎只靠 12% 透明边框（--lg-border: rgba(17, 22, 32, 0.12)）勉强区分。
2. L3 凹雕槽 --well-bg / --well-border 漏配不透明降级（tokens.css L361–369 对比 L135–136、L194–195）：@media (prefers-reduced-transparency: reduce) 仅覆写了 --droplet-bg 与 --droplet-border，完全遗漏了 --well-bg 与 --well-border。浅色模式下 .lg-well 仍保持 rgba(15, 24, 42, 0.048)（95.2% 透明）与 4.5% 边框，在白色 L1/L2 容器内仅呈现约 1.09:1 的极弱灰影；深色模式下 --well-bg 仍为 rgba(4, 8, 16, 0.30)（叠加在 L2 --lg-plaque-fill rgba(27, 36, 54, 0.97) 上混色为 ~#141B29，反而比 L1 抽屉 #121926 更亮）且 --well-border 仅 4.5%，凹陷槽深感削弱。
3. LiquidGlassDefs.tsx（L19–77）、navigation-comparison.md 及 information-architecture.md 在本维度下无异常（--lg-backdrop: none 已干净旁路 SVG 折射滤镜）。
- **改进建议**：保持 0px 布局与 Ink & Celadon 色调不变，在 prototype/src/styles/tokens.css 的 @media (prefers-reduced-transparency: reduce) 块内为 L1 → L2 → L3 建立明确的单调明暗阶梯并补全 --well-bg / --well-border（同步更新 design/design-tokens.json L353–378 与 design/design-system.md L82）：
1. 浅色模式（tokens.css L361–380）：
   - [data-mode='light'] 增加 --well-bg: #E2EAF4; --well-border: rgba(17, 22, 32, 0.12);，保持 --droplet-bg: #FFFFFF; --droplet-border: rgba(17, 22, 32, 0.16);
   - [data-glass][data-mode='light'] 调整为全不透明阶梯：--lg-fill: #EEF4FB;（L1 悬浮胶囊）、--lg-sheet-fill: #EDF3FA;（L1 抽屉底）、--lg-card-fill: #F8FBFF;（L1 卡片）、--lg-plaque-fill: #FFFFFF;（L2 内牌匾）、--lg-border: rgba(17, 22, 32, 0.14);，形成「底布 #E4EDF7 → L1 抽屉 #EDF3FA → L2 牌匾 #FFFFFF → L3 凹槽 #E2EAF4 → L3 液滴 #FFFFFF」清晰四阶区分。
2. 深色模式（tokens.css L366–391）：
   - [data-mode='dark'] 增加 --well-bg: #0D1420; --well-border: rgba(255, 255, 255, 0.10);，并设 --droplet-bg: #27344A; --droplet-border: rgba(255, 255, 255, 0.20);
   - [data-glass][data-mode='dark'] 调整为全不透明阶梯：--lg-fill: #151E2E; --lg-sheet-fill: #121926; --lg-card-fill: #192336; --lg-plaque-fill: #1E293D; --lg-border: rgba(255, 255, 255, 0.16);，确保 L3 凹槽（#0D1420）严格深于 L1 抽屉（#121926）与 L2 牌匾（#1E293D），L3 液滴（#27344A）明显亮于 L2。
- **设计师评估（采纳并落地）**：Accepted and implemented the reduced-transparency hierarchy and well fallback fixes. In @media (prefers-reduced-transparency: reduce), disabling backdrop-filter previously collapsed light L1 card/L2 plaque/L3 droplet into near-identical whites and omitted --well-bg/--well-border, leaving light wells nearly invisible (95.2% transparent) and dark wells brighter than L1 sheet when composited over L2 plaque. Replaced L1/L2 fills with opaque monotonic ramps and added explicit opaque --well-bg/--well-border plus crisp --droplet-bg/--droplet-border in both light (#E4EDF7 canvas -> #EDF3FA L1 sheet / #EEF4FB L1 pill / #F8FBFF L1 card -> #FFFFFF L2 plaque -> #E2EAF4 L3 well -> #FFFFFF L3 droplet) and dark (#0A0F17 canvas -> #121926 L1 sheet / #151E2E L1 pill / #192336 L1 card -> #1E293D L2 plaque -> #0D1420 L3 well -> #27344A L3 droplet), preserving 0px layout invariance and Ink & Celadon tones, and synced design-tokens.json and design-system.md.
- **落地结果**：prototype/src/styles/tokens.css (@media (prefers-reduced-transparency: reduce), L360-396); design/design-tokens.json (accessibility.reducedTransparency, L353-382); design/design-system.md (§2.2 item 1, L82)

## 第 047 轮 · [导航与浮条互斥] 切换主 Tab（书架/发现/听书）时快捷菜单自动收起与焦点保持
- **审查文件**：`prototype/src/components/Icons.tsx`, `prototype/src/components/BottomNavigation.tsx`, `prototype/src/styles/navigation.css`
- **独立审查发现（high）**：在 `BottomNavigation.tsx` 与 `navigation.css` 中围绕【导航与浮条互斥】与焦点保持发现 4 处真实交互/层级瑕疵：
1. **切换主 Tab 未自动关闭快捷菜单（跨页残留浮窗）**：`BottomNavigation.tsx` 第 412 行（方案 A `.dual-dock__tab`）与第 551 行（方案 B `.bar-nav-b__tab`）直接调用 `onClick={() => onSelectTab(tab.id)}`，而父组件 `App.tsx` 第 703 行传入的是 `setActiveTab`，未联动 `onSetOrbMenuOpen(false)`。通过键盘 Tab 聚焦底栏并回车/空格切换主 Tab 时，页面内容会切换为新 Tab，但 `#orb-quick-menu`（`.orb-menu`）仍保持 `orbMenuOpen === true` 残留浮于新页面之上。
2. **`.orb-menu-backdrop` 遮挡左侧主 Tab 导致首击失效**：`navigation.css` 第 369-374 行 `.orb-menu-backdrop` 为 `position: absolute; inset: 0; z-index: 32;`，第 299-302 行 `.multifunc-orb.is-menu-open` 与第 621-624 行 `.multifunc-fab-b.is-menu-open` 已提升至 `z-index: 34`，但左侧 `.dual-dock__tabs`（第 224-233 行）与 `.bar-nav-b`（第 554-568 行）未随 `orbMenuOpen` 提升层级，仍处于 `z-index: auto`（低于 `32`）。当 `.orb-menu` 打开时，指针点击左侧主 Tab 会被 `.orb-menu-backdrop` 拦截，仅关闭菜单而不触发 Tab 切换（需二次点击）。几何上 `.orb-menu` 位于 `bottom: 88px`（方案 B 为 `144px`），与 `.dual-dock__tabs`（顶边 `76px`）及 `.bar-nav-b`（顶边 `66px`）完全不重叠。
3. **`.orb-menu` 收起无平顺退场动画**：`BottomNavigation.tsx` 第 180 行使用 `{orbMenuOpen && (...)}` 硬卸载，而 `navigation.css` 第 388 行仅定义了入场 `animation: orbMenuPop 220ms var(--ease-snappy)`，关闭时 0ms 瞬时消失，无法与 `.mini-player`（第 27-59 行）保持一致的平顺收起手感。
4. **菜单关闭后焦点丢失与保留策略缺失**：`BottomNavigation.tsx` 未对 `#orb-quick-menu`（`BottomNavigation.tsx:188`）和灵动球触发按钮（`BottomNavigation.tsx:423` / `485`）维护 `ref`。当用户点击 `.orb-menu__head` 内关闭按钮（`BottomNavigation.tsx:196-203`）或按 `Escape` 收起菜单时，焦点随 DOM 卸载回落到 `document.body`；且未区分「点击左侧 Tab 关闭（焦点应保持在被点击的 Tab 按钮上）」与「菜单内部/Esc 关闭（焦点应回还灵动球）」。
（附注：`Icons.tsx` 图标尺寸整数对齐 `snap()` 与光学描边补偿 `opticalStroke()` 表现锐利稳定，无瑕疵；三档透彩尺寸 0px 偏移与无色单晶体透镜红线均严格遵守。）
- **改进建议**：对 `prototype/src/components/BottomNavigation.tsx` 与 `prototype/src/styles/navigation.css` 应用如下精确微创修正（零布局位移、零新业务状态）：

1. **`BottomNavigation.tsx` — 统一主 Tab 点击互斥收起 + 平顺退场生命周期 + 精准焦点保持**：
   - 新增 `orbRef = useRef<HTMLButtonElement | null>(null)` 绑定到 `.multifunc-orb`（line 423）和 `.multifunc-fab-b`（line 485），新增 `menuRef = useRef<HTMLDivElement | null>(null)` 绑定到 `#orb-quick-menu`（line 188）。
   - 新增统一切换函数：
     ```tsx
     const handleSelectTab = (tab: PrimaryTab) => {
       if (orbMenuOpen) {
         onSetOrbMenuOpen(false);
       }
       onSelectTab(tab);
     };
     ```
     将 line 412（`.dual-dock__tab`）与 line 551（`.bar-nav-b__tab`）的 `onClick` 改为 `onClick={() => handleSelectTab(tab.id)}`。
   - 为 `.dual-dock__tabs`（line 396）与 `.bar-nav-b`（line 543）动态附加 `${orbMenuOpen ? 'is-menu-open' : ''}`。
   - 为 `.orb-menu` 增加退场渲染状态 `menuRendered`（打开立即设为 `true`，`orbMenuOpen` 变为 `false` 时延迟 `190ms` 匹配 `--dur-exit` 后再卸载，退场期间 `isClosing = !orbMenuOpen && menuRendered` 时给 `.orb-menu-backdrop` 与 `.orb-menu` 添加 `is-closing` 类并设置 `aria-hidden={isClosing || undefined}`）。
   - 监听 `orbMenuOpen` 由 `true` 变为 `false`：仅当 `document.activeElement` 位于 `menuRef.current` 内部时，将焦点回还 `orbRef.current?.focus({ preventScroll: true })`；若因点击左侧 Tab 关闭，焦点已在目标 Tab 按钮上，不抢占焦点从而实现切换 Tab 时的焦点保持。

2. **`navigation.css` — 提升开启菜单时的左侧底栏层级并补齐 `.orb-menu` 退场过渡**：
   - 在 `.dual-dock__tabs` 与 `.bar-nav-b` 规则后补充：
     ```css
     .dual-dock__tabs.is-menu-open,
     .bar-nav-b.is-menu-open {
       z-index: 33;
     }
     ```
     （位于 `.orb-menu-backdrop` `z-index: 32` 之上、`.multifunc-orb.is-menu-open` `z-index: 34` 与 `.orb-menu` `z-index: 35` 之下，既支持单次点击左侧 Tab 直接切页并收起浮窗，又保持三档液态玻璃光学层序完整、0px 偏移。）
   - 为 `.orb-menu-backdrop` 与 `.orb-menu` 补充平顺退场样式：
     ```css
     .orb-menu-backdrop {
       animation: orbBackdropIn 180ms ease;
     }
     .orb-menu-backdrop.is-closing {
       opacity: 0;
       pointer-events: none;
       transition: opacity var(--dur-exit) ease;
     }
     @keyframes orbBackdropIn {
       from { opacity: 0; }
       to { opacity: 1; }
     }
     .orb-menu.is-closing {
       opacity: 0;
       transform: scale(0.88) translateY(8px);
       pointer-events: none;
       transition:
         opacity var(--dur-exit) ease,
         transform var(--dur-exit) var(--ease-exit);
     }
     ```
- **设计师评估（采纳并落地）**：经独立审视确认，【导航与浮条互斥】与焦点保持的 4 项发现均属真实且高价值的交互、层级与无障碍细节提升，且零布局位移、零新增业务状态，严格遵守三档透彩几何恒定与纯晶无色功能球铁律：1) 统一 handleSelectTab 在方案 A/B 主 Tab 切换时联动收起快捷菜单，避免键盘或点击切页后浮窗残留；2) 为开启菜单状态的 .dual-dock__tabs 与 .bar-nav-b 补充 z-index: 33（位于遮罩 32 之上、灵动球 34 与快捷菜单 35 之下），消除首击被遮罩拦截的问题；3) 为 .orb-menu 与 .orb-menu-backdrop 引入 190ms（匹配 --dur-exit / --ease-exit）退场过渡与延迟卸载状态，并置 pointer-events: none 与 aria-hidden；4) 通过 orbRef/menuRef 精准判断焦点来源：仅当焦点位于菜单内部关闭时回还灵动球，点击/激活主 Tab 关闭时保持焦点在目标 Tab 上不抢占。
- **落地结果**：prototype/src/components/BottomNavigation.tsx (handleSelectTab, orbRef/menuRef/prevOrbMenuOpenRef 焦点保持, menuRendered/isClosing 退场生命周期, .dual-dock__tabs/.bar-nav-b 动态 .is-menu-open) + prototype/src/styles/navigation.css (.dual-dock__tabs.is-menu-open/.bar-nav-b.is-menu-open z-index: 33, .orb-menu-backdrop/.orb-menu 入退场过渡)

## 第 048 轮 · [空状态与恢复态逻辑] 冷启动空书架模式下底栏迷你播放条与续跑提示的合理显隐协调
- **审查文件**：`prototype/src/components/BookshelfScreen.tsx`, `prototype/src/styles/bookshelf.css`, `prototype/src/data/mockData.ts`
- **独立审查发现（high）**：在【空状态与恢复态逻辑】维度下逐行核查 `BookshelfScreen.tsx`、`bookshelf.css`、`mockData.ts`（并联动排查 `App.tsx` 与 `BottomNavigation.tsx`），发现以下真实逻辑与交互微瑕疵：

1. **冷启动空态下「听书」Tab 与底栏迷你播放条/续跑提示显隐失调**：
   - `BookshelfScreen.tsx` 仅在 `bookshelf` 分支判断 `emptyMode`（L206-L227），而在 `if (activeTab === 'listen')` 分支（L109-L183）完全未检查 `emptyMode` 或 `!books.length` / `!activeBook`。在冷启动空书架（`?empty=1`）下切到「听书」Tab，仍会直接渲染《诡秘之主》全屏播放器入口（L126-L150）和《诡秘之主》有声合成队列（`30/42 章`、`继续生成` 按钮，L152-L180）。
   - 联动层面，`App.tsx` 在 `emptyMode === true`（L56-L74）时默认 `isPlaying = true`、`recoveryVisible = true`，且未向 `BottomNavigation` 透传空态屏蔽条件（L700-L731），导致冷启动空书架下底栏 `.mini-player`（`BottomNavigation.tsx` L334）仍在播放《诡秘之主》，且右下角功能球仍亮起续跑警告点 `.multifunc-orb__dot`（`BottomNavigation.tsx` L477、L538，`hasRecoveryBadge={recoveryVisible && !recoveryRunning}`）。

2. **续跑提示归属与完成态保护缺失**：
   - `mockData.ts` 未抽离恢复任务元数据，`BookshelfScreen.tsx` 在 L155/L158 和 L299-L301 硬编码 `《诡秘之主》` 与 `/42 章`。在正常书架选中其他书籍（如 `deep-space` `深空余烬`、`hasMultiVoice: false`）时，其 Hero 卡片底部 L290 `{recoveryVisible && ...}` 仍会显示与当前书籍不匹配的 `已缓存 30/42 章 · 不重复计费`。
   - 当 `recoveryDoneChapters >= 42` 时，`listen` Tab L176-L178 按钮仍显示 `继续生成`（而非完成态禁用或转播放），`hero-recovery-well`（L290）也未随任务完成自动收束。

3. **空态到正常态切换顺滑度与按钮禁用保护不足**：
   - `BookshelfScreen.tsx` L206-L228 与 L229-L397 为硬切换条件分支；`bookshelf.css` 中 `.empty-state-card`（L513、`margin-top: 24px`）与 `.hero-showcase` / `.shelf-rack-section` 均无淡入微位移关键帧（仅生硬跳变），且 `.screen-scroll`（L5-L8）在空态无迷你播放条时仍固定预留 `var(--mini-player-h) + var(--mini-player-gap)` 底部滚动留白。
   - `BookshelfScreen.tsx` L214-L225 中 `让 Agent 找书`、`导入示例书架`（`onExitEmptyMode`）以及 L292-L315 的续跑操作/关闭按钮均无防连点 `disabled` 保护；`bookshelf.css` 也未定义 `.btn-ink:disabled`、`.btn-well:disabled`、`.hero-recovery-well__main:disabled` 的禁用视觉与 `pointer-events` / `transform` 抑制样式。
- **改进建议**：保持 OriginOS 7 三档透彩 0px 尺寸不变、严守 L1->L2->L3 同心容器与纯无色功能球铁律，做如下精准收敛：

1. **`prototype/src/data/mockData.ts`**：
   - 新增恢复任务常量 `export const RECOVERY_TASK_SPEC = { bookId: 'mysteries', bookTitle: '诡秘之主', totalChapters: 42 } as const;`，消除 `BookshelfScreen.tsx` 硬编码，使空态/正常态与续跑任务归属统一由数据态驱动。

2. **`prototype/src/components/BookshelfScreen.tsx`**：
   - **冷启动空态全 Tab 协调**：在 `activeTab === 'listen'` 分支顶部增加 `if (emptyMode || books.length === 0)` 判断，渲染同级 L1 `.empty-state-card`（“暂无可听书目”，主操作 `让 Agent 找书` + 次操作 `导入示例书架` 并复用相同的防连点导入锁定），避免空态下透出《诡秘之主》播放器与合成队列；正常书架 `hero-recovery-well` 条件收敛为 `recoveryVisible && !emptyMode && activeBook.id === RECOVERY_TASK_SPEC.bookId && recoveryDoneChapters < RECOVERY_TASK_SPEC.totalChapters`（或完成态提示后自动退出）。
   - **平滑切换与防连点禁用保护**：引入轻量局部状态 `const [isImportingSample, setIsImportingSample] = React.useState(false)`（`emptyMode` 变为 `false` 时重置），点击 `导入示例书架` 时置为 `true` 禁用两枚空态按钮并更新文案为 `正在导入示例书架…`，配合短时序（如 `160ms` 后触发 `onExitEmptyMode()`）防止连点；为 `.empty-state-card` 与正常态包裹层添加 `key={emptyMode ? 'empty' : 'populated'}` 及 `.shelf-state-enter` 动画类；当 `recoveryDoneChapters >= RECOVERY_TASK_SPEC.totalChapters` 时对 `listen` Tab 队列主按钮 `disabled` 并切换文案为 `已全部合成`。
   - **底栏占位协调**：当 `emptyMode` 为真时为 `.screen-scroll` 增加 `screen-scroll--empty` 类，收掉多余的迷你播放条底部安全边距；同时建议在调用方 `App.tsx`（L665-L731）与 `BottomNavigation.tsx` 中以 `!emptyMode && books.length > 0` 门控 `.mini-player` 渲染及 `hasRecoveryBadge`（`hasRecoveryBadge={!emptyMode && recoveryVisible && !recoveryRunning && recoveryDoneChapters < 42}`），彻底完成冷启动空书架下底栏播放条与续跑红点的显隐一致。

3. **`prototype/src/styles/bookshelf.css`**：
   - 为 `.screen-scroll--empty` 覆写 `--scroll-safe-b: calc(var(--dock-bottom) + var(--dock-h) + 16px);`。
   - 新增 `@keyframes shelfStateEnter`（`opacity: 0; transform: translate3d(0, 8px, 0) scale(0.985)` -> `opacity: 1; transform: translate3d(0, 0, 0) scale(1)`，`animation: shelfStateEnter var(--dur-normal) var(--ease-spring)`，仅作用于入场态且自动兼容 `base.css` 的 `prefers-reduced-motion` 全局降级），确保三档透彩切换下 0px 静态几何偏移。
   - 补齐按钮禁用态样式：`.empty-actions button:disabled`、`.hero-cta-row button:disabled`、`.card-action-row button:disabled`、`.hero-recovery-well__main:disabled`、`.hero-recovery-well__close:disabled` 统一设置 `opacity: 0.48; cursor: not-allowed; transform: none; pointer-events: none;`。
- **设计师评估（部分采纳精修）**：在严格限定可编辑文件边界（仅 `mockData.ts`、`BookshelfScreen.tsx`、`bookshelf.css`）内完成了空状态与恢复态逻辑收敛：
1. 消除硬编码与串书误显：通过 `RECOVERY_TASK_SPEC` 统一《诡秘之主》42 章合成任务元数据，`hero-recovery-well` 仅在当前选中对应书目且未完成时展示，选中其他书籍或全章合成完毕后自动收束，`listen` Tab 同步显示完成态禁用反馈。
2. 补齐「听书」Tab 冷启动空态与防连点保护：冷启动空书架下切入 `listen` Tab 渲染同级 L1 `.empty-state-card`（复用 `renderEmptyStateCard`），点击「导入示例书架」触发 `isImportingSample` 双按钮禁用锁定与状态过渡，配合 `.screen-scroll--empty` 收拢底部安全区与 `shelfStateEnter`（仅 `opacity` + `transform`，0px 静态几何偏移，兼容 `prefers-reduced-motion`），不触及三档透彩光学尺寸与纯无色功能球约束。
3. 边界说明：审查建议中涉及修改 `App.tsx` 与 `BottomNavigation.tsx` 以门控 `.mini-player` 与 `hasRecoveryBadge` 的部分越出了本轮允许编辑文件清单，已严格保留未动，留待主容器轮次联动收敛。
- **落地结果**：1) prototype/src/data/mockData.ts (L21-L25): 新增 `RECOVERY_TASK_SPEC` 常量（bookId/bookTitle/totalChapters）。
2) prototype/src/components/BookshelfScreen.tsx (L2, L62-L295, L302-L327, L389-L416, L495): 抽离 `renderEmptyStateCard` 复用空态 L1 卡片；为 `listen` Tab 补齐 `emptyMode || books.length === 0` 空态护栏与空态隐藏特定书目 `新建配音`；基于 `RECOVERY_TASK_SPEC` 收敛 `hero-recovery-well` 仅在 `activeBook.id === RECOVERY_TASK_SPEC.bookId && !isRecoveryComplete` 时显示，并在 `recoveryDoneChapters >= totalChapters` 时禁用队列主按钮并切换为 `已全部合成`；新增 `isImportingSample`（160ms 防连点锁+卸载清理）、`.shelf-state-enter` 过渡与 `.screen-scroll--empty` 底部安全区类名。
3) prototype/src/styles/bookshelf.css (L18-L20, L517-L541): 新增 `.screen-scroll--empty` 安全边距覆写、`@keyframes shelfStateEnter` / `.shelf-state-enter` 入场微动效，以及 `.empty-actions button:disabled`、`.hero-cta-row button:disabled`、`.card-action-row button:disabled`、`.hero-recovery-well__main:disabled`、`.hero-recovery-well__close:disabled` 统一禁用态样式。

## 第 049 轮 · [Agent 面板与播放器叠层] 在全屏播放器上方唤起 Agent 半屏调音时的交互衔接
- **审查文件**：`prototype/src/components/AgentSheet.tsx`, `prototype/src/styles/agent.css`
- **独立审查发现（high）**：检查 `prototype/src/components/AgentSheet.tsx` 与 `prototype/src/styles/agent.css` 在 `contextSource === 'player'` 时从全屏播放器唤起半屏调音的衔接逻辑，发现 2 处真实交互逻辑与语境瑕疵（`agent.css` 在半屏/全屏叠层高度、L1 `.lg-surface-sheet` -> L2 `.lg-plaque` -> L3 `.lg-well` 同心圆角及 360x800 适配上均无几何或透彩偏移）：

1. **`getDefaultAgentState` 未感知 `contextSource === 'player'`（`AgentSheet.tsx` L46–69）**：
   默认听书书籍为 `mysteries`（《诡秘之主》）。当用户在全屏播放器点击右上角『唤起 Agent 调音』按钮（`PlayerScreen.tsx` L196 `onOpenAgentTune()`，此时 `pendingPrompt` 为 `null` 且 `contextSource === 'player'`）时，`getDefaultAgentState(activeBook, recoveryDoneChapters)` 仍优先命中 `if (book.id === 'mysteries')`（L50），返回 `focalView: 'recovery'` 与 `leadSummary: '第 30 章中断，已缓存章节自动复用'`，弹出的是“断点续跑”卡片而非“克莱恩·莫雷蒂 · 候选声线”调音卡片，与播放器『调音』入口预期严重脱节。

2. **`contextSource` 切换及从 `closed` 无指令重开时未同步重置默认调音视图（`AgentSheet.tsx` L89–93, L206–234）**：
   `AgentSheet` 在 `mode === 'closed'` 时仅返回 `null`（L268）而保持挂载，且 L206–220 的 `useEffect` 仅监听 `prevBookIdRef.current !== activeBook.id`。因此即便修复了 `getDefaultAgentState`：① 从书架（`contextSource === 'bookshelf'`）进入同本书的播放器（`contextSource === 'player'`）再点击『调音』，因 `activeBook.id` 未变，仍停留在旧的 `'recovery'` 视图；② 若此前在 Agent 中执行过搜索/外观切换，关闭后再次从播放器点击『调音』（无 `pendingPrompt`），会保留旧的 `lastUserQuery` 与 `focalView`（如 `'book-search'` / `'pref-undo'`），无法回到当前听书角色调音语境。

3. **输入框占位文案可更贴合播放器调音语境（`AgentSheet.tsx` L788）**：
   `unified-input-pill__field` 的 `placeholder` 固定为 `"说一句你想听的风格或调整…"`，在 `contextSource === 'player'` 时可微调为 `"说一句想调的声线、语气或外观…"`（字数相近，0px 布局影响）。
- **改进建议**：在 `prototype/src/components/AgentSheet.tsx` 中进行最小外科手术式修正（`prototype/src/styles/agent.css` 无需改动，保留现有三级同心透彩与零偏移布局）：

1. **为 `getDefaultAgentState` 增加 `contextSource` 参数（L46–69, L89）**：
   ```ts
   function getDefaultAgentState(
     book: BookItem,
     recoveryDoneChapters: number,
     contextSource: 'bookshelf' | 'player'
   ): { focalView: FocalView; leadSummary: string } {
     if (contextSource === 'player') {
       if (!book.hasMultiVoice || book.cast.length === 0) {
         return {
           focalView: 'cast-plan',
           leadSummary: `《${book.title}》尚未配音，可先生成多角色声线方案`,
         };
       }
       const primaryChar =
         book.cast.find(
           (c) => c.id === 'klein' || c.roleType === 'original' || c.roleType === 'ip'
         ) ?? book.cast[0];
       return {
         focalView: 'voice-refine',
         leadSummary: `正在收听《${book.title}》，可直接微调「${primaryChar.name}」声线或说明想要的语气`,
       };
     }
     if (book.id === 'mysteries') {
       return {
         focalView: 'recovery',
         leadSummary:
           recoveryDoneChapters >= 42
             ? '42 章已全部合成，可直接收听'
             : `第 ${recoveryDoneChapters} 章中断，已缓存章节自动复用`,
       };
     }
     if (!book.hasMultiVoice) {
       return {
         focalView: 'cast-plan',
         leadSummary: `《${book.title}》尚未配音，已按题材预设多角色声线方案`,
       };
     }
     return {
       focalView: 'voice-refine',
       leadSummary: `已关联《${book.title}》，可直接微调角色声线或调整外观`,
     };
   }
   ```
   L89 同步改为 `const initialDefaults = getDefaultAgentState(activeBook, recoveryDoneChapters, contextSource);`。

2. **在 `closed -> half/full`（无 `pendingPrompt`）或 `activeBook.id` / `contextSource` 变化时重置默认视图（L101, L206–234）**：
   新增 `const prevModeRef = useRef<AgentSheetMode>(mode);` 与 `const prevContextSourceRef = useRef<'bookshelf' | 'player'>(contextSource);`。
   将 L206–220 调整为：
   - 当 `activeBook.id` 改变，或 `prevContextSourceRef.current !== contextSource`，或 `prevModeRef.current === 'closed' && mode !== 'closed'` 且 `!pendingPrompt` 时，重置 `contextBound(true)`、`lastUserQuery(null)`、`jobConfirmed(false)`、`prefDiff(null)`、`auditioningId(null)`、`inputValue('')`、`planBookId(activeBook.id)`、`fallbackLocks({})`，并使用 `getDefaultAgentState(activeBook, recoveryDoneChapters, contextSource)` 更新 `focalView` 与 `leadSummary`。
   - 若打开时带有 `pendingPrompt`，则保持先绑定 `contextBound(true)` 并由 L228–234 的 `handleIntent(pendingPrompt)` 接管视图，避免覆盖显式意图；同时保证 `half <-> full` 切换不丢失当前对话结果。

3. **播放器语境下的输入提示语微调（L788）**：
   将 `placeholder="说一句你想听的风格或调整…"` 改为：
   `placeholder={contextSource === 'player' ? '说一句想调的声线、语气或外观…' : '说一句你想听的风格或调整…'}`。
- **设计师评估（采纳并落地）**：经核验，审查意见指出的两处播放器唤起半屏调音交互衔接问题及输入提示语语境问题均属实，且修正零布局位移（0px 影响三档尺寸）、不破坏三级同心透彩与 TypeScript 严格类型检查：1) 提取 getLeadCharacter 并为 getDefaultAgentState 增加 contextSource 参数，使 contextSource === 'player' 时（包含《诡秘之主》）优先落地 voice-refine 声线微调卡片而非 bookshelf 专属的断点续跑卡片；2) 新增 prevContextSourceRef 与 prevModeRef，在切书、切换 contextSource 或从 closed 无 pendingPrompt 重开时重置默认调音视图与临时对话态，同时在有 pendingPrompt 时交由 handleIntent 接管且保持 half<->full 切换不丢失状态；3) 在 contextSource === 'player' 时将输入框占位文案微调为“说一句想调的声线、语气或外观…”。agent.css 未作改动。
- **落地结果**：prototype/src/components/AgentSheet.tsx (L46-91 getLeadCharacter & getDefaultAgentState, L111/L124-125/L143 refs & leadChar, L227-252 context/mode reset effect, L820-824 player placeholder)

## 第 050 轮 · [叠层互斥清理] 打开全屏播放器、Agent 面板或阅读预览时自动收起功能球快捷菜单
- **审查文件**：`prototype/src/components/PlayerScreen.tsx`, `prototype/src/styles/player.css`, `prototype/src/App.tsx`, `prototype/src/styles/base.css`
- **独立审查发现（medium）**：在 `prototype/src/App.tsx` 的叠层状态流转与互斥清理中发现真实存在的缺口（`PlayerScreen.tsx`、`player.css`、`base.css` 自身光学层级与布局表现良好）：

1. **缺少全局叠层互斥兜底 `useEffect`（`App.tsx` L125-127）**：
   - 当前仅有 `useEffect(() => { if (!playerOpen) setPlayerDrawer('none'); }, [playerOpen]);`，未对 `orbMenuOpen` 建立状态不变量保护。
   - 当 `agentMode !== 'closed'` 时，`BottomNavigation` 依然挂载在 DOM 中；一旦 `orbMenuOpen` 为 `true`，`navigation.css` L369-374 的 `.orb-menu-backdrop`（`z-index: 32`, `background: rgba(10, 16, 26, 0.14)`）会与 `agent.css` L5-12 的 `.sheet-scrim`（`z-index: 45`, `background: var(--bg-scrim)`）同时渲染，造成双层半透明遮罩叠加发黑。
   - 当 `playerOpen` 或 `specimenOpen` 打开时虽会卸载 `BottomNavigation`，但 `orbMenuOpen` 状态仍保持 `true`：一方面导致 `handleAndroidBack`（`App.tsx` L129-164，L131 优先判断 `if (orbMenuOpen)`）在用户首次按返回键/Esc 时静默吞掉一次返回事件去关闭看不见的 `orbMenuOpen`；另一方面关闭全屏层返回书架时，功能球菜单会凭空重新弹出。

2. **多处唤起全屏层或底部大抽屉的状态入口未置 `setOrbMenuOpen(false)`**：
   - `handleContinueListening`（`App.tsx` L189-204）：当 `!targetBook.hasMultiVoice`（L194-198）早退并 `setAgentMode('half')` 时，跳过了 L200 的 `setOrbMenuOpen(false)`。
   - `specimenOpen` 切换按钮（`App.tsx` L318）：仅执行 `setSpecimenOpen((v) => !v)`，未收起 `orbMenuOpen`（及 `agentMode` / `readerPreviewBook`）。
   - `BookshelfScreen` 回调（`App.tsx` L680-692）：`onContinueReading`（L682 `setReaderPreviewBook(b)`，对应 `player.css` L624 `z-index: 40` 的 `.reader-preview-layer`）、`onOpenRecoveryInAgent`（L687 `setAgentMode('half')`）、`onOpenAgentWithIntent`（L691 `setAgentMode('half')`）均未调用 `setOrbMenuOpen(false)`。
   - `BottomNavigation` 回调（`App.tsx` L704-708 `onOpenAgent` / `onOpenVoiceAgent`、L730 `onOpenPlayer`）以及 `AgentSheet` 回调 `onJumpToPlayer`（`App.tsx` L828-833）自身未显式清理 `orbMenuOpen`（`onJumpToPlayer` 也未清理 `readerPreviewBook` 与 `specimenOpen`）。
   - URL 参数初始化（`App.tsx` L41-55）：若同时传入 `?orbmenu=1` 与 `view=player` / `specimen=1` / `agent=half|full`，初始即处于叠层冲突态。

3. **播放器子抽屉与 Agent 面板的 `.sheet-scrim` 潜在双层叠加**：
   - `PlayerScreen.tsx` L396-397 在 `drawer !== 'none'` 时渲染 `.sheet-scrim`（`z-index: 45`）。L580 按钮主动调用了 `onChangeDrawer('none')`，但 `App.tsx` L468-484（评审台快切 Agent）和 L753-756（`onOpenAgentTune`）唤起 Agent 时未清理 `playerDrawer`，若此时已有子抽屉打开，两层 `.sheet-scrim` 会叠加。
- **改进建议**：在 `prototype/src/App.tsx` 中执行以下最小化状态互斥收敛（0px 布局改动，不触碰三档透彩与三级同心容器样式）：

1. **在 `App.tsx` L41-55 初始化后，对 `orbMenuOpen` 初始值做互斥归一化**：
   若初始 `playerOpen || specimenOpen || agentMode !== 'closed'` 为真，则 `orbMenuOpen` 初始强制为 `false`：
   ```ts
   const hasBlockingOverlay =
     playerOpen || specimenOpen || agentMode !== 'closed' || Boolean(readerPreviewBook);
   ```
   （可在 `useState<boolean>` initializer 内直接读取 `view` / `specimen` / `agent` 参数决定 `orbMenuOpen`，避免首次渲染闪出遮罩。）

2. **在 `App.tsx` L125-127 旁补充叠层互斥清理 `useEffect`**：
   ```ts
   useEffect(() => {
     if (playerOpen || specimenOpen || agentMode !== 'closed' || readerPreviewBook) {
       setOrbMenuOpen(false);
     }
   }, [playerOpen, specimenOpen, agentMode, readerPreviewBook]);

   useEffect(() => {
     if (agentMode !== 'closed') {
       setPlayerDrawer('none');
     }
   }, [agentMode]);
   ```

3. **同步加固 `App.tsx` 显式状态流转入口，确保同一事件周期内即刻清理，不依赖下一帧渲染**：
   - `handleContinueListening`（L194-198）：在 `!targetBook.hasMultiVoice` 早退分支内补充 `setSpecimenOpen(false); setOrbMenuOpen(false); setReaderPreviewBook(null);`。
   - L318 `specimenOpen` 切换：打开对照页时同步 `setOrbMenuOpen(false); setAgentMode('closed'); setReaderPreviewBook(null);`。
   - L680-692 `onContinueReading` / `onOpenRecoveryInAgent` / `onOpenAgentWithIntent`：均显式调用 `setOrbMenuOpen(false)`。
   - L704-708 & L730 `onOpenAgent` / `onOpenVoiceAgent` / `onOpenPlayer`：均显式调用 `setOrbMenuOpen(false)`。
   - L753-756 `onOpenAgentTune`：补充 `setPlayerDrawer('none'); setOrbMenuOpen(false);`。
   - L828-833 `onJumpToPlayer`：补充 `setOrbMenuOpen(false); setReaderPreviewBook(null); setSpecimenOpen(false);`。
- **设计师评估（采纳并落地）**：接受并落地审查意见。原实现在 orbMenuOpen 与全屏播放器/Agent 面板/阅读预览/微距对照页之间缺少全局互斥不变量与部分事件入口同步清理，会导致 .orb-menu-backdrop 与 .sheet-scrim 双层遮罩叠加发黑、返回键首按被隐藏的 orbMenuOpen 静默吞掉、以及从播放器或评审台切入 Agent 时与 playerDrawer 的 .sheet-scrim 冲突。本次仅在 prototype/src/App.tsx 内做纯状态流转收敛，0px 布局改动，不触碰三档透彩与三级同心光学样式，不破坏返回栈优先级与 TypeScript 类型约束。
- **落地结果**：prototype/src/App.tsx: L52-56 归一化 orbMenuOpen 初始状态；L130-140 新增叠层互斥清理 useEffect（阻断性叠层收起 orbMenuOpen、Agent 展开清理 playerDrawer）；同步加固 L208-217 handleContinueListening、L335-343 specimenOpen 切换、L493-511 评审台快切 Agent、L707-722 BookshelfScreen 回调、L734-767 BottomNavigation 回调、L790-795 onOpenAgentTune 及 L867-875 onJumpToPlayer 状态流转入口。
