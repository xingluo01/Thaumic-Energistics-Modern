# 标准 mod 安装规则

本文件回答两个问题：**怎么装**（安装方式）与**装什么**（清单与触发条件）。`docs/DEV_ENV.md` 负责坐标写法、版本地板与 dev 客户端排查；本文件负责集合与分类。

## 采集源

集合取自三个参考工程的实际 `build.gradle` / `dependencies.gradle` / 版本目录，不是主观清单：

| 代号 | 工程 | 位置 |
|---|---|---|
| T | Technical-Engineering-4 1.21.1 | `E:/GitHub/Technical-Engineering-4/Technical-Engineering-4-1.21.1` |
| A | AE2-Pattern-Disk | `E:/GitHub/AE2-Pattern-Disk` |
| E | Thaumic-Energistics-CE | `E:/GitHub/Thaumic-Energistics-CE` |

坐标一律用 Maven，禁止从整合包拷 jar。声明位置是 `localRuntime`（双端）或 `clientLocalRuntime`（仅客户端）；`compileOnly` 只提供编译期 API，不等于安装。

## 一、怎么装

1. **方式**：Maven 坐标 → `localRuntime`；仅客户端渲染类 → `clientLocalRuntime`。两者都不进成品 jar，不进 git。
2. **继承**：`configurations` 中保留 `runtimeClasspath.extendsFrom localRuntime` 与 `clientRuntimeClasspath.extendsFrom localRuntime`；MDG 的 `runClient` 走后者，缺第二行时 build 成功但 dev 客户端不加载 mod。若使用 `clientLocalRuntime`，同样补 `clientRuntimeClasspath.extendsFrom clientLocalRuntime`。
3. **顺序**：`dependencies {}` 块放在 `configurations {}` 之后，否则 `localRuntime()` 未定义。
4. **坐标来源**：Curse Maven 用 file id；Modrinth 用官方 version ID，不能用 `version_number`；同一版本号的 loader 构件要用带后缀的坐标（如 JEI 的 `-neoforge`）。
5. **重复检查**：某 mod 已由 `implementation` 声明时，不再进 `localRuntime`；同一 mod 双份会导致启动失败或行为错乱。三方 mod 的传递依赖若重复（如 Curios），用 `exclude group/module` 显式排除。
6. **本机差异**：JDK 路径、私有坐标、启动参数放 `docs/local/`，不入库。

## 二、装什么：标准必装集合

判据：三源中至少两源直接声明，且与项目主题无关（不是某个附属模组的配套）。这些构成 dev 客户端的默认基线。

| mod | 作用 | 出现源 | 备注 |
|---|---|---|---|
| JEI（或 EMI） | 配方查看器 | T / A / E | 默认 JEI；与 EMI 互斥，同一时间只启用一个 |
| Jade | WAILA 信息提示 | T / A / E | 调试方块与实体信息的标准手段 |
| GuideME | 指南书库 | T / A / E | AE2 等模组的硬前置，也是自己指南的载体 |
| Curios | 饰品槽 | T / A / E | 三源都直接声明；注意排除传递重复 |
| GeckoLib | 动画实体库 | T / A / E | Allthemodium 等硬前置 ≥4.7.5.1 |
| Modern UI | 界面库 | T / A / E | 客户端 UI 与字体渲染 |
| Sodium | 渲染优化 | T / E；A 源用 Embeddium | 统一使用 Sodium 自包含构件；Embeddium 仅作为 A 源历史记录，不再作为可选项 |
| Architectury | 多平台库 | T / E | A 源经其他模组间接带入 |
| Cloth Config | 配置界面 | T / E | 与 Mod Menu 配合实测配置页 |
| Spark | 性能诊断 | T / E | 排查 tick 与内存问题 |
| ModernFix | 启动优化 | T / E | 大型 dev 环境必需 |
| Mod Menu | Mod 配置入口 | T / E | 只为打开配置界面，不作为依赖 |
| ItemZoomer | 物品渲染调试 | T / E | 客户端专属，走 `clientLocalRuntime` |
| KubeJS + Rhino | 配方脚本 | T / E | 做脚本集成时编译与运行都需要 |
| JustEnoughCharacters | 搜索字符支持 | A / E | JEI 搜索体验；JEI 场景下默认装 |

模板本体的最小骨架只声明目标项目自己的必需依赖；上述基线按项目实际需要逐项加入，不一次性全塞进 `build.gradle`。

## 三、装什么：条件安装

规则形式：**出现触发条件 → 需要安装的特殊 mod**。这里的"出现"指项目自身依赖了该 mod，或需要与其做兼容验证。

