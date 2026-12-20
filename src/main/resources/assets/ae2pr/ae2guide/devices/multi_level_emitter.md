---
navigation:
  title: ME 通式发信器
  parent: devices/devices_index.md
  icon: ae2pr:multi_level_emitter
  position: 20
item_ids:
  - ae2pr:multi_level_emitter
  - ae2pr:multi_threshold_level_emitter
---

# ME 通式发信器

<Row>
    <ItemImage id="ae2pr:multi_level_emitter" scale="3" />
    <ItemImage id="ae2pr:multi_threshold_level_emitter" scale="3" />
</Row>

## 介绍

ME 通式系列发信器在 AE2 标准发信器的基础上，使配置槽兼容<ItemLink id="ae2pr:filter_cell" />，用于同时监控多个触发项。

## 行为

发信器会在触发以下条件时调整红石信号：

- 高电平：某触发项库存数量 ≥ 阈值视为满足。
- 低电平：某触发项库存数量 < 阈值视为满足。
- **AND**：全部触发项满足才输出；**OR**：任一触发项满足即输出。
- 阈值发信器会在两个阈值期间内保持当前状态。

未插入过滤元件时，行为与原版标准发信器一致。
