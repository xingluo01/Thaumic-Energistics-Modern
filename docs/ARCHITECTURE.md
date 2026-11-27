# 架构与源集约定

改代码前先读本页。这里定义本模组必须遵守的分层与源集约定。

## 源集

| 源集 | 路径 | 用途 |
|---|---|---|
| `main` | `src/main/java` | 双端通用逻辑、注册、网络、配方与数据生成 |
| `client` | `src/client/java` | 只在本端加载的 screen、渲染、输入处理 |
| `test` | `src/test/java` | GameTest，由 `runGameTestServer` 执行 |
| generated | `src/generated/resources` | `runData` 产物，作为 `main.resources` 的附加目录 |

`src/main` 下若出现 `client` 子包，其中类必须带 `Dist.CLIENT` 防护；能放进 `src/client/java` 的就别放 `src/main`。

## 包职责

```text
com.xingluo.thaumicenergistics_modern/
├── ThaumicEnergisticsModern.java  @Mod 入口，构造器接收 IEventBus/ModContainer，注册各 DeferredRegister
├── item/ block/ entity/   内容实体，各自集中注册
├── network/               CustomPacketPayload 与双端 handler
├── data/                  配方、tag、loot table、模型生成器
├── integration/           可选模组集成，一个邻居一个子包
├── addons/                附加子内容，一个主题一个子包（见 ADDONS.md）
└── client/                仅客户端调用的类；必须做 Dist 防护
```

注册入口保持在 `@Mod` 构造器中显式调用，不用静态上下文获取模式。新增 `DeferredRegister` 要同时挂到 mod event bus。

## 可选集成

按"mod id 门禁 + 类型隔离"处理：门禁类只做 `ModList.get().isLoaded()` 判断，带第三方类型的桥接类放 `integration/<modid>/`，只在门禁通过后加载。缺邻居时整包仍要能加载，禁止让可选类型出现在总是加载的类签名里。

## 数据生成

模型、blockstate、语言、配方、tag 由生成器产出到 `src/generated/resources/`。生成器改动提交后跑一次 `./gradlew runData`，把产物一并提交；生成目录里的文件不手改。

## 用户可见文本

面向玩家的文案放 `assets/<modid>/lang/en_us.json`，逻辑里只持有稳定的 key。`runData` 末尾做一次缺失 key 校验；配置项要同时提供 label 与 tooltip 两条键。

## 状态与同步

同步放在服务端主线程 tick 末尾执行，不启用 loader 的异步 sync 线程：中间态会把进度显示覆盖成 0/0。配方或批量操作走"快照 → 模拟 → 提交"，提交失败必须回到快照状态。
