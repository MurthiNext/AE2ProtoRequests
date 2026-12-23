package com.murthinext.ae2pr.api.machine.client;

import java.util.Objects;
import net.minecraft.resources.ResourceLocation;

public final class GuideOpener {

    @FunctionalInterface
    public interface Opener {
        void open(ResourceLocation page);
    }

    private static volatile Opener opener;

    private GuideOpener() {}

    public static synchronized void install(Opener impl) {
        if (opener != null) {
            throw new IllegalStateException("Guide opener already installed");
        }
        opener = Objects.requireNonNull(impl, "impl");
    }

    public static boolean isInstalled() {
        return opener != null;
    }

    public static void open(ResourceLocation page) {
        Opener installed = opener;
        if (installed == null) {
            throw new IllegalStateException("Guide opener not installed");
        }
        installed.open(page);
    }
}
