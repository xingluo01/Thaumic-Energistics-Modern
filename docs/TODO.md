# 待办

只放未完成事项。已完成项移到 `CHANGELOG_UNRELEASED.md` 或 `memory/`，不在这里留历史。

## 迁移与开发清单（来源：`Thaumic-Energistics-CE` `1.21.1_dev` 未并入上游部分）

- [ ] 模块一：ME 奥术编码终端整套（面板版 + 独立无线版 + AE2WTLib 无线版 + 通用终端合成配方 + 知识核心读写 + 研究项/Curios/配方/贴图模型/screens 布局） — `./gradlew build` 通过且实机可打开/编码/切换 — Xin Luo / 0.1.0
- [ ] 模块二：奥术编码 JEI 配方转移（`ArcaneEncodingRecipeTransfer` 及必要批量填入） — 安装 JEI 可填入奥术编码终端，缺 JEI 零类加载报错 — Xin Luo / 0.1.0
- [ ] 模块三：奥术合成终端现代化增强（三档无缝补货、付费偏好持久化、关窗清网格、结果槽 3×3 缓存/回落优化、创造元件晶体数 `long` 防溢出） — 以附加 Mixin/事件挂接 TECE 2.7.6+ 且不破坏上游基础交互 — Xin Luo / 0.1.0
- [ ] 模块四：GuideME 四语指南补充（奥术编码章节与现代扩展条目） — GuideME 内可正常浏览且四语键无缺失 — Xin Luo / 0.1.0

> 分离边界：JEI「从物品提取要素」兼容页（`AspectFromItemCategory` / `AspectFromItemRecipe` / `AspectFromItemTransfer` / `EssentiaIngredientConverter` / `EssentiaJeiBridge`）已明确分离至独立项目 `Thaumaturge-JEI`，不纳入本仓。

新增条目的写法：`- [ ] <动作> — <完成判据> — <责任人/版本>`。完成判据要能验证，不写"完善""优化"。
