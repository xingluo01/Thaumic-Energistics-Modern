# 未发布改动

待发改动累计在这里。发版时整段并入 `CHANGELOG.md`，并把本文件清空回下面的骨架。格式见 `docs/CHANGELOG_STYLE.md`。

## Unreleased

### Added
- 奥术编码终端标准模式下，网格为空时点编码按钮会把产物槽里的奥术样板**还原成空白样板**（保留数量），误编的样板不用手动拆；tooltip 会显示「把奥术样板还原为空白样板」。
- 奥术编码终端新增编码模式开关（界面左侧公共按钮区，图标取 `states.png` 的 `(0,32)` 与 `(16,32)`）：知识核心模式为默认，标准模式改用空白样板产出奥术样板。模式持久化在部件 NBT 与无线终端物品组件上，切换后关界面重开仍保持。
- 标准模式新增两个槽位：空白样板槽（`BLANK_PATTERN`，147/165）与编码产物槽（`ENCODED_PATTERN`，与知识核心槽同格 147/118），直接沿用 AE2 样板编码终端那两个槽的实现（`RestrictedInputSlot` 的 `BLANK_PATTERN` / `ENCODED_PATTERN` 类型），空槽显示对应幽灵图标。
- 空白样板槽常驻 4 个空白样板：不足时自动从网络补货（网络无货按 20 tick 退避重试），槽本身仍按原版 64 上限堆叠；切回知识核心模式时按「网络 → 玩家背包 → 掉落物」退回剩余样板与未取走的产物。
- 标准模式隐藏知识核心槽、21 格核心样板镜像与空槽覆盖层，并把网络工具面板挪回 AE2 默认位置（槽位 `right 20 / bottom 84`，面板 `right 21 / bottom 90`）。
- 迁移 `Thaumic Energistics CE` `1.21.1_dev` 分支的奥术合成栏样式与底图，覆盖发布版 2.7.6.1 尚未合并的布局改动。
- 基于 `MC-1.21.1-Mod-Template` 初始化 `Thaumic Energistics Modern`（`mod_id: thaumicenergistics_modern`）独立仓库与 NeoForge 1.21.1 构建骨架，对齐 `Thaumic Energistics CE 2.7.6`、`Thaumaturge 1.1.1`、`AE2 19.2.17` 与可选 `AE2WTLib` / `JEI` / `GuideME` / `Curios` 依赖基线。
- 迁入 ME 奥术编码终端：面板、独立无线与 AE2WTLib 通用终端模式，含九格编码网格、知识核心读写与配方/研究/模型资源。
- 迁入奥术编码 JEI 配方转移：奥术工作台配方一键填入编码网格，JEI 缺装时保持零类加载。
- 迁入 GuideME 独立四语指南书，覆盖奥术编码与现代化扩展条目。
- 迁入奥术合成终端现代化增量：通过附加 Mixin 挂接 TECE 2.7.6+，不改动上游类。
- 覆盖奥术合成终端的部件美术：新增 6 张亮度分层正面纹理，重组 `models/parts/` 四个状态模型与物品模型，改用 AE2 标准监控器底面与侧板。
- 新增 `AE2WTLibMixinGate`：按类存在性决定是否应用 AE2WTLib 相关 mixin，缺依赖时整份配置跳过而非崩溃。

### Changed
- 前置基线升级到 `thaumicenergistics_ce` 2.7.6.3（CurseForge file `9881810`），版本区间改为 `[2.7.6.3,)`。
- 2.7.6.3 已把奥术终端的源质访问默认设为开启，本仓不再强制覆写 `arcaneEssentiaAccess`，玩家主动关闭的设置会生效。
- Thaumaturge 的版本需求下调到 `>= 1.1.0`（TECE 2.7.6.1 本身按该版本测试）；默认构建坐标仍用 1.1.1，区间的下限只放宽兼容性。
- **指南并入「神秘能源」那本书**：删除本仓独立的 `guideme_guides/guide.json` 与 `guides/thaumicenergistics_modern/` 目录，三个页面（奥术编码 / 奥术合成 / 自动化，四语）改放到 `assets/thaumicenergistics_ce/guides/thaumicenergistics_ce/guide/` 覆盖上游同名页，`navigation.parent` 指向上游目录页。不再出现两本同名书。
- **新增研究页「神秘能源学：新篇」**（`thaumaturge/research_category/thaumicenergistics_modern.json`），两个研究迁入并改名：`论现代化`（前置 `base_energistics`，解锁 ME 奥术编码终端）与 `无线奥术编码`（前置 `论现代化`，解锁无线奥术编码终端），论点文案重写。
- 奥术样板显示名改为「奥术合成样板」（覆盖 `item.thaumicenergistics_ce.arcane_pattern` 的中英文本）。
- 编码终端模式按钮文案改为「标准编码模式 / 样板编入奥术合成样板」与「知识核心编码模式 / 样板编入知识核心」。
- **AE2WTLib 改为强依赖**：无线奥术编码终端不再自带独立实现，统一走通用终端（`ItemWT`）。删掉 `ItemWirelessArcaneEncodingTerminal` 与 `WirelessArcaneEncodingTerminalMenuHost`，`ArcaneEncodingAddon` 里的依赖回退分支、屏幕注册回退与 `AE2WTIntegration.enabled()` 判断一并移除；`build.gradle` 由 `localRuntime` 改为 `implementation`，`neoforge.mods.toml` 增加 `ae2wtlib` 的 `required` 依赖并把 `ae2wtlib_api` 从 `optional` 改为 `required`。
- 奥术合成终端补登源质访问卡时带上 tooltip 分组键（`item.thaumicenergistics_ce.arcane_crafting_terminal`）：上游部件版那条没传分组键，卡片 tooltip 里看不到这台机器，看起来像「未注册」。
- **修复源质访问卡在奥术合成终端上完全不可用**：TECE 2.7.6.1 的配置项 `arcaneEssentiaAccess` 默认 `false`，关着时同时做了四件事——升级槽 `isValidForSlot` 拒收该卡、「可用升级」列表删掉该卡、关掉一个升级槽、`essentiaAccessGranted` 返回 false。现在在公共初始化里把该项置 `true`，与 TECE `1.21.1_dev` 的行为对齐（dev 分支已把这套开关整体删除）。
- 编码终端升级槽的提示补上「可用升级：」标题行：新增 `ArcaneEncodingUpgradeTooltipMixin`，按 TECE `1.21.1_dev` 的 `ArcaneUpgradeTooltipMixin` 写法 hook `UpgradesPanel` 构造器，对编码终端（部件 / 无线）在列表非空时把标题插到最前。AE2 的终端类界面本身没有这行（只有 `UpgradeableScreen` 才有），TECE 的判定只认它自己的物品，所以本仓的编码终端一直漏在外面。
- 合成终端副标题固定显示「奥术合成」：上游发布版在 `init()` 里把 `crafting_grid_title` 顶成了终端物品名（面板版「ME奥术合成终端」、无线版「无线奥术合成终端」），dev 分支已删掉该行。本仓用 mixin 在 `init` 末尾改回固定文案并还原字号。
- 编码模式的状态值改为 **1 = 知识核心 / 2 = 标准**（`ArcaneEncodingMode.value()`），不再用 `ordinal()`：0 读起来像「关」，也经不起枚举调整顺序；`0` 现在专门表示「客户端还没拿到宿主值」。存档 NBT 与物品组件同步改用这个整数。
- 无线终端的编码设置抽到 `ArcaneEncodingItemStorage` 默认方法：独立无线终端与 AE2WTLib 通用终端只是同一个物品堆的两种包装，六个存取器原先各抄一份，现在只需提供 `getItemStack()`。
- 样式文档按「先继承、后覆盖」重排：新增 `arcane_encoding_terminal_base.json` 放两种模式共用的部分（终端外形、合成底板、四个按钮、Vis 与要素锚点），`arcane_encoding_terminal.json` 与 `..._standard.json` 只声明各自差异，重复的槽位/图片/控件声明全部去掉。
- 奥术编码终端的界面改为**样式文档驱动**：两种编码模式各一份 JSON（`arcane_encoding_terminal.json` / `..._standard.json`，无线与 AE2WTLib 版各有 `_standard` 变体），底板、3×7 样板面板、空槽覆盖层改由 `images` + 背景面板控件描述，槽位显隐用 `slots.<id>.hidden`，网络工具面板的坐标各写各的。屏幕里的坐标常量与整段 `drawBG` 绘制代码随之删除，切模式改为重建界面（渲染期登记、下一个客户端 tick 换界面）。
- 菜单的槽位显隐从 `setActive` 改为 `setSlotEnabled`，并覆写 `canSlotsBeHidden` 放行编码终端自己的四组语义；空样板水印改由槽位图标绘制。
- 布局改由样式文档定位后，不再需要手写槽位坐标，访问转换器（放开 `Slot.x/y`）与相关构建声明一并去掉。
- 前置基线升级到 `thaumicenergistics_ce` 2.7.6.1（CurseForge file `9846382`），版本区间改为 `[2.7.6.1,)`；上游 PR #13 已修复的升级槽显隐 mixin 随之撤销，避免钩子失效。
- 奥术合成栏对齐 `1.21.1_dev`：样式与底图完整覆盖；上游小按钮保留本体与持久化，仅由 mixin 重定位到新样式坐标，并补画 `visUpcoming`。
- 开发环境按「神秘 + AE2」类型补齐 dev mod 组：新增 AE2-JEI 桥接、Thaumaturge 生态前置与标准基线；客户端专属 mod 改走 `clientLocalRuntime`，不再只加载本体依赖。
- 拆分 mixin 配置：通用、奥术合成终端、奥术合成终端（AE2WTLib）各一份，`package` 与类实际所在包对齐。

