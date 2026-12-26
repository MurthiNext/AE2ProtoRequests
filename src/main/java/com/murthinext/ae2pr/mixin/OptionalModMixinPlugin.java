package com.murthinext.ae2pr.mixin;

import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

// 按子包名保护可选模组 Mixin，避免未安装时加载相关类导致崩溃
public class OptionalModMixinPlugin implements IMixinConfigPlugin {

    private static final String PREFIX = "com.murthinext.ae2pr.mixin.";

    private static final Map<String, String> OPTIONAL_MODS = Map.of(
            "advanced_ae", "advanced_ae",
            "ae2cs", "ae2cs",
            "extendedae", "expatternprovider",
            "guideme", "guideme");

    @Override
    public void onLoad(String mixinPackage) {}

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (!mixinClassName.startsWith(PREFIX)) {
            return true;
        }
        String rest = mixinClassName.substring(PREFIX.length());
        int dot = rest.indexOf('.');
        if (dot <= 0) {
            return true;
        }
        String modId = OPTIONAL_MODS.get(rest.substring(0, dot));
        return modId == null || isModPresent(modId);
    }

    private static boolean isModPresent(String modId) {
        ModList modList = ModList.get();
        if (modList != null) {
            return modList.isLoaded(modId);
        }
        LoadingModList loadingModList = LoadingModList.get();
        return loadingModList != null && loadingModList.getModFileById(modId) != null;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
