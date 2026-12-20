---
navigation:
  title: ME 穹顶破坏面板
  parent: devices/devices_index.md
  icon: ae2pr:sky_dome_annihilation_plane
  position: 60
item_ids:
  - ae2pr:sky_dome_annihilation_plane
---

# ME穹顶破坏面板

<ItemImage id="ae2pr:sky_dome_annihilation_plane" scale="3" />

## 介绍

专用于从世界穹顶采集<ItemLink id="ae2:sky_dust" />的 ME 线缆部件，无法像普通<ItemLink id="ae2:annihilation_plane" />那样破坏方块。

## 行为

- 仅可朝上安装在该维度最高可建造层的线缆顶面。
- 基础待机耗能为 **4 AE/t**。 

## 产量

每块面板每分钟产出 **标准产量 × 当前效率** 个陨石粉，标准产量默认 **256** 个/分钟/面板。

效率取决于相连面板组成的整体：

- 单独一块面板的效率为 **25%**，相邻摆放成 4x4 正方形达到最高的 **100%**。
- 相连超过 16 板后效率开始下降，达到 64 块时降至**最高效率的 75%**。
- 相同连接数下，整体形状越接近正方形效率越高。