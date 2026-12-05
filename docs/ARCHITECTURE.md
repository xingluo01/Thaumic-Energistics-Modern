# 架构与源集约定

改代码前先读本页。这里定义本模组必须遵守的分层与源集约定。

## 源集

| 源集 | 路径 | 用途 |
|---|---|---|
| `main` | `src/main/java` | 双端通用逻辑、注册、网络、配方与数据生成 |
| `client` | `src/client/java` | 只在本端加载的 screen、渲染、输入处理 |
| `test` | `src/test/java` | GameTest，由 `runGameTestServer` 执行 |
| generated | `src/generated/resources` | `runData` 产物，作为 `main.resources` 的附加目录 |

`src/main` 下若出现 `client` 子包，其中类必须带 `Dist.CLIENT` 防护；能放进 `src/client/java` 的就别放 `src/main`。

## 包职责

```text
com.xingluo.thaumicenergistics_modern/
├── ThaumicEnergisticsModern.java  @Mod 入口，构造器接收 IEventBus/ModContainer，注册各 DeferredRegister
├── item/ block/ entity/   内容实体，各自集中注册
├── network/               CustomPacketPayload 与双端 handler
├── data/                  配方、tag、loot table、模型生成器
├── integration/           可选模组集成，一个邻居一个子包
├── addons/                附加子内容，一个主题一个子包（见 ADDONS.md）
└── client/                仅客户端调用的类；必须做 Dist 防护
```

注册入口保持在 `@Mod` 构造器中显式调用，不用静态上下文获取模式。新增 `DeferredRegister` 要同时挂到 mod event bus。

## 从 1.21.1_dev 迁入的功能

- `addons/arcaneencoding/`：ME 奥术编码终端（面板、独立无线、AE2WTLib 通用终端模式），自带物品/部件/菜单/网络与资源；知识核心仍用 TECE 的 `thaumicenergistics_ce:knowledge_core`。
  - 编码模式由 `ArcaneEncodingMode` 表达，存在宿主上（部件写 NBT、无线版写 `ArcaneEncodingDataComponents.MODE`），菜单只认 `ArcaneEncodingStorage` 接口。
  - **形态即菜单类型**：知识核心与标准是两个独立注册的 `MenuType`（面板 `arcane_encoding_terminal` / `arcane_encoding_terminal_standard`，无线同名带 `wireless_` 前缀），`MenuArcaneEncodingTerminal` 是公共抽象骨架，按构造器给定的形态只加自己那组槽（核心槽 + 21 格镜像 / 空白样板 + 产物槽）；宿主 `getMenuType` 按存的模式返回对应类型。
  - **布局全部由样式文档描述**：两种形态各一份（`screens/arcane_encoding_terminal.json` 与 `..._standard.json`），各写各的槽位、底板、样板面板与网络工具面板坐标，不用 `slots.<id>.hidden`；屏幕按菜单自带的形态挑文档、挂控件、画随数据变化的读数。
  - 切换形态走服务端换容器：`switchForm()` 写宿主模式 → 按另一类型 `MenuOpener.open`，客户端随开屏包被动换屏（同 AE2WTLib 通用终端换终端）。不要在这里调 `closeContainer()`：AE2 的菜单 provider 对「当前容器也是 AE 菜单」返回 false，`ServerPlayer.openMenu` 因此不发关闭包，客户端只收开屏包；显式关容器会多出一帧空屏，正是原先「闪一帧」的来源。客户端不重建界面、不做首帧抑制。
  - 两份文档都在本模组命名空间下（`StyleLoader` 优先取 `thaumicenergistics_modern:screens/`）；`assets/ae2/screens/` 下的同名副本只用于覆盖 TECE 自带编码终端的界面，改布局时两处都要改。
- `integration/jei/`：奥术编码 JEI 配方转移，JEI 为可选前置，门控类不含 JEI 类型签名。
- `addons/arcanecrafting/`：奥术合成终端现代化增量，只以附加 Mixin/事件挂接 TECE 2.7.6+，不复制上游类。
- `assets/thaumicenergistics_ce/guides/thaumicenergistics_ce/guide/`：GuideME 四语指南页，挂在 TECE 那本指南（`thaumicenergistics_ce:guide`）下，靠资源包排序排在上游之后。界面左侧的指南按钮由 AE2 的 `AEBaseScreen` 自带，指向哪一页只写在各自样式文档的 `helpTopic` 里（完整页 id，如 `thaumicenergistics_ce:arcane-encoding.md`）；`client/ModernGuide` + `AEBaseScreenGuideTopicMixin` 只负责把带命名空间的页 id 翻成 `<ns>:guide` 下的锚点，界面类不持有页名。

