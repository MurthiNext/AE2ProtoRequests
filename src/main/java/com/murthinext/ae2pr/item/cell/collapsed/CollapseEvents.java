package com.murthinext.ae2pr.item.cell.collapsed;

import appeng.blockentity.AEBaseBlockEntity;
import com.murthinext.ae2pr.core.config.ExtraConfig;
import com.murthinext.ae2pr.core.config.ServerConfig;
import com.murthinext.ae2pr.core.registry.ModDamageTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.ProtectionEnchantment;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * 坍缩相关事件：第三方机器的通用坍缩入口，以及坍缩元件拆解时的爆炸结算。
 * <p>
 * 前者在玩家破坏方块时，若该方块在 {@code collapse.extraEnableCollapse} 内且物品总量达到阈值，
 * 就把内容压成元件就地掉落并清空库存，后续原版掉落自然为空。
 * <p>
 * AE 生态的方块由 {@code AEBaseBlockEntityDropsMixin} 走掉落列表处理，这里跳过以免重复。
 */
public final class CollapseEvents {

    private CollapseEvents() {}

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!ServerConfig.ENABLE_COLLAPSE.get() || event.isCanceled() || CollapseHandler.isCapturing()) {
            return;
        }
        var player = event.getPlayer();
        if (player == null || player.isCreative()) {
            // 创造模式破坏不掉落任何东西，这里保持一致
            return;
        }
        var level = event.getLevel();
        if (level.isClientSide() || !(level instanceof net.minecraft.world.level.Level world)) {
            return;
        }
        BlockEntity blockEntity = level.getBlockEntity(event.getPos());
        if (blockEntity == null || blockEntity instanceof AEBaseBlockEntity) {
            return;
        }
        ItemStack cell;
        try {
            cell = CollapseHandler.tryCollapse(blockEntity);
        } catch (RuntimeException e) {
            // 第三方库存实现异常不应打断正常破坏流程
            return;
        }
        if (cell != null) {
            Block.popResource(world, event.getPos(), cell);
        }
    }

    @SubscribeEvent
    public static void onExplosionDetonate(ExplosionEvent.Detonate event) {
        Explosion explosion = event.getExplosion();
        if (!explosion.getDamageSource().is(ModDamageTypes.COLLAPSE)) {
            return;
        }
        // 除拆解者外的生物不受伤害，也不受击退
        event.getAffectedEntities().clear();
        if (!ServerConfig.ENABLE_EXPLODE_HURT.get() || !(explosion.getDirectSourceEntity() instanceof Player player)) {
            return;
        }
        knockbackPlayer(explosion, player);
        player.hurt(
                explosion.getDamageSource(), player.getMaxHealth() * ExtraConfig.COLLAPSED_CELL_EXPLOSION_DAMAGE_RATIO);
    }

    private static void knockbackPlayer(Explosion explosion, Player player) {
        Vec3 center = explosion.getPosition();
        double distance = Math.sqrt(player.distanceToSqr(center)) / (ExtraConfig.COLLAPSED_CELL_EXPLOSION_POWER * 2.0);
        if (distance > 1.0) {
            return;
        }
        double dx = player.getX() - center.x;
        double dy = player.getEyeY() - center.y;
        double dz = player.getZ() - center.z;
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (length == 0.0) {
            return;
        }
        double strength = (1.0 - distance) * Explosion.getSeenPercent(center, player);
        double dampened = ProtectionEnchantment.getExplosionKnockbackAfterDampener(player, strength);
        Vec3 push = new Vec3(dx / length * dampened, dy / length * dampened, dz / length * dampened);
        player.setDeltaMovement(player.getDeltaMovement().add(push));
        // 服务端靠这个把击退同步给客户端
        explosion.getHitPlayers().put(player, push);
    }
}
