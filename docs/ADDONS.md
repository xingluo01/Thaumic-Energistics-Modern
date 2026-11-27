# 附加子内容接入约定

本仓库是空模板。后续主目标之外的各类附加子内容（新方块、机器、格子/单元类型、集成桥、GUI 扩展等）按本页接入，避免把模板变成无法拆分的单体。

## 放置规则

- 一个主题一个包：`src/main/java/<pkg>/addons/<name>/`。包内自带注册类、配置与数据生成器入口；跨主题的共享抽象放 `src/main/java/<pkg>/common/`。
- 客户端专属部分放 `src/client/java/<pkg>/addons/<name>/`，与主源集同名对应。
- 数据资源按主题分目录：`assets/<modid>/` 与 `data/<modid>/` 下用子目录区分，生成物仍由 `runData` 产出。
- 每个 addon 在 `docs/TODO.md` 留一行状态，在 `CHANGELOG_UNRELEASED.md` 留一条待发条目；没有这两处就不算接入完成。

## 依赖门禁

- 可选邻居的 addon 必须做 mod id 门禁；第三方类型只出现在 `integration/<modid>/` 子包，门禁通过后才加载。
- 同一 mod 双份是常见故障：`implementation` 已声明的依赖不要再进 `localRuntime`。
- addon 有版本地板时写进 `neoforge.mods.toml` 的依赖区间，并在 `memory/YYYY-MM-DD.md` 记录地板来源；不要只在代码里做运行时判断。

## 生命周期

每个 addon 有明确的启用与退出条件：

1. **新增**：写明目标、依赖、验证命令；跑 `build` + 至少一项行为验证。
2. **转接**：功能被别的 addon 替代时，在原入口留替代路径说明，并更新 `docs/TODO.md`。
3. **删除**：删代码同时清理注册入口、语言键、数据资源、文档条目；在 `memory/` 留转接记录。有存活代码锚点的写在锚点注释，无锚点的写在按日文档。

## 兼容层

为跨版本或跨 loader 复用而引入的兼容层必须写退出计划：目的、删除条件、责任人、目标版本。没有退出计划的兼容层按技术债处理，记入 `docs/TODO.md`。

## 验证清单

- `./gradlew compileJava`：新注册类与依赖坐标可解析。
- `./gradlew runData`：生成物与源码一致，无手写产物。
- `./gradlew runClient`：新增内容在 dev 客户端出现，缺邻居时其他 addon 仍可加载。
- `./gradlew build`：全量构建与资源处理通过。
