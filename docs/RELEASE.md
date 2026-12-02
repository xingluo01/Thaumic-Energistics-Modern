# 发版流程

## 版本号

SemVer `MAJOR.MINOR.PATCH`：不兼容改动升 MAJOR，向后兼容的新内容升 MINOR，修复升 PATCH。版本号在 `gradle.properties` 的 `mod_version` 定义，tag 与之一致。

## 发版前检查

1. `./gradlew build` 与 `./gradlew runGameTestServer` 通过；涉及界面或交互时补一次 `runClient`。
2. `CHANGELOG_UNRELEASED.md` 按 `docs/CHANGELOG_STYLE.md` 搬运到 `CHANGELOG.md`，格式与版本日期核对。
3. 本地 `memory/YYYY-MM-DD.md` 写清本轮验证证据；`memory/MEMORY.md` 中受影响的结论更新验证日期。两者不入库，不随发版提交。
4. `docs/TODO.md` 中已完成项移除；兼容层的退出计划仍有明确责任人与目标版本。
5. 依赖坐标、版本地板、`neoforge.mods.toml` 区间三处一致。

## 发布

- tag 用 `v<版本号>`，发布说明从当版 changelog 段落生成，包含迁移步骤与已知限制。
- CI 检查全绿后再合并发版提交；失败时先修根因，不用跳过检查。
- 产物只在目标环境验证通过后才对外发布；本机专属依赖不能进发布包。

## 发布后

- 在本地 `memory/` 按日文档记录 tag、提交 sha、CI 结果与遗留问题（不入库）。
- 发现问题走下一个 PATCH，不在已发布 tag 上改写历史。