### Fixed
- 奥术合成终端的晶体槽只按物品识别：部件容器只检查物品 ID，两种无线宿主甚至没有过滤器；AE2 的物品转移走容器 `isItemValid` 而不走 `CrystalSlot.mayPlace`，于是「通用晶体」（无要素组件）或别的要素的晶体能塞进任意槽位。之后 `hasCrystals` 找不到配方需要的要素，合成会被判成材料不足或变化，表现就是预览槽有产物、点击却报「无匹配」。现在三种宿主的晶体槽都按槽位绑定的元质校验插入，并避免与 TECE `1.21.1_dev` 内置的网络晶体合并重复计算。
- 切到标准模式后空白样板槽显示为空、必须点一下才出现：切模式会改槽位显隐，而 `AppEngSlot.getItem()` 对禁用槽返回空栈，增量同步据此记下「已发送空」，之后再启用时若值一致就不再补发。现在模式变更时整份容器内容重发一次（`ClientboundContainerSetContentPacket`），不依赖增量同步的历史值。
- 切换模式后物品列表闪一帧：重建界面会新建一个空的 `Repo`。现在重建时把旧列表条目交接给新界面，在它的 `init()` 末尾灌回，随后再向服务端请求一次全量保证一致。
- 两个编码开关（允许替代品 / 允许流体替代）关界面就回默认：现与编码模式一样存宿主上（部件 NBT `substitution` / `fluidSubstitution`，无线版组件 `SUBSTITUTION` / `FLUID_SUBSTITUTION`），缺省 `true`，老存档无此键也按 `true` 处理。
- 标准模式样板槽外框偏移 2px：`arcane_encoding_modes.png` 的 (0,80,18,18) 里 16×16 的内容从图内 (1,1) 才开始（外圈 1px 是浅色描边），dest 必须比槽位左上角再往左上各让 1px，`bottom` 应为 166 而不是 164。
- 标准模式下终端物品列表与样板槽不可见：知识核心槽原先借用 AE2 的 `STORAGE` 语义，而那个语义是终端物品列表用的，样式文档对它写 `hidden` 会把列表一起关掉。现给核心槽注册独立语义 `THAUMICENERGISTICS_MODERN_CORE_SLOT`，并在界面初始化后兜底把当前模式该显示的槽组重新打开。
- 标准模式空白样板槽与产物槽停在界面左上角：这两个槽位只写进了 `assets/ae2/screens/arcane_encoding_terminal.json`，而本模组自己的编码终端由 `StyleLoader` 加载，它优先读 `thaumicenergistics_modern:screens/` 下的同名文档——真正生效的那份没有这两个键，槽位因此从未被定位（默认落在 0,0）。现两处都补齐，并在 `assets/ae2` 副本头部加注说明各自的作用，避免再改错文件。
- 奥术合成终端摆入配方即崩溃（`IllegalStateException: Screen is missing required widget: visRequired`）：迁入的 dev 样式把这一格改名成 `visUpcoming`，而发布版 2.7.6.1 的 `drawFG` 仍按 `visRequired` 取，且只在有配方时才取——空网格能开、摆了配方就崩。现补回 `visRequired`（沿用新布局坐标）与缺失的 `visShortage`，数字交回发布版绘制，本仓不再重复画。
- 奥术合成终端「只有 tooltip、没有数字」：同一个根因，数字本应由发布版画在缺失的那一格；现悬停提示也加上 `requiredAuraVis > 0` 门槛，不再出现「有说明、没数字」的空行。
- 奥术合成终端 vis 两行文字过小：发布版 `drawAuraText` 的缩放上限写死 0.55 / 0.6，现接管绘制，`visRequired` 与 `visAvailable` 改为动态最大 0.8（装不下仍按条带宽度往下缩），灵气不足那行保持原比例。
- 编码模式切换按钮图标不显示：图标原先用 `graphics.blit` 落在 z=0，被 `IconButton` 画在 z=2 的底框盖住；改用 `Blitter` 以 `zOffset(3)` 绘制，与 AE2 原生图标同层。
- 奥术合成终端 vis 悬停提示缺失：新样式的 `visRequired` / `visAvailable` 在发布版没有对应 tooltip，现按 `1.21.1_dev` 的 `hoveredVisTooltip` 补齐；未聚焦时保留「加价 25%」那一行，与奥术工作台文案同源。
- 无线奥术合成终端沿用发布版的 `crafting_grid_title` 覆盖（`bottom: 179`），与新布局的 `177` 差 2 px 且内容本就由代码覆写；现与 `1.21.1_dev` 一致，去掉覆盖、改由父样式继承位置。
- 奥术合成终端槽位不可交互：空网格的 `CraftingInput.EMPTY` 被再次传给 `CraftingInput.of(3,3,...)`，在 `ofPositioned` 取 `items.get(0)` 越界，导致菜单初始化中断；空网格现在直接返回 null，不查表。
- 奥术编码终端 GUI 打开崩溃：`StyleLoader` 未对含 `../` 的 include 路径做 URI 规范化，NeoForge 资源包拒绝该路径并抛 `Missing screen style`；现与 AE2 的 `StyleManager` 对齐，保持先继承后声明的合并顺序。
- 创造模式标签页未注册：新增 `ModernCreativeTab`，注册 `thaumicenergistics_modern:main` 并放入两个终端；同时把终端追加进 TECE 与 AE2 的标签页。
- `AE2WTLibMixinGate` 用 `Class.forName` 探测锚点类，即使不初始化也会解析父类 `Item`，导致 Architectury 的 Item mixin 提前加载、dev 客户端崩溃；改用类文件资源探测，不触发类加载。
- 联网状态的奥术合成终端部件复用 `MODEL_ON`，导致 `arcane_crafting_terminal_has_channel` 模型只被缝合、从不渲染；现改绑到独立模型。
- 无线终端奇点槽语义软查 `SlotSemantics.get("AE2WTLIB_SINGULARITY")` 会因 AE2WTLib 未初始化而拿到 null，使奇点槽掉出滚动面板、第一个升级槽被顶掉；改为主动读取其静态字段。
- 无线终端升级槽按「有无量子桥接卡」隐藏空槽的规则会误伤其他终端，现恢复 AE2 的全可见默认。
- Shift-Click 奇点物品在 AE2WTLib 宿主上找不到槽位，现回落其语义后再转移。

### Removed
- （无）

### Deprecated
- （无）

### Security
- （无）
