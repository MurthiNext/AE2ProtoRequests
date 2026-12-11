package com.murthinext.ae2pr.block.fluid;

import com.murthinext.ae2pr.core.registry.ModEffects;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;

public final class EchoLiquidBlock extends LiquidBlock {

    private static final int EFFECT_DURATION = 60;
    private static final int REFRESH_THRESHOLD = 40;

    public EchoLiquidBlock(Supplier<? extends FlowingFluid> fluid, BlockBehaviour.Properties properties) {
        super(fluid, properties);
    }

    @Override
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (level.isClientSide || !(entity instanceof Player player) || player.isSpectator()) {
            return;
        }
        refresh(player, ModEffects.ECHO.get());
        refresh(player, MobEffects.DARKNESS);
    }

    private static void refresh(Player player, MobEffect effect) {
        MobEffectInstance current = player.getEffect(effect);
        if (current == null || current.getDuration() < REFRESH_THRESHOLD) {
            player.addEffect(new MobEffectInstance(effect, EFFECT_DURATION, 0, false, false, true));
        }
    }
}
