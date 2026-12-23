package com.murthinext.ae2pr.api.def;

import com.murthinext.ae2pr.api.text.Voltage;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.GlassBlock;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;

/**
 * 方块构建器：声明、注册与 datagen 元数据在同一条链上完成。
 */
public final class BlockBuilder<T extends Block> {

    private final BlockRegistry registry;
    private final String id;

    private BlockGroup group = BlockGroup.NONE;
    private Supplier<Block.Properties> properties;
    private Function<Block.Properties, T> propertiesFactory;
    private Supplier<T> factory;

    @Nullable
    private Function<Block, BlockItem> itemFactory;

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

    private BlockBuilder(
            BlockBuilder<?> source,
            @Nullable Supplier<T> factory,
            @Nullable Function<Block.Properties, T> propertiesFactory) {
        this.registry = source.registry;
        this.id = source.id;
        this.group = source.group;
        this.properties = source.properties;
        this.factory = factory;
        this.propertiesFactory = propertiesFactory;
        this.itemFactory = source.itemFactory;
        this.noItem = source.noItem;
        this.model = source.model;
        this.modelPath = source.modelPath;
        this.itemModel = source.itemModel;
        this.itemParent = source.itemParent;
        this.toolTier = source.toolTier;
        this.loot = source.loot;
        this.tags.addAll(source.tags);
        this.automaticToolTags = source.automaticToolTags;
        this.uvLock = source.uvLock;
    }

    public BlockBuilder<T> group(BlockGroup group) {
        ensureNotRegistered();
        this.group = Objects.requireNonNull(group, "group");
        return this;
    }

    public BlockBuilder<T> properties(Supplier<Block.Properties> properties) {
        ensureNotRegistered();
        this.properties = Objects.requireNonNull(properties, "properties");
        return this;
    }

    public <U extends Block> BlockBuilder<U> block(Supplier<U> factory) {
        ensureNotRegistered();
        return new BlockBuilder<>(this, Objects.requireNonNull(factory, "factory"), null);
    }

    public <U extends Block> BlockBuilder<U> block(Function<Block.Properties, U> factory) {
        ensureNotRegistered();
        return new BlockBuilder<>(this, null, Objects.requireNonNull(factory, "factory"));
    }

    public BlockBuilder<Block> disassemblable() {
        return block((Function<Block.Properties, Block>) DisassemblableBlock::new);
    }

    public BlockBuilder<GlassBlock> disassemblableGlass() {
        return block((Function<Block.Properties, GlassBlock>) DisassemblableGlassBlock::new);
    }

    public BlockBuilder<T> item(Function<Block, BlockItem> itemFactory) {
        ensureNotRegistered();
        this.itemFactory = Objects.requireNonNull(itemFactory, "itemFactory");
        this.noItem = false;
        return this;
    }

    public BlockBuilder<T> noItem() {
        ensureNotRegistered();
        this.noItem = true;
        return this;
    }

    public BlockBuilder<T> model(BlockModel model) {
        ensureNotRegistered();
        this.model = Objects.requireNonNull(model, "model");
        return this;
    }

    public BlockBuilder<T> modelPath(String modelPath) {
        ensureNotRegistered();
        this.modelPath = Objects.requireNonNull(modelPath, "modelPath");
        return this;
    }

    public BlockBuilder<T> itemModel(ItemModel itemModel) {
        ensureNotRegistered();
        this.itemModel = Objects.requireNonNull(itemModel, "itemModel");
        return this;
    }

    public BlockBuilder<T> itemParent(String itemParent) {
        ensureNotRegistered();
        this.itemParent = Objects.requireNonNull(itemParent, "itemParent");
        return this;
    }

    public BlockBuilder<T> toolTier(ToolTier toolTier) {
        ensureNotRegistered();
        this.toolTier = Objects.requireNonNull(toolTier, "toolTier");
        return this;
    }

    public BlockBuilder<T> loot(LootSpec loot) {
        ensureNotRegistered();
        this.loot = Objects.requireNonNull(loot, "loot");
        return this;
    }

    public BlockBuilder<T> tag(TagKey<Block> tag) {
        ensureNotRegistered();
        Objects.requireNonNull(tag, "tag");
        if (!tags.contains(tag)) {
            tags.add(tag);
        }
        return this;
    }

    public BlockBuilder<T> automaticToolTags(boolean automaticToolTags) {
        ensureNotRegistered();
        this.automaticToolTags = automaticToolTags;
        return this;
    }

    public BlockBuilder<T> uvLock(boolean uvLock) {
        ensureNotRegistered();
        this.uvLock = uvLock;
        return this;
    }

    public BlockSet<T> register() {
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

        RegistryObject<T> block = registry.blocks().register(id, this::createBlock);
        Function<Block, BlockItem> resolvedItemFactory = resolveItemFactory();
        RegistryObject<BlockItem> item =
                noItem ? null : registry.items().register(id, () -> resolvedItemFactory.apply(block.get()));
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

    private Function<Block, BlockItem> resolveItemFactory() {
        if (itemFactory != null) {
            return itemFactory;
        }
        return Voltage.of(id) != null
                ? block -> new VoltageBlockItem(block, new Item.Properties())
                : block -> new BlockItem(block, new Item.Properties());
    }

    private T createBlock() {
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
