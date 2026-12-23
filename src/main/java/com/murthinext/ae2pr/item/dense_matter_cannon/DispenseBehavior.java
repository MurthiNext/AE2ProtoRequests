package com.murthinext.ae2pr.item.dense_matter_cannon;

import appeng.util.LookDirection;
import appeng.util.Platform;
import net.minecraft.core.BlockSource;
import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.core.dispenser.DefaultDispenseItemBehavior;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.phys.Vec3;

final class DispenseBehavior extends DefaultDispenseItemBehavior {

    @Override
    protected ItemStack execute(BlockSource source, ItemStack dispensedItem) {
        if (dispensedItem.getItem() instanceof DenseMatterCannonItem cannon) {
            Position position = DispenserBlock.getDispensePosition(source);
            Direction direction = source.getBlockState().getValue(DispenserBlock.FACING);

            Vec3 src = new Vec3(position.x(), position.y(), position.z());
            LookDirection dir = new LookDirection(
                    src,
                    src.add(
                            32.0D * direction.getStepX(),
                            32.0D * direction.getStepY(),
                            32.0D * direction.getStepZ()));

            ServerLevel level = source.getLevel();
            Player player = Platform.getFakePlayer(level, null);
            Platform.configurePlayer(player, direction, source.getEntity());
            cannon.fireCannon(level, dispensedItem, player, dir);
        }
        return dispensedItem;
    }
}
