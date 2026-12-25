package com.murthinext.ae2pr.mixin.ae2.items.tools.powered;

import appeng.core.AEConfig;
import appeng.core.AppEng;
import appeng.core.sync.BasePacket;
import appeng.items.tools.powered.MatterCannonItem;
import appeng.util.LookDirection;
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

// 开启手感优化时拦截 AE2 物质炮发包与原版挥手结果，改发携带发射者与手持侧信息的数据包；同时支持元件工作台破坏方块开关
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

    @Inject(method = "fireCannon", at = @At("HEAD"), remap = false)
    private void ae2pr$beginShot(
            Level level, ItemStack stack, Player player, LookDirection dir, CallbackInfoReturnable<Boolean> cir) {
        if (!level.isClientSide()) {
            ae2pr$BLOCK_DAMAGE_ALLOWED.set(MatterCannonConfig.canDamageBlocks(stack));
            if (ServerConfig.ENABLE_BETTER_MATTER_CANNON.get()) {
                BetterMatterCannon.beginShot(player, stack);
            }
        }
    }

    @Inject(method = "fireCannon", at = @At("RETURN"), remap = false)
    private void ae2pr$finishShot(
            Level level, ItemStack stack, Player player, LookDirection dir, CallbackInfoReturnable<Boolean> cir) {
        if (!level.isClientSide()) {
            ae2pr$BLOCK_DAMAGE_ALLOWED.remove();
            BetterMatterCannon.finishShot();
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
