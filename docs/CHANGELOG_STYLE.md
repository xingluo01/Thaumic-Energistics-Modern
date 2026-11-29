# 更新日志规范

## 两份文件分工

- `CHANGELOG_UNRELEASED.md`：待发改动的唯一入口，改动当天写入。
- `CHANGELOG.md`：已发布内容的留档，只在发版时从上一份搬运。
- 同一条不双写；发版搬运后清回 `CHANGELOG_UNRELEASED.md` 的骨架。

## 分类

固定六节，顺序不变：Added / Changed / Fixed / Removed / Deprecated / Security。每节最多出现一次，无内容写 `- （无）`。

## 条目规则

- 一句一条，动词开头，写清影响对象与效果。例：`升级 NeoForge 基线到 21.1.265，消除附属模组的加载门限冲突。`
- 单条控制在 135 字节以内，超出就拆条或移到 `memory/YYYY-MM-DD.md`。
- 删除与弃用条目必须附替代方案或迁移说明。破坏性变更在句末加 `[breaking]`。
- 不贴 commit message，不写"优化若干问题"这类无信息条目。
- 中文书写，代码标识符与坐标保留原文。

提交前核对字节数（超过 135 的直接拒收）：

```bash
grep '^- ' CHANGELOG_UNRELEASED.md | while IFS= read -r l; do n=$(printf %s "$l" | wc -c); [ "$n" -gt 135 ] && printf '%s %s\n' "$n" "$l"; done
```

## 发版搬运

1. 将 `## Unreleased` 改成 `## [版本号] - YYYY-MM-DD`，版本号按 SemVer。
2. 整段移到 `CHANGELOG.md` 顶部，原 `Unreleased` 段清回骨架。
3. 核对 `memory/YYYY-MM-DD.md` 的验证证据与 `docs/RELEASE.md` 的检查项。
4. 提交信息与 tag 号一致。
