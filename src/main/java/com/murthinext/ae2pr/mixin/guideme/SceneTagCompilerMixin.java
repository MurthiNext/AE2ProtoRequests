package com.murthinext.ae2pr.mixin.guideme;

import com.murthinext.ae2pr.integration.guideme.MultiblockStructureElementCompiler;
import guideme.extensions.ExtensionCollection;
import guideme.scene.SceneTagCompiler;
import guideme.scene.element.SceneElementTagCompiler;
import java.util.Map;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 向 GuideME 的 {@link SceneTagCompiler} 补充注册 {@code <MultiblockStructure>} 场景元素，使 AE2 原版指南也能解析多方块结构预览。
 *
 * <ul>
 *     <li>{@code onExtensionsBuilt}（TAIL）：若当前指南未显式覆盖该标签，则注册 {@link MultiblockStructureElementCompiler}。</li>
 * </ul>
 */
@Pseudo
@Mixin(value = SceneTagCompiler.class, remap = false)
public abstract class SceneTagCompilerMixin {

    @Shadow(remap = false)
    @Final
    private Map<String, SceneElementTagCompiler> elementTagCompilers;

    @Inject(method = "onExtensionsBuilt", at = @At("TAIL"), remap = false)
    private void ae2pr$registerMultiblockElement(ExtensionCollection extensions, CallbackInfo ci) {
        MultiblockStructureElementCompiler compiler = new MultiblockStructureElementCompiler();
        for (String tagName : compiler.getTagNames()) {
            elementTagCompilers.putIfAbsent(tagName, compiler);
        }
    }
}
