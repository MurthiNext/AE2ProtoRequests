---
navigation:
  title: 质能转换塔
  parent: multiblocks/multiblocks_index.md
  icon: ae2pr:matter_energy_conversion_tower
  position: 95
item_ids:
  - ae2pr:matter_energy_conversion_tower
---

# 质能转换塔

<BlockImage id="ae2pr:matter_energy_conversion_tower" scale="3" />

## 介绍

质能转换塔专门用于将 ME 网络中的电量直接转化为流体形态的**质能**。

- 严格遵循 **1 MAE : 1 mB** 的转换比例。
- 配方由催化剂驱动。
- 不应用任何耗能倍率修正。

## 能量核心加成

- <ItemLink id="ae2pr:high_energy_core" />（Lv.1）：标准配置。
- <ItemLink id="ae2pr:hyper_energy_core" />（Lv.2）：提供 **+64** 基础并行加成。
- <ItemLink id="ae2pr:stellar_energy_core" />（Lv.3）：提供 **+256** 基础并行加成。

<GameScene zoom="2" interactive={true}>
  <MultiblockStructure id="ae2pr:matter_energy_conversion_tower" />
</GameScene>
