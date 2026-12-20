---
navigation:
  title: 应能蓄电站
  parent: multiblocks/multiblocks_index.md
  icon: applied_energy_battery_station
  position: 52
item_ids:
  - ae2pr:applied_energy_battery_station
---

# 应能蓄电站

<BlockImage id="ae2pr:applied_energy_battery_station" scale="3" />

*假如电量有上限，我希望是 9.22E。*

## 介绍

需要搭配[应能元件](../devices/applied_energy_cell.md)一起使用，对于其本身的介绍请看对应页面。

该机器较为特殊，作为储电设备，其不拥有升级卡选项，不拥有配方，所有对于常规加工机器的数据也均不适用。

主页面除开成型指示器与频道指示器之外，取而代之是关于内部储电量的数据与电量 I/O 图表。

整台机器对于内部应能元件的读写遵循 **LIFO** （后进先出）原则。

## 注意事项

**不要**在机器运行过程中拆卸该多方块结构，这会导致其以 0.1%/t 的速率流失电量，且内部应能元件不会恢复方块态，我们称此时的蓄电站为“**亚稳态**”。

若进一步拆卸其中的应能元件，会导致发生爆炸、能源清空，随后剩余的部件恢复正常。

暂停机器后拆卸不会出现以上意外情况。

*注：亚稳态的应能元件无法使用扳手拆卸，且拥有下界合金级挖掘等级、强化深板岩硬度，这是最后警告。*

<GameScene zoom="3">
  <MultiblockStructure id="ae2pr:applied_energy_battery_station" />
</GameScene>