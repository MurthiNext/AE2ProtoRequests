package com.murthinext.ae2pr.api.def;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;

import com.murthinext.ae2pr.api.def.type.DisassemblableBlock;
import com.murthinext.ae2pr.api.def.type.DisassemblableGlassBlock;
import com.murthinext.ae2pr.api.def.type.VoltageBlockItem;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;

/**
 * 方块构建器：声明、注册与 datagen 元数据在同一条链上完成。
 */
public final class BlockBuilder {

    private final BlockRegistry registry;
    private final String id;

    private BlockGroup group = BlockGroup.NONE;
    private Supplier<Block.Properties> properties;
    private Function<Block.Properties, ? extends Block> propertiesFactory;
    private Supplier<? extends Block> factory;
    private Function<Block, BlockItem> itemFactory = block -> new VoltageBlockItem(block, new Item.Properties());
    private boolean noItem;

    private BlockModel model = BlockModel.SIMPLE;

    @Nullable
    private String modelPath;

    private ItemModel itemModel = ItemModel.DEFAULT;

    @Nullable
    private String itemParent;

    private ToolTier toolTier = ToolTier.NONE;
    private LootSpec loot = LootSpec.self();
    private final List<TagKey<Block>> tags = new ArrayList<>();
    private boolean automaticToolTags = true;
    private boolean uvLock = true;

    private boolean registered;

    BlockBuilder(BlockRegistry registry, String id) {
        this.registry = registry;
        this.id = id;
    }

    public BlockBuilder group(BlockGroup group) {
        ensureNotRegistered();
        this.group = Objects.requireNonNull(group, "group");
        return this;
    }

    public BlockBuilder properties(Supplier<Block.Properties> properties) {
        ensureNotRegistered();
        this.properties = Objects.requireNonNull(properties, "properties");
        return this;
    }

    public BlockBuilder block(Supplier<? extends Block> factory) {
        ensureNotRegistered();
        this.factory = Objects.requireNonNull(factory, "factory");
        this.propertiesFactory = null;
        return this;
    }

    public BlockBuilder block(Function<Block.Properties, ? extends Block> factory) {
        ensureNotRegistered();
        this.propertiesFactory = Objects.requireNonNull(factory, "factory");
        this.factory = null;
        return this;
    }

    public BlockBuilder disassemblable() {
        return block(DisassemblableBlock::new);
    }

    public BlockBuilder disassemblableGlass() {
        return block(DisassemblableGlassBlock::new);
    }

    public BlockBuilder item(Function<Block, BlockItem> itemFactory) {
        ensureNotRegistered();
        this.itemFactory = Objects.requireNonNull(itemFactory, "itemFactory");
        this.noItem = false;
        return this;
    }

    public BlockBuilder noItem() {
        ensureNotRegistered();
        this.noItem = true;
        return this;
    }

    public BlockBuilder model(BlockModel model) {
        ensureNotRegistered();
        this.model = Objects.requireNonNull(model, "model");
        return this;
    }

    public BlockBuilder modelPath(String modelPath) {
        ensureNotRegistered();
        this.modelPath = Objects.requireNonNull(modelPath, "modelPath");
        return this;
    }

    public BlockBuilder itemModel(ItemModel itemModel) {
        ensureNotRegistered();
        this.itemModel = Objects.requireNonNull(itemModel, "itemModel");
        return this;
    }

    public BlockBuilder itemParent(String itemParent) {
        ensureNotRegistered();
        this.itemParent = Objects.requireNonNull(itemParent, "itemParent");
        return this;
    }

    public BlockBuilder toolTier(ToolTier toolTier) {
        ensureNotRegistered();
        this.toolTier = Objects.requireNonNull(toolTier, "toolTier");
        return this;
    }

    public BlockBuilder loot(LootSpec loot) {
        ensureNotRegistered();
        this.loot = Objects.requireNonNull(loot, "loot");
        return this;
    }

    public BlockBuilder tag(TagKey<Block> tag) {
        ensureNotRegistered();
        Objects.requireNonNull(tag, "tag");
        if (!tags.contains(tag)) {
            tags.add(tag);
        }
        return this;
    }

    public BlockBuilder automaticToolTags(boolean automaticToolTags) {
        ensureNotRegistered();
        this.automaticToolTags = automaticToolTags;
        return this;
    }

    public BlockBuilder uvLock(boolean uvLock) {
        ensureNotRegistered();
        this.uvLock = uvLock;
        return this;
    }

    @SuppressWarnings("unchecked")
    public <T extends Block> BlockSet<T> register() {
        ensureNotRegistered();
        registered = true;
        if (propertiesFactory != null && properties == null) {
            throw new IllegalStateException("Block properties were not provided: " + id);
        }
        if (propertiesFactory == null && factory == null) {
            throw new IllegalStateException("Block factory was not provided: " + id);
        }
        if (factory != null && properties != null) {
            throw new IllegalStateException("Block properties cannot be used with a plain factory: " + id);
        }

        RegistryObject<T> block = (RegistryObject<T>) registry.blocks().register(id, this::createBlock);
        RegistryObject<BlockItem> item =
                noItem ? null : registry.items().register(id, () -> itemFactory.apply(block.get()));
        BlockAssets assets = new BlockAssets(
                model,
                modelPath,
                noItem ? ItemModel.NONE : itemModel,
                itemParent,
                toolTier,
                loot,
                tags,
                automaticToolTags,
                uvLock);
        return registry.add(new BlockSet<>(id, group, block, item, assets));
    }

    private Block createBlock() {
        if (factory != null) {
            return factory.get();
        }
        return propertiesFactory.apply(properties.get());
    }

    private void ensureNotRegistered() {
        if (registered) {
            throw new IllegalStateException("Block builder already registered: " + id);
        }
    }
}
