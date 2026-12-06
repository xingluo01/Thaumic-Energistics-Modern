# 待办

只放未完成事项。已完成项移到 `CHANGELOG_UNRELEASED.md` 或 `memory/`，不在这里留历史。

新增条目的写法：`- [ ] <动作> — <完成判据> — <责任人/版本>`。完成判据要能验证，不写"完善""优化"。

## 新增思路与代办项

- [ ] 灵气存储元件/组件：将环境中的Vis存储到ME网络中，作用于后续自动化
- [ ] 灵气释放器：设定阈值，消耗网络中的Vis，将环境的Vis维持在某一个水平
- [ ] 灵气汲取器：设定阈值，汲取环境中的Vis，存储Vis到灵气存储元件中
- [ ] 灵气接收器：从灵气接收器中发射的六种元始魔力转换为Vis，存储Vis到灵气存储元件中

### 需求素材

- [ ] 灵气AEkey图标
- [ ] 灵气存储元件/组件纹理和驱动器模型
- [ ] 灵气释放器纹理与模型
- [ ] 灵气汲取器纹理与模型
- [ ] 灵气接收器纹理与模型
- [ ] 拓展奥术装配室纹理与模型
- [ ] 研究节点「炉口接入」前置关系实机核对：荒古炼金炉 + 论现代化，坐标 3,-1；拓展奥术装配室坐标 -1,-1 — 需用户授权启动 — 本轮
- [ ] `EssentiaKeyDisplayNameMixin` 跟随 TECE 升级校验：`AEssentiaKey.computeDisplayName` 与 `id` 字段改名会让 mixin 应用失败并阻断加载；同时核对 TECE 的 `essentia_name.thaumaturge.*` 与神秘使 `aspect.thaumaturge.*` 文案是否仍一致。
- [ ] 源质 JEI 转换器归属收口：本仓 `EssentiaKeyJeiConverter` 已实测可用（AE 终端按 R/U 落到要素来源页）。TECE 发布线补回自带转换器后，核对本仓兜底是否被 `IngredientConverters` 按类型去重自动让位。
- [ ] 拓展奥术装配室网络取料外移为 `AssemblerGridFeeder` — `compileJava` 通过且手动样板拉料实机跑通 — 本轮
