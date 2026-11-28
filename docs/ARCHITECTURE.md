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
  - **布局全部由样式文档描述**：两种模式各一份（`screens/arcane_encoding_terminal.json` 与 `..._standard.json`），底板/样板面板/空槽覆盖层是文档里的 `images` + 背景面板控件，槽位显隐用 `slots.<id>.hidden`（菜单需覆写 `canSlotsBeHidden` 放行），网络工具面板坐标也各写各的。屏幕只按模式挑文档、挂控件、画随数据变化的读数。
  - AE2 不能热换样式文档，切模式靠重建界面：屏幕在渲染期登记、`ClientTickEvent.Post` 里 `setScreen`。`AbstractContainerScreen.removed()` 不发关闭包，容器在服务端仍开着。
  - 两份文档都在本模组命名空间下（`StyleLoader` 优先取 `thaumicenergistics_modern:screens/`）；`assets/ae2/screens/` 下的同名副本只用于覆盖 TECE 自带编码终端的界面，改布局时两处都要改。
- `integration/jei/`：奥术编码 JEI 配方转移，JEI 为可选前置，门控类不含 JEI 类型签名。
- `addons/arcanecrafting/`：奥术合成终端现代化增量，只以附加 Mixin/事件挂接 TECE 2.7.6+，不复制上游类。
- `assets/thaumicenergistics_modern/guides/`：GuideME 四语指南与独立指南书 `guideme_guides/guide.json`；原有 TECE 条目仍指向 CE 命名空间。

JEI「从物品提取要素」页已迁入 `Thaumaturge-JEI`，不在本仓重复实现。纯上游 Bug 修复留 TECE，本仓只承接新功能。

## 覆盖上游资源

本仓对 `thaumicenergistics_ce` 命名空间做**运行时资源覆盖**，用于换掉上游 2.7.6 尚未采纳的美术：

```text
src/main/resources/assets/thaumicenergistics_ce/
├── models/item/arcane_crafting_terminal.json          物品模型（改用新正面三层图）
├── models/parts/arcane_crafting_terminal_{base,off,on,has_channel}.json
└── textures/part/arcane_crafting_terminal/*.png       6 张 16×16 亮度分层图
```

规则：

- 只覆盖**文件名与上游一致**的文件。上游 Java 按固定 id 取模型，文件名一改就再也取不到。
- 覆盖必须成对：模型 json 里引用的纹理要一起放进来，否则模型缝合成紫黑格。
- 覆盖的资源如果上游根本没渲染（例如 `arcane_crafting_terminal_has_channel.json` 在 2.7.6 里只被缝合、从不使用），还要在代码里把引用改绑过去，见 `ArcaneCraftingAddon#registerClient`。
- 依赖声明里的 `ordering="AFTER"` 是覆盖生效的前提：它保证本模组的资源包排在上游之后。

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
