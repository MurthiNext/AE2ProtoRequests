package com.murthinext.ae2pr.api.machine.client;

import com.murthinext.ae2pr.api.util.HookSlot;
import net.minecraft.resources.ResourceLocation;

public final class GuideOpenerHook {

    @FunctionalInterface
    public interface Opener {
        void open(ResourceLocation page);
    }

    private static final HookSlot<Opener> HOOK = new HookSlot<>("GuideOpenerHook");

    private GuideOpenerHook() {}

    public static void install(Opener impl) {
        HOOK.install(impl);
    }

    public static boolean isInstalled() {
        return HOOK.isInstalled();
    }

    public static void open(ResourceLocation page) {
        HOOK.require().open(page);
    }
}