JEI「从物品提取要素」页已迁入 `Thaumaturge-JEI`，不在本仓重复实现。纯上游 Bug 修复留 TECE，本仓只承接新功能。

## 覆盖上游资源

本仓对 `thaumicenergistics_ce` 命名空间做**运行时资源覆盖**，用于换掉上游 2.7.6 尚未采纳的美术：

```text
src/main/resources/assets/thaumicenergistics_ce/
├── models/item/arcane_crafting_terminal.json          物品模型（改用新正面三层图）
├── models/item/alchemy_provider_connection.json       物品模型（几何居中 + 展示角度对齐 AE2 无线访问点）
├── models/parts/arcane_crafting_terminal_{base,off,on,has_channel}.json
└── textures/part/arcane_crafting_terminal/*.png       6 张 16×16 亮度分层图
```

规则：

- 只覆盖**文件名与上游一致**的文件。上游 Java 按固定 id 取模型，文件名一改就再也取不到。
- 覆盖必须成对：模型 json 里引用的纹理要一起放进来，否则模型缝合成紫黑格。
- 覆盖的资源如果上游根本没渲染（例如 `arcane_crafting_terminal_has_channel.json` 在 2.7.6 里只被缝合、从不使用），还要在代码里把引用改绑过去，见 `ArcaneCraftingAddon#registerClient`。
- 依赖声明里的 `ordering="AFTER"` 是覆盖生效的前提：它保证本模组的资源包排在上游之后。

形状一类的**代码**没法靠资源覆盖：ME 炼金无线接收器的选区和碰撞盒是上游方块没覆写 `getShape` 造成的整格，只能由 `mixin/AlchemyConnectionShapeMixin` 把两个方法并进目标类，盒子本体在 `addons/alchemyprovider/AlchemyConnectionShapes`。盒子按模型元素换算：法兰机身一段（横截面 5~11 像素、纵深 4.5 像素）加细插头一段（横截面 6.4375~9.5625 像素、再深 2.5 像素），六个朝向各一份，别改回整格或单一大盒。这是临时桥，同样的改动在 TECE 侧已写好，等上游发版后连同物品模型覆盖一起删。

**不要**覆盖 `textures/gui/*.png` 这类界面底图，除非同时把对应的槽位布局一起移植。界面底图与 `Screen*` 的槽位坐标是同一套设计，只换图会整屏错位。

## Mixin 配置文件

| 文件 | 目标 | 说明 |
|---|---|---|
| `thaumicenergistics_modern.mixins.json` | 上游/邻居类 | 缺省配置，包 `...thaumicenergistics_modern.mixin` |
| `arcanecrafting.mixins.json` | 奥术合成终端 | 包 `...addons.arcanecrafting.mixin`，含 client 段 |
| `arcanecrafting.ae2wtlib.mixins.json` | 无线奥术合成终端宿主 | 自带 `AE2WTLibMixinGate`，缺 ae2wtlib 时整份配置跳过 |

每个配置的 `package` 必须是 mixin 类所在的真实包；条目写**相对该包**的路径，写全限定名会拼出不存在的类。可选依赖相关的 mixin 不能靠 `requiredMods` 之类的声明门禁，要用 `MixinConfigPlugin` 在应用前判断，否则目标类的父类型缺失会直接崩在 mixin 阶段。

## 可选集成

按"mod id 门禁 + 类型隔离"处理：门禁类只做 `ModList.get().isLoaded()` 判断，带第三方类型的桥接类放 `integration/<modid>/`，只在门禁通过后加载。缺邻居时整包仍要能加载，禁止让可选类型出现在总是加载的类签名里。

**注意 ae2wtlib 的实际依赖等级**：它在 `neoforge.mods.toml` 里仍是 `optional`，但 TECE 2.7.6 的 `@Mod` 构造器无条件调用 `AE2WTIntegration.registerTerminals()`，该类的常量池里有 `de.mari_023.ae2wtlib.api.terminal.ItemWT`，缺 AE2WTLib 时 TECE 自己就在构造阶段 `NoClassDefFoundError`。所以：

