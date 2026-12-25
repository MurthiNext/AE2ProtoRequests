package com.murthinext.ae2pr.mixin.ae2.worldgen.meteorite;

import appeng.worldgen.meteorite.MeteoriteBlockPutter;
import appeng.worldgen.meteorite.MeteoritePlacer;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.murthinext.ae2pr.block.ore.MeteoriteOres;
import com.murthinext.ae2pr.core.config.ServerConfig;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * 适配放大后的特殊陨石生成边界，并在陨石本体生成过程中按矿脉替换部分陨石方块为陨石矿石。
 *
 * <ul>
 *     <li>{@code placeMeteoriteSkyStone}（ModifyConstant {@code 8}）：启用特殊陨石配置时按实际陨石尺寸扩大主体扫描边界。</li>
 *     <li>{@code placeCrater}（ModifyConstant {@code 5}）：启用特殊陨石配置时加深陨石坑挖掘循环边界。</li>
 *     <li>{@code placeCraterLake}（ModifyConstant {@code 5}）：启用特殊陨石配置时加深陨石坑湖循环边界。</li>
 *     <li>{@code decay}（ModifyConstant {@code 9}）：启用特殊陨石配置时扩大表层风化循环边界。</li>
 *     <li>{@code placeMeteoriteSkyStone}（WrapOperation on {@code MeteoriteBlockPutter#put}，ordinal 2）：启用特殊陨石配置时按累积矿石额度随机开启矿脉，并将相应位置替换为 {@link MeteoriteOres} 矿石。</li>
 * </ul>
 */
@Mixin(value = MeteoritePlacer.class, remap = false)
public abstract class MeteoritePlacerMixin {

    @Unique
    private static final float ORE_FRACTION = 0.1F;

    @Shadow
    @Final
    private RandomSource random;

    @Shadow
    @Final
    private double meteoriteSize;

    @Shadow
    @Final
    private int x;

    @Shadow
    @Final
    private int y;

    @Shadow
    @Final
    private int z;

    @Shadow
    @Final
    private BoundingBox boundingBox;

    @Unique
    private final Map<BlockPos, BlockState> ae2pr$pendingOres = new HashMap<>();

    @Unique
    private float ae2pr$oreCredit;

    @ModifyConstant(method = "placeMeteoriteSkyStone", constant = @Constant(intValue = 8))
    private int ae2pr$expandMeteoriteBody(int original) {
        return ServerConfig.ENABLE_SPECIAL_METEORITE.get() ? Math.max(8, ae2pr$bodyBound()) : original;
    }

    @ModifyConstant(method = "placeCrater", constant = @Constant(intValue = 5))
    private int ae2pr$deepenCraterLoop(int original) {
        return ServerConfig.ENABLE_SPECIAL_METEORITE.get() ? Math.max(5, ae2pr$bodyBound()) : original;
    }

    @ModifyConstant(method = "placeCraterLake", constant = @Constant(intValue = 5))
    private int ae2pr$deepenCraterLakeLoop(int original) {
        return ServerConfig.ENABLE_SPECIAL_METEORITE.get() ? Math.max(5, ae2pr$bodyBound()) : original;
    }

    @ModifyConstant(method = "decay", constant = @Constant(intValue = 9))
    private int ae2pr$deepenDecayLoop(int original) {
        return ServerConfig.ENABLE_SPECIAL_METEORITE.get() ? Math.max(9, ae2pr$bodyBound()) : original;
    }

    @WrapOperation(
            method = "placeMeteoriteSkyStone",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lappeng/worldgen/meteorite/MeteoriteBlockPutter;put(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z",
                            ordinal = 2),
            remap = false)
    private boolean ae2pr$placeOreOrSkyStone(
            MeteoriteBlockPutter putter,
            LevelAccessor level,
            BlockPos pos,
            BlockState skyStone,
            Operation<Boolean> original) {
        if (!ServerConfig.ENABLE_SPECIAL_METEORITE.get()) {
            return original.call(putter, level, pos, skyStone);
        }
        ae2pr$oreCredit += ORE_FRACTION;
        BlockState ore = ae2pr$pendingOres.remove(pos);
        if (ore == null) {
            ore = ae2pr$tryStartVein(pos);
        }
        return original.call(putter, level, pos, ore != null ? ore : skyStone);
    }

    @Unique
    private int ae2pr$bodyBound() {
        return Math.max(8, (int) Math.ceil(meteoriteSize) + 1);
    }

    // 按累积额度决定是否开启一条矿脉，并预先登记整条矿脉的方块
    @Unique
    private BlockState ae2pr$tryStartVein(BlockPos pos) {
        int length = 2 + random.nextInt(5);
        if (ae2pr$oreCredit < length) {
            return null;
        }
        BlockState ore = MeteoriteOres.randomOre(random);
        int placed = 0;
        BlockPos.MutableBlockPos cursor = pos.mutable();
        for (int i = 0; i < length; i++) {
            if (ae2pr$isPlacedByCurrentPass(cursor)) {
                ae2pr$pendingOres.put(cursor.immutable(), ore);
                placed++;
            }
            // 只朝扫描顺序前方延伸，保证矿脉在本次区块生成内放完
            if (random.nextFloat() < 0.75F) {
                cursor.move(0, 1, 0);
            } else if (random.nextBoolean()) {
                cursor.move(1, 0, 0);
            } else {
                cursor.move(0, 0, 1);
            }
        }
        ae2pr$oreCredit -= placed;
        return ae2pr$pendingOres.remove(pos);
    }

    @Unique
    private boolean ae2pr$isPlacedByCurrentPass(BlockPos pos) {
        int bound = ae2pr$bodyBound();
        int minX = Math.max(boundingBox.minX(), x - bound);
        int maxX = Math.min(boundingBox.maxX(), x + bound);
        int minZ = Math.max(boundingBox.minZ(), z - bound);
        int maxZ = Math.min(boundingBox.maxZ(), z + bound);
        if (pos.getX() < minX || pos.getX() > maxX || pos.getZ() < minZ || pos.getZ() > maxZ) {
            return false;
        }
        // 与原版一致，Y 上界为开区间且不按包围盒裁剪
        if (pos.getY() < y - bound || pos.getY() >= y + bound) {
            return false;
        }
        double dx = pos.getX() - x;
        double dy = pos.getY() - y;
        double dz = pos.getZ() - z;
        if (Math.abs(dx) <= 1 && Math.abs(dy) <= 1 && Math.abs(dz) <= 1) {
            return false;
        }
        return dx * dx * 0.7 + dy * dy * (dy > 0 ? 1.4 : 0.8) + dz * dz * 0.7 < meteoriteSize * meteoriteSize;
    }
}
