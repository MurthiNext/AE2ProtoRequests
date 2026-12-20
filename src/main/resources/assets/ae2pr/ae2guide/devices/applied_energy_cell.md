---
navigation:
  title: 应能元件
  parent: devices/devices_index.md
  icon: ae2pr:budding_accelerator
  position: 2
item_ids:
  - ae2pr:stable_applied_energy_cell
  - ae2pr:sequence_folding_applied_energy_cell
---

# 应能元件

<Row>
    <BlockImage id="ae2pr:stable_applied_energy_cell" scale="3" />
    <BlockImage id="ae2pr:sequence_folding_applied_energy_cell" scale="3" />
</Row>

大大大电池！

## 元件类型

- <ItemLink id="ae2pr:stable_applied_energy_cell" />：可存储 1.6GAE。
- <ItemLink id="ae2pr:sequence_folding_applied_energy_cell" />：可存储 102.4GAE，64 倍于上一级。

## 额外用途

应能元件系列可以被放置在<ItemLink id="ae2pr:applied_energy_battery_station" />中，获得更多特性。

- 64 倍的能源存储上限（例如 1.6GAE*64=102.4GAE）；若应能元件获得了超出标准储电上限的电量，会进入“过载”状态，该状态下无法直接连接 ME 网络，只能由蓄电站使用。
- 蓄电站中的应能元件会被渲染成流体形态。该状态下被拆除会导致爆炸并清空同一连接簇内的所有能量。