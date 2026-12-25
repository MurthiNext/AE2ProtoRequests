package com.murthinext.ae2pr.mixin.minecraft.world.level.block;

import com.murthinext.ae2pr.block.sculk.SculkInfection;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.MultifaceSpreader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 在幽匿脉络通过多面蔓延逻辑扩展到新位置后，触发对相邻母岩方块的幽匿感染。
 *
 * <ul>
 *     <li>{@code spreadToFace}（RETURN）：服务端成功蔓延且目标位置方块为 {@code SCULK_VEIN} 时，调用 {@link SculkInfection#tryInfectAdjacent}。</li>
 * </ul>
 */
@Mixin(MultifaceSpreader.class)
public abstract class MultifaceSpreaderMixin {

    @Inject(method = "spreadToFace", at = @At("RETURN"))
    private void ae2pr$infectAfterVeinPlacement(
            LevelAccessor level,
            MultifaceSpreader.SpreadPos spreadPos,
            boolean worldGen,
            CallbackInfoReturnable<Optional<MultifaceSpreader.SpreadPos>> cir) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        Optional<MultifaceSpreader.SpreadPos> result = cir.getReturnValue();
        if (result.isEmpty()) {
            return;
        }
        BlockPos pos = spreadPos.pos();
        if (level.getBlockState(pos).is(Blocks.SCULK_VEIN)) {
            SculkInfection.tryInfectAdjacent(serverLevel, pos);
        }
    }
}
