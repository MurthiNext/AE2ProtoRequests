package com.murthinext.ae2pr.api.def;

import java.util.function.Supplier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;

/**
 * 一次声明即完成注册的方块及其物品。物品工厂为空时只注册方块本身。
 * get() 与 RegistryObject.get() 同签名，调用点无需区分。
 */
public final class BlockSet<T extends Block> implements Supplier<T> {

    private final String id;
    private final BlockGroup group;
    private final RegistryObject<T> block;

    @Nullable
    private final RegistryObject<BlockItem> item;

    private final BlockAssets assets;

    BlockSet(
            String id,
            BlockGroup group,
            RegistryObject<T> block,
            @Nullable RegistryObject<BlockItem> item,
            BlockAssets assets) {
        this.id = id;
        this.group = group;
        this.block = block;
        this.item = item;
        this.assets = assets;
    }

    @Override
    public T get() {
        return block.get();
    }

    public RegistryObject<T> holder() {
        return block;
    }

    public BlockItem item() {
        if (item == null) {
            throw new IllegalStateException("block has no item: " + id);
        }
        return item.get();
    }

    @Nullable
    public RegistryObject<BlockItem> itemHolder() {
        return item;
    }

    public boolean hasItem() {
        return item != null;
    }

    public String id() {
        return id;
    }

    public BlockGroup group() {
        return group;
    }

    public BlockAssets assets() {
        return assets;
    }
}
