package com.murthinext.ae2pr.integration.guideme;

import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.api.machine.MachineDefinition;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMachineDefinition;
import com.murthinext.ae2pr.api.multiblock.AbstractStructureFacade;
import com.murthinext.ae2pr.api.multiblock.MultiblockPattern;
import com.murthinext.ae2pr.api.multiblock.MultiblockPreviewLayout;
import com.murthinext.ae2pr.block.feature.filter_press.FilterPressPlateBlock;
import com.murthinext.ae2pr.core.registry.ModMachines;
import com.murthinext.ae2pr.machine.crystal_reactor.CrystalReactor;
import guideme.compiler.PageCompiler;
import guideme.compiler.tags.MdxAttrs;
import guideme.document.LytErrorSink;
import guideme.libs.mdast.mdx.model.MdxJsxElementFields;
import guideme.scene.GuidebookScene;
import guideme.scene.element.SceneElementTagCompiler;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.IntSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;

public final class MultiblockStructureElementCompiler implements SceneElementTagCompiler {

    public static final String TAG_NAME = "MultiblockStructure";

    private record StructureEntry(MultiblockPattern pattern, IntSupplier maxRepeatSlices) {}

    private Map<ResourceLocation, StructureEntry> entries;

    @Override
    public Set<String> getTagNames() {
        return Set.of(TAG_NAME);
    }

    @Override
    public void compile(GuidebookScene scene, PageCompiler compiler, LytErrorSink errorSink, MdxJsxElementFields el) {
        ResourceLocation id = MdxAttrs.getRequiredId(compiler, errorSink, el, "id");
        if (id == null) {
            return;
        }
        StructureEntry entry = entries().get(id);
        if (entry == null) {
            errorSink.appendError(compiler, "Unknown multiblock structure: " + id, el);
            return;
        }
        Direction facing = MdxAttrs.getEnum(compiler, errorSink, el, "facing", Direction.NORTH);
        if (facing == null) {
            return;
        }
        if (!facing.getAxis().isHorizontal()) {
            errorSink.appendError(compiler, "Facing must be horizontal: " + facing.getSerializedName(), el);
            return;
        }
        MultiblockPattern pattern = entry.pattern();
        int minRepeats = pattern.minRepeatSlices();
        int maxRepeats = Math.max(minRepeats, entry.maxRepeatSlices().getAsInt());
        int repeatSlices =
                Mth.clamp(MdxAttrs.getInt(compiler, errorSink, el, "repeats", minRepeats), minRepeats, maxRepeats);
        Map<BlockPos, BlockState> states = MultiblockPreviewLayout.buildNormalizedStates(
                pattern, facing, repeatSlices, FilterPressPlateBlock::connectedShape);
        for (Map.Entry<BlockPos, BlockState> cell : states.entrySet()) {
            scene.getLevel().setBlock(cell.getKey(), cell.getValue(), 0);
        }
    }

    // 惰性初始化，避免在模组构造阶段触碰尚未完成的注册表
    private Map<ResourceLocation, StructureEntry> entries() {
        if (entries == null) {
            Map<ResourceLocation, StructureEntry> resolved = new HashMap<>();
            for (MachineDefinition<?> machine : ModMachines.all()) {
                if (machine instanceof MultiblockMachineDefinition<?> multiblock) {
                    AbstractStructureFacade structure = multiblock.structure();
                    resolved.put(
                            Ids.of(multiblock.id()),
                            new StructureEntry(structure.pattern(), structure::maxRepeatSlices));
                }
            }
            MultiblockPattern reactor = CrystalReactor.pattern();
            resolved.put(Ids.of("crystal_reactor"), new StructureEntry(reactor, reactor::maxRepeatSlices));
            entries = Map.copyOf(resolved);
        }
        return entries;
    }
}
