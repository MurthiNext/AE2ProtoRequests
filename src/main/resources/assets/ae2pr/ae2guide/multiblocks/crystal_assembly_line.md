---
navigation:
  title: 水晶装配线
  parent: multiblocks/multiblocks_index.md
  icon: crystal_assembly_line
  position: 10
item_ids:
  - ae2pr:crystal_assembly_line
  - ae2pr:crystal_assembly_line_casing
  - ae2pr:crystal_assembly_line_grating
  - ae2pr:crystal_assembly_line_unit
  - ae2pr:crystal_assembly_line_charging_unit
  - ae2pr:crystal_assembly_line_advanced_charging_unit
  - ae2pr:crystal_assembly_line_parallel_unit
  - ae2pr:crystal_assembly_line_speed_unit
---

# 水晶装配线

<BlockImage id="ae2pr:crystal_assembly_line" scale="3" />

## 介绍

水晶装配线常用于装配配方，但由于其本身拥有分子装配的力量，也可用于少量反应配方。

其结构类似于 GregTech 的装配线，当然，功能也是，默认情况下，它的配方是**物品有序、流体无序**的，但在可预见的未来里，这台机器还不需要使用研究数据。

## 替换模块

<ItemGrid>
  <ItemIcon id="ae2pr:crystal_assembly_line_unit" />
  <ItemIcon id="ae2pr:crystal_assembly_line_charging_unit" />
  <ItemIcon id="ae2pr:crystal_assembly_line_advanced_charging_unit" />
  <ItemIcon id="ae2pr:crystal_assembly_line_parallel_unit" />
  <ItemIcon id="ae2pr:crystal_assembly_line_speed_unit" />
</ItemGrid>

水晶装配线的所有控制外壳都可以替换为升级模块，模块分为配方类和增益类。

高等级的配方控制外壳可以兼容低等级；**同一种配方模块最多安装一个**，初级与高级混装同样视为重复安装，违规会导致结构不成型。
<GameScene zoom="3">
  <MultiblockStructure id="ae2pr:crystal_assembly_line" />
</GameScene>