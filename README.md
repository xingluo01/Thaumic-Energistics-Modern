# Thaumic Energistics Modern

`Thaumic Energistics CE`（Minecraft 1.21.1 / NeoForge）的现代化功能附加模组。

- **Mod ID**：`thaumicenergistics_modern`
- **包名**：`com.xingluo.thaumicenergistics_modern`
- **版本基线**：Minecraft `1.21.1` / NeoForge `21.1.265`（最低运行区间 `[21.1.248, 21.2.0)`） / Java `21`
- **必选前置**：`thaumicenergistics_ce`（`>= 2.7.6.5`）、`ae2`（`>= 19.2`）、`thaumaturge`（`>= 1.1.0`）
- **可选集成**：`ae2wtlib`（`ae2wtlib_api >= 19.5.1`）、`jei`、`guideme`、`curios`

## 职责边界

- **本仓承接**：ME 奥术编码终端（面板/独立无线/AE2WTLib 无线）、奥术合成终端现代化增强（补货/付费偏好持久化/清网格/结果槽优化/部件美术）、无线终端槽位修复、奥术编码 JEI 配方转移与 GuideME 四语指南书。
- **不纳入本仓**：JEI「从物品提取要素」兼容页（独立迁入 `Thaumaturge-JEI`）；`Thaumic Energistics CE` 本体纯 Bug 修复直接回馈上游仓库。
- **来源**：以上内容来自 `Thaumic-Energistics-CE` 的 `1.21.1_dev` 相对上游 `1.21.1` 仍未并入的改动项。无线终端槽位与 AE2WTLib 隔离（PR #13）已随上游 2.7.6.1 发布，本仓对应 mixin 已撤销，不再重复修。
- **资源覆盖**：上游 2.7.6.1 未采纳的终端美术与合成栏布局以同名文件覆盖，规则见 `docs/ARCHITECTURE.md`。

## 常用命令

```bash
./gradlew compileJava        # 编译检查
./gradlew build              # 全量构建（产出 build/libs/thaumicenergistics_modern-*.jar）
./gradlew runClient          # 启动开发客户端（Windows 亦可双击 run_client.bat）
./gradlew runServer          # 启动独立服务端（工作目录 run/server）
./gradlew runData            # 数据生成（输出至 src/generated/resources）
./gradlew runGameTestServer  # GameTest
```

### 本地前置覆盖（可选）

默认从公开 Maven（CurseMaven / Modrinth / ModMaven）解析依赖；本地联调未发布的前置构建时可通过 Gradle 属性覆写：

```bash
./gradlew build -Ptece_jar=/abs/path/to/thaumicenergistics_ce.jar
./gradlew build -Pthaumaturge_jar=/abs/path/to/thaumaturge.jar
```

## 文档地图

参见 [AGENTS.md](AGENTS.md) 与 `docs/` 目录。

## 许可证

本仓以 [GNU Affero General Public License v3.0](LICENSE)（AGPL-3.0-only）发布。

AGPL 与 GPL 的差别在于「通过网络提供服务」也算分发：若你把本模组或它的修改版作为网络服务对外提供，需要一并提供对应源码。
