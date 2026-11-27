# 长期约定

跨项目稳定的结论。每条带来源与验证日期；失效时标 `已废弃` 与替代结论，不直接删除。写入规则见 `../docs/MEMORY_CONVENTIONS.md`。

## NeoForge 1.21.1 构建与运行

- `neoforge.mods.toml` 放在 `src/main/templates/META-INF/`，由 Gradle 展开 `${}` 变量，不放 `src/main/resources/META-INF/`。
  来源：三个参考工程实际目录结构；验证日期：2026-11-26。
- MDG 的 `runClient` 走 `clientRuntimeClasspath`，它不自动继承 `localRuntime`。dev mod 要被加载，`configurations` 段必须同时保留 `runtimeClasspath.extendsFrom localRuntime` 与 `clientRuntimeClasspath.extendsFrom localRuntime`；缺第二行时 build 仍成功但客户端不加载 dev mod。
  来源：Thaumic-Energistics-CE `docs/DEV_ENV.md`；验证日期：2026-11-26。
- 依赖版本事实源是 `gradle.properties` + 版本目录。不要拿 Gradle 缓存里其他 MC 版本的 sources jar 判断当前项目 API：AE2-Pattern-Disk 的判例中，缓存里是 1.20.1 Forge 的 15.0.18 sources，项目实际跑 1.21.1 NeoForge 的 19.2.x。
  来源：AE2-Pattern-Disk `docs/LOCAL_DEPS.md`；验证日期：2026-11-26。

## 依赖坐标

- Modrinth Maven 的坐标版本段用官方 version ID，不用 `version_number`；同号多 loader 会解析到错误构件。本机 `maven.modrinth.com` TLS 不通时，用 `https://api.modrinth.com/maven` 提供同一 group。
  来源：Thaumic-Energistics-CE `docs/DEV_ENV.md`；验证日期：2026-11-26。
- JEI 在 Modrinth 上的 1.21.1 构件必须带 `-neoforge` 后缀；裸版本号解析到 Forge 构件。
  来源：同上；验证日期：2026-11-26。
- 开发期 mod 优先用公共 Maven 坐标，避免从整合包拷 jar。无公开坐标的本地件单独登记来源、版本与退出计划，放 `docs/local/` 不入库。
  来源：三个参考工程的 `docs/DEV_ENV.md` 与 `docs/LOCAL_DEPS.md`；验证日期：2026-11-26。

## 维护分层

- 本机路径、私有坐标、启动器参数放 `docs/local/`，由 `.gitignore` 排除；仓库内只保留 `docs/DEV_ENV.local.example.md` 示例。
- 工具生成的 `.workbuddy-ai/`、`.workbuddy/`、`.pi/` 不入库；公共记忆层是根目录 `memory/`。
  来源：本次模板设计决策；验证日期：2026-11-26。
