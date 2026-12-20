---
navigation:
  title: 母岩催生器
  parent: devices/devices_index.md
  icon: ae2pr:budding_accelerator
  position: 70
item_ids:
  - ae2pr:budding_accelerator
---

# 母岩催生器

<BlockImage id="ae2pr:budding_accelerator" scale="3" />

## 介绍

母岩催生器相比于<ItemLink id="ae2:growth_accelerator" />，对于母岩的催化效率更加高效，但无法催化母岩以外的随机刻了。

## 行为

- 每 20 ticks 结算一次：对每块相邻母岩的每个可用面独立掷出 1/3 的概率，直接把该面提升一个晶簇等级。
- 本模组本身手动维护一个母岩表，对于命中表内的母岩可以直接遵循以上行为，若未命中，则启用备用方案。
- 若母岩存在标签 `#forge:budding` 或 `#c:budding_blocks`，母岩催生器会先按<ItemLink id="ae2:growth_accelerator" />的方式驱动它的随机刻。与此同时，母岩催生器会观察晶芽的等级变化并建立一个缓存表，四个等级的成长链记录成功后会回归到强模式的“立即催生”效果。
- 缓存结果只适用于本次运行，重启后重新学习。

## 提示
- 缓存学习是在与“给予随机刻”同一原子刻内进行，理论上难以伪造。
- 在缓存未建立时，此设备可能表现不好，但成功后会很高效！

*老实讲，这太酷了！会学习的催生器！*

<RecipeFor id="ae2pr:budding_accelerator" />
