---
navigation:
  title: 灵气存储
  position: 30
  parent: modern-index.md
  icon: thaumicenergistics_modern:vis_storage_cell_1k
item_ids:
- thaumicenergistics_modern:vis_storage_cell_1k
- thaumicenergistics_modern:vis_storage_component_1k
- thaumicenergistics_modern:vis_storage_housing
---

# 灵气存储

灵气接口能把光环抽进网络，但没有元件就没地方放。<ItemLink id="thaumicenergistics_modern:vis_storage_cell_1k" /> 存灵气的方式和物品元件存物品一样：一种类型、一个读数，网络把它当普通库存看。

## 能存多少

一个字节装 1 Vis：元件内部按 centivis 计数，1 Vis 折 25 centivis，而一个字节正好 25 centivis。所以 1k 元件装 1 016 Vis，每一档都跑满自己的字节数。灵气只有一种 key，一个类型就够，类型上限永远碰不到。十档从 1k 排到 256M；大档的意义是让八页装配室和终端共用一份存储，而不是插一排接口。

## 在网络里

元件放进驱动器或 ME 箱，终端里就会和物品一起显示灵气。凡是向网络要灵气的都会从这里扣：灵气连接卡、释放器、支付成本的拓展奥术装配室。

## 与 ME 元件一样的手势

这就是 ME 存储元件，所以手势也一样。

- 元件为空时手持它 shift+右键，外壳与组件会一起拆回来。
- 和更高档的组件一起合成即可升级，里面的东西保留，低档组件退回。
- 三个升级卡槽，和流体元件一样：反向卡、均分卡、虚空卡。这里只有虚空卡会改变行为——元件满后多出来的灵气被丢弃。模糊卡插不进去，灵气没有耐久和 NBT 可供比较。
- 分区在这里没有意义。只有一种灵气 key，白名单只有一项可放，而它默认就是放行的。

## 组件与元件

<ItemLink id="thaumicenergistics_modern:vis_storage_component_1k" /> 是内层骨架，外面套一枚 <ItemLink id="thaumicenergistics_modern:vis_storage_housing" />，由石英玻璃、红石、神秘锭与黄铜做成。外壳是个独立部件：做好的外壳加组件拼出的元件，与把材料直接摆在合成格里做出的元件耗材完全相同，两条路谁也不比谁便宜。组件是研究门槛，用它做出的元件与它解锁于同一条研究。4k 以上每档都以低一档的组件为中心，并且要计算处理器。

完整表格在[存储档位](vis-storage-tiers.md)。
