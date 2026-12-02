# AGENTS.md

> 项目概述与快速启动见 [README.md](README.md)。本页是文档地图与动手前硬约定，给 agent 和接手人看。

## 项目身份

- 品类：`minecraft-mod`；主线：Minecraft 1.21.1 / NeoForge 21.1.265（运行区间 `[21.1.248, 21.2.0)`） / Java 21。
- 定位：`Thaumic Energistics CE`（`>= 2.7.6`）的现代化功能附加模组（`mod_id: thaumicenergistics_modern`，包名 `com.xingluo.thaumicenergistics_modern`）。承接 ME 奥术编码终端、奥术合成终端增强、编码配方转移与 GuideME 指南补充；JEI「从物品提取要素」兼容页独立归属 `Thaumaturge-JEI`，不纳入本仓。
- 版本事实源：`gradle.properties`、`gradle/libs.versions.toml`。改版本先改这两处，再同步 `src/main/templates/META-INF/neoforge.mods.toml` 的区间变量。

## 文档地图

| 文档 | 什么时候读 |
|---|---|
| `docs/ARCHITECTURE.md` | 改任何代码前：源集、包职责、边界、注册与数据生成 |
| `docs/DEV_ENV.md` | 配置 dev 运行期 mod 或本机 JDK 前 |
| `docs/DEV_MOD_MATRIX.md` | 决定装哪些 dev mod、何时装特殊配套 mod 前 |
| `docs/ADDONS.md` | 新增附加子内容或可选集成前 |
| `docs/PLATFORM.md` | 开新版本线 / 新 loader / 记跨平台条目时 |
| `docs/MEMORY_CONVENTIONS.md` | 写本地 `memory/` 下任何文件前 |
| `docs/CHANGELOG_STYLE.md` | 改任一份更新日志前 |
| `docs/RELEASE.md` | 建 Release 或发版前 |
| `docs/CI_RELEASE.md` | 改 `.github/workflows/` 或配置发布凭据前 |
| `docs/TODO.md` | 查未完成事项；只放未完成项 |
| `CHANGELOG_UNRELEASED.md` | 待发改动写这里，发版时整段并入 `CHANGELOG.md` |
| `memory/README.md` | 查本地记忆层索引与长期约定（不入库） |

## 硬约定

- **语言**：注释、`docs/`、`memory/` 与两份更新日志一律中文；代码标识符与游戏内英文文案除外。
- **用户可见文本外置**：语言文件放 `src/main/resources/assets/<modid>/lang/en_us.json`，不在逻辑里内联面向玩家的文案。
- **生成资源不手改**：`src/generated/resources/` 由 `runData` 产出，改生成器。
- **模板文件位置**：1.21.1 把 `neoforge.mods.toml` 放在 `src/main/templates/META-INF/`，由 Gradle 展开 `${}` 变量；不要移进 `src/main/resources/META-INF/`。
- **客户端边界**：客户端类放 `src/client/java`；`src/main` 里的 `client` 子包必须带 `Dist.CLIENT` 防护。可选集成的类型不得漏进总是加载的类。
- **dev mod 策略**：有 Maven 坐标的开发期 mod 一律走坐标，禁止把整合包 jar 拷进 `libs/`。细则见 `docs/DEV_ENV.md`。
- **本机专属隔离**：JDK 绝对路径、本机 jar、快捷方式、汉化包放 `docs/local/`（已 gitignore），模板示例见 `docs/DEV_ENV.local.example.md`。凭据、token 不入库。
- **启动脚本**：`run_client.bat` 入库，只调用 `gradlew.bat runClient`，不写本机路径；本机参数放 `docs/local/`。文件保持纯 ASCII 与 CRLF 行尾。
- **记忆层边界**：根目录 `memory/` 与工具自动生成的 `.workbuddy-ai/`、`.workbuddy/`、`.pi/` 一样只留本地，已由 `.gitignore` 排除，禁止提交到 GitHub；写法见 `docs/MEMORY_CONVENTIONS.md`。
- **注释写当前契约**：源码注释只留单位、取值边界、调用前提与反直觉约束；迭代沿革写进 `CHANGELOG.md` 或提交说明，需要过程记录时写本地 `memory/`（不入库）。

## 依赖坐标与前置覆盖

- 默认从 CurseMaven / Modrinth / ModMaven 解析公开版本（`thaumicenergistics_ce` 2.7.6.3、`thaumaturge` 1.1.1、`ae2` 19.2.17 等），保证 CI 可复现。
- 本地联调未发布的前置构建时，通过 `-Ptece_jar=<路径>` 或 `-Pthaumaturge_jar=<路径>` 覆写，不把本机路径写进 `build.gradle`。

## 常用命令

```bash
./gradlew compileJava        # 快速查语法
./gradlew build              # 全量构建
./gradlew runClient          # 实机验证
./gradlew runData            # 数据生成
./gradlew runGameTestServer  # GameTest
```

## 读上游源码之前

先锁定版本三元组（MC / loader / loaderVersion），再读对应版本的源码或字节码。不要用 Gradle 缓存里其他 MC 版本的 sources jar 下结论；本机缓存版本与项目依赖版本不一致是常见坑，判例记在本地 `memory/MEMORY.md`（不入库）。
