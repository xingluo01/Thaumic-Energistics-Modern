# 本机开发环境示例（不入库的模板）

把本文件复制为 `docs/local/DEV_ENV.local.md` 后填写。`docs/local/` 已加入 `.gitignore`，真实路径与私有坐标只留在本机。

## JDK

- 编译 toolchain：Java 21，实际路径：`<LOCAL>/jdk-21`
- Gradle 运行 JDK：`<LOCAL>/jdk-25`（如本机需要）

## 兄弟仓库

| 用途 | 本机路径 | 分支 |
|---|---|---|
| 参考实现 A | `<LOCAL>/<repo-a>` | `<branch>` |
| 参考实现 B | `<LOCAL>/<repo-b>` | `<branch>` |

## 无公开坐标的 dev mod

| mod id | 版本 | 来源 | 构建产物路径 | 退出计划 |
|---|---|---|---|---|
| — | — | — | — | — |

## 启动参数

- 快速进入既有世界：`-PquickPlay="New World"`
- 语言包 / GUI 缩放等本机设置：`<LOCAL>/run/options.txt`

## 坐标可达性记录

| 仓库 | 状态 | 备注 |
|---|---|---|
| Curse Maven | 待测 | 记录首次验证日期与 `.pom` 状态 |
| Modrinth Maven | 待测 | 本机不通时改用 `api.modrinth.com/maven` |

验证过的结论按 `docs/MEMORY_CONVENTIONS.md` 写进 `memory/YYYY-MM-DD.md`，稳定结论晋升到 `memory/MEMORY.md`；本文件只留本机事实。