- dev 运行期必须带 AE2WTLib（`build.gradle` 里已用 `localRuntime` 声明，api 类由它的 jar-in-jar 提供）；
- 本仓自己的代码仍按可选依赖写，上游修好之后无需改本仓。

## 数据生成

模型、blockstate、语言、配方、tag 由生成器产出到 `src/generated/resources/`。生成器改动提交后跑一次 `./gradlew runData`，把产物一并提交；生成目录里的文件不手改。

## 用户可见文本

面向玩家的文案放 `assets/<modid>/lang/en_us.json`，逻辑里只持有稳定的 key。`runData` 末尾做一次缺失 key 校验；配置项要同时提供 label 与 tooltip 两条键。

## 状态与同步

同步放在服务端主线程 tick 末尾执行，不启用 loader 的异步 sync 线程：中间态会把进度显示覆盖成 0/0。配方或批量操作走"快照 → 模拟 → 提交"，提交失败必须回到快照状态。

## 编码终端回填契约

奥术编码终端要回答一个 AE2 由框架包办的问题：产物槽里的样板变了，什么时候把它的九宫格与开关反解回编辑格。

**判据只有一条**：这张样板的格式是否在 AE2 的分派表内。在表内就交给 `PatternEncodingLogic`（库存监听 + 格式解析）；不在表内（自定义 `CustomData` 的奥术样板、特殊合成样板）就必须自己判。

**本仓的形态**：编码开始时的状态（模式、核心索引、开关）在宿主侧，样板格式的解析与反填在菜单侧，判据是内容相等而不是事件。链路固定四步，写在 `MenuArcaneEncodingTerminal#syncPatternOutput` 上：内容比对 → 推进基线副本 → 无条件覆盖九宫格 → 有开关记录才补三开关。三条约束（内容哈希不用 `ItemStack#hashCode`、基线与槽内容不能是同一引用、`refreshPreview` 必须排在反填之后）同步写在方法注释里，改动前先读。

**不用每 tick 重载的理由**：AE2 靠 `onChangeInventory` 分派，它只认自己的样板格式；我们轮询一次内容比对拿到同样效果，代价是每 tick 一次组件表 `equals`，20 tps 下可忽略。写入自身（编码、载入）走 `setPatternOutput` 同步基线，因此不需要 AE2 那种 `isLoading` 抑制标志。

**邻居实现对照**（口径：1.21.1 / AE2 19.x，引力科技为 1.20.1）：

| 实现 | 样板格式 | 回填 |
|---|---|---|
| AE2、AE2WTLib | 标准 | 宿主 `PatternEncodingLogic` 库存监听 |
| 水晶科技 | 标准 | 直接继承 AE2，只重写 `clear()` |
| 闪电科技 | 标准 + 自家 Overload 样板（由标准样板生成） | 复用 `PatternEncodingLogic`，菜单不碰输出槽 |
| 引力科技 | 标准 + 附加组件 | 网格交 AE2，附加状态在菜单 `broadcastChanges` 用 `ItemStack.matches` + 基线副本 + `encoding` 抑制标志 |
| AE2-Crafting-Integration | 自定义 `AugmentedPattern` | 菜单 `broadcastChanges`，组件数据相等 + 身份快路 + 编码记账 |

结论：没有一家把编码逻辑搬进宿主。自定义格式一律在菜单里用内容比对补，本仓的形态是主流写法。

**扩展规则**：将来要给终端加"会话草稿"这类不属于单张样板的状态（多产出预览、闭环种子），放宿主接口的读写方法（对照闪电科技的 `TianshuPatternTerminalHost`），不要放菜单字段——切换形态会换掉整个菜单实例，只有宿主是连续的。

**回归**：`gametest/ArcaneEncodingGameTests` 用 `./gradlew runGameTestServer` 跑占位水晶补全、样板开关读写与特殊配方负例（11 条，结构模板 `data/<modid>/structure/empty.nbt`，两者都不打进发布 jar）。判据改动先跑这一组；菜单与产物槽那一层仍需实机。

**GameTest 写法**：每个用例都必须显式 `helper.succeed()`，只返回不表态会被判「100 tick 内没有成功也没有失败」。