| 触发条件 | 需要安装 | 理由 / 来源 |
|---|---|---|
| 项目依赖 AE2 | GuideME（硬前置）、AE2WTLib（无线终端 API）、AE2-JEI Integration（JEI 桥接） | AE2 缺 GuideME 直接启动失败；桥接提供机器配方与终端搜索同步。T / A / E 三源一致 |
| 做 AE2 生态兼容验证 | AE2 Pattern Disk、NEO ECO AE Extension、Mega Cells、ExtendedAE Plus、Applied Flux 等 | A 源整套 dev 名册；ECO 与 MEGA Cells 之间有版本地板联动 |
| 项目依赖 Thaumaturge | Thaumaturge 本体、Curios / GeckoLib 等其硬前置 | E 源与 TAT 项目的 dev 环境；本模组的上游即是此类 |
| 做神秘系生态验证 | Thaumic Bases、Tinkerer 移植、Forsaken Magic、Void Inspire | E 源的"奥术附属"组，全部走坐标，无本地 jar |
| 使用 LDLib2 机器框架 | LDLib2、Registrate | T 源的核心框架；Registrate 参与 jarJar |
| 做 KubeJS 集成 | KubeJS + Rhino | T / E：KubeJS 缺席时插件类不会被加载，但 dev 必须装才能实测 |
| 切到 EMI 作为配方查看器 | EMI；同时移除 JEI 与 AE2-JEI Integration | T 源明确"同一时间只启用一个"；硬依赖 JEI 的模组会因缺前置拒绝启动 |
| 做多方块/能量兼容验证 | Mekanism、Powah、Ender IO 三件套、Immersive Engineering | T 源按材料标签与配方优先级实测；部分模组要求 JEI 地板 |
| 做矿石/材料标签兼容 | All The Ores + Allthemodium + GeckoLib | T 源：ATO 与 Allthemodium 补银/锌/铱/铂家族，GeckoLib 是硬前置 |
| 做存储自动化兼容 | FTB Library、Architectury、Useless Mod + 万象担架 | T 源 dev 共存组；万象担架需要无用之物与 AE2 19.2+ |
| 做自定义配置界面实测 | Mod Menu + Cloth Config | T / E：Config 按钮读同一个 `IConfigScreenFactory` 扩展点 |
| 做星辉魔法相关兼容 | Astral Sorcery + ObserverLib，并排除 Curios 传递依赖 | T 源：ObserverLib 是硬前置，Curios 已由基线提供 |
| 做 JDK / loader 版本线验证 | 对应的 26.1.2 SDK 或 1.20.1 参考工程 | 不混进当前 1.21.1 dev 运行期，只作源码对照 |

## 四、三源集合对照

✓ = 直接声明（含 `compileOnly` 但注明）；— = 未直接声明；≈ = 由同源模组替换或间接带入。

| mod / 组 | T | A | E |
|---|---|---|---|
| JEI | ✓ | ✓（mods.toml required） | ✓（implementation） |
| EMI | ✓（仅编译，未启用） | ✓（optional） | — |
| Jade | ✓ | ✓ | ✓ |
| GuideME | ✓ | ✓ | ✓ |
| Curios | ✓ | ✓ | ✓ |
| GeckoLib | ✓ | ✓ | ✓ |
| Modern UI | ✓ | ✓ | ✓ |
| Sodium | ✓ | ≈ Embeddium | ✓ |
| Architectury | ✓ | ≈ | ✓ |
| Cloth Config | ✓ | — | ✓ |
| Spark | ✓ | — | ✓ |
| ModernFix | ✓ | — | ✓ |
| Mod Menu | ✓ | — | ✓ |
| ItemZoomer | ✓ | — | ✓ |
| KubeJS + Rhino | ✓ | — | ✓ |
| JustEnoughCharacters | — | ✓ | ✓ |
| Polymorph | — | ✓ | ✓ |
| AE2 | ✓ | ✓ | ✓ |
| AE2WTLib | ✓ | ✓ | ✓ |
| AE2-JEI Integration | ✓ | ✓ | ✓（compileOnly） |
| AE2 Pattern Disk | ✓ | ✓（自身） | ✓ |
| NEO ECO 生态 | ✓ | ✓ | — |
| Mekanism | ✓ | ✓ | — |
| FTB Library | ✓ | — | ✓ |
| Thaumaturge | — | — | ✓ |
| 神秘系附属组 | — | — | ✓ |
| LDLib2 + Registrate | ✓ | — | — |
| All The Ores / Allthemodium | ✓ | — | — |
| Ender IO 三件套 | ✓ | — | — |
| Astral Sorcery + ObserverLib | ✓ | — | — |

## 五、维护

新增 dev mod 时，先判断它属于"标准基线"还是某个触发条件下的一组，再更新对应表格，并在 `memory/YYYY-MM-DD.md` 记录坐标来源、版本地板与验证证据。坐标本身以构建脚本为事实源，本表只做规则与索引。

## 六、本项目采用：神秘 + AE2 类型

项目定位是 TECE（Thaumaturge 系）与 AE2 的现代化附加，因此同时命中「项目依赖 AE2」「项目依赖 Thaumaturge」「做神秘系生态验证」三条触发条件。dev 名册与坐标取自同类型工程 `E:/GitHub/Thaumic-Energistics-CE` 的实测配置，声明位置是 `build.gradle`。

| 组 | 采用项 | 声明位置 |
|---|---|---|
| 本体（跳过重复） | AE2、GuideME、JEI、Jade、Curios、Thaumaturge、TECE | `implementation` |
| AE2 条件组 | AE2WTLib、AE2-JEI Integration | `localRuntime` |
| Thaumaturge 条件组 | GeckoLib（硬前置）、Thaumic Bases、Tinkerer 移植、Forsaken Magic、Void Inspire | `localRuntime` |
| JEI 研究桥接 | Thaumaturge JEI Research（`thaumaturge_jei` 0.1.0，基于 `curse.maven:thaumaturge-jei-research-1837090:9867151`；自有附属，按玩家研究进度在 JEI 披露研究条目） | `localRuntime` |
| 标准基线 | Architectury、FTB Library、Spark、ModernFix、KubeJS + Rhino、JustEnoughCharacters、Polymorph、AE2 Pattern Disk、AE2 Omni Cells、Cloth Config | `localRuntime` |
| 客户端专属 | Sodium、Modern UI、ItemZoomer、Jade Addons、Fusion Connected Textures、Mod Menu、MezzConfig / GUI | `clientLocalRuntime` |

跳过项：EMI（与 JEI 互斥）、TECE 自身发布版（与源码树双份）、多方块/能量、矿石、存储自动化、星辉魔法组（当前无对应兼容代码）。`clientLocalRuntime` 由 `clientRuntimeClasspath.extendsFrom clientLocalRuntime` 接入；该行缺失时 dev 客户端不加载客户端专属 mod。
