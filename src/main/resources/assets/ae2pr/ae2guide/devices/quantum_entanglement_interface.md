---
navigation:
  title: 量子纠缠 ME 接口
  parent: devices/devices_index.md
  icon: ae2pr:quantum_entanglement_interface
  position: 50
item_ids:
  - ae2pr:quantum_entanglement_interface
  - ae2pr:quantum_entanglement_interface_part
---

# 量子纠缠 ME 接口

<BlockImage id="ae2pr:quantum_entanglement_interface" scale="3" />

一个非常特殊的 ME 接口，没有内部缓存，没有 GUI。

## 行为 

- 所有试图传入该接口的 AEKey 都会立即被整批写入网络（若可行），没有内部缓存，没有每 tick 的吞吐上限。
- 若网络不能完整接收此操作传递的 AEKey，该物流操作会被拒收。因此建议尽可能保证网络存储空间充足。
- 只进不出，无法从接口抽取网络内容。
- 占用 1 个频道；网络未供电或频道不足时无法工作。

*9.22E AEKey / Operation!!*

*理论上，这是 AE2 的上限， Java 的上限，但不是量子纠缠 ME 接口的上限……*