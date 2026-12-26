package com.murthinext.ae2pr.mixin.ae2.items.tools.powered;

import appeng.core.AEConfig;
import appeng.core.AppEng;
import appeng.core.sync.BasePacket;
import appeng.items.tools.powered.MatterCannonItem;
import appeng.util.LookDirection;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.murthinext.ae2pr.core.config.ServerConfig;
import com.murthinext.ae2pr.integration.ae2.item_feat.matter_cannon.BetterMatterCannon;
import com.murthinext.ae2pr.item.dense_matter_cannon.MatterCannonConfig;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 改造 AE2 物质炮的发射表现与方块破坏控制，接入本模组手感优化与元件工作台破坏开关。
 *
 * <ul>
 *     <li>{@code use}（RETURN）：启用物质炮手感优化时，将 {@code SUCCESS} 结果转为 {@code consume} 以抑制原版挥手动作。</li>
 *     <li>{@code fireCannon}（WrapMethod）：在服务端发射周期内通过 {@code ThreadLocal} 缓存物品级方块破坏允许状态，并维护 {@link BetterMatterCannon} 发射上下文，异常时也在 {@code finally} 中清理。</li>
 *     <li>{@code standardAmmo}（WrapOperation on {@code AEConfig#isMatterCanonBlockDamageEnabled}）：结合元件工作台配置的物品级开关判定是否允许破坏方块。</li>
 *     <li>{@code shootPaintBalls} / {@code standardAmmo}（WrapOperation on {@code AppEng#sendToAllNearExcept}）：启用手感优化时拦截 AE2 原生发包，改为调用 {@link BetterMatterCannon#recordWave} 发送带发射者与手持侧信息的冲击波。</li>
 * </ul>
 */
@Mixin(MatterCannonItem.class)
public abstract class MatterCannonItemMixin {

    @Unique
    private static final ThreadLocal<Boolean> ae2pr$BLOCK_DAMAGE_ALLOWED = new ThreadLocal<>();

    @Inject(method = "use", at = @At("RETURN"), cancellable = true)
    private void ae2pr$suppressUseSwing(
            Level level,
            Player player,
            InteractionHand hand,
            CallbackInfoReturnable<InteractionResultHolder<ItemStack>> cir) {
        if (ServerConfig.ENABLE_BETTER_MATTER_CANNON.get()
                && cir.getReturnValue().getResult() == InteractionResult.SUCCESS) {
            cir.setReturnValue(
                    InteractionResultHolder.consume(cir.getReturnValue().getObject()));
        }
    }

    @WrapMethod(method = "fireCannon", remap = false)
    private boolean ae2pr$wrapShot(
            Level level, ItemStack stack, Player player, LookDirection dir, Operation<Boolean> original) {
        if (level.isClientSide()) {
            return original.call(level, stack, player, dir);
        }
        ae2pr$BLOCK_DAMAGE_ALLOWED.set(MatterCannonConfig.canDamageBlocks(stack));
        boolean betterCannon = ServerConfig.ENABLE_BETTER_MATTER_CANNON.get();
        if (betterCannon) {
            BetterMatterCannon.beginShot(player, stack);
        }
        try {
            return original.call(level, stack, player, dir);
        } finally {
            ae2pr$BLOCK_DAMAGE_ALLOWED.remove();
            if (betterCannon) {
                BetterMatterCannon.finishShot();
            }
        }
    }

    @WrapOperation(
            method = "standardAmmo",
            at = @At(value = "INVOKE", target = "Lappeng/core/AEConfig;isMatterCanonBlockDamageEnabled()Z"),
            remap = false)
    private boolean ae2pr$checkBlockDamageConfig(AEConfig config, Operation<Boolean> original) {
        Boolean allowed = ae2pr$BLOCK_DAMAGE_ALLOWED.get();
        return original.call(config) && (allowed == null || allowed);
    }

    @WrapOperation(
            method = {"shootPaintBalls", "standardAmmo"},
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lappeng/core/AppEng;sendToAllNearExcept(Lnet/minecraft/world/entity/player/Player;DDDDLnet/minecraft/world/level/Level;Lappeng/core/sync/BasePacket;)V"),
            remap = false)
    private void ae2pr$redirectShotPacket(
            AppEng appEng,
            Player except,
            double x,
            double y,
            double z,
            double range,
            Level level,
            BasePacket packet,
            Operation<Void> original,
            @Local(argsOnly = true) Player shooter,
            @Local(argsOnly = true, ordinal = 2) Vec3 direction,
            @Local HitResult hit) {
        if (!ServerConfig.ENABLE_BETTER_MATTER_CANNON.get()) {
            original.call(appEng, except, x, y, z, range, level, packet);
            return;
        }
        BetterMatterCannon.recordWave(level, shooter, x, y, z, direction, hit);
    }
}
