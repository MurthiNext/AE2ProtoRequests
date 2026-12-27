package com.murthinext.ae2pr.api.def;

/**
 * 方块状态模型的声明式描述，由 datagen 映射到具体的 blockstate 生成逻辑。
 */
public enum BlockModel {
    SIMPLE,
    FACING6,
    TOP_FACING,
    FORMED6,
    HORIZONTAL4,
    PIPE,
    MACHINE,
    ASSEMBLY_UNIT,
    FORMED_ACTIVE,
    FACING6_FORMED_ACTIVE,
    LIT,
    ENERGY_CELL,
    CONTROLLER,
    CROSS_FACING,
    NONE
}
