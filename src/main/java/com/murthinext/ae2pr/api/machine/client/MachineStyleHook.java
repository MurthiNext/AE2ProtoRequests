package com.murthinext.ae2pr.api.machine.client;

import com.murthinext.ae2pr.api.machine.MachineDefinition;
import com.murthinext.ae2pr.api.util.HookSlot;
import java.util.function.Function;

public final class MachineStyleHook {

    private static final HookSlot<Function<MachineDefinition<?>, MachineStyle>> HOOK =
            new HookSlot<>("MachineStyleHook");

    private MachineStyleHook() {}

    public static void install(Function<MachineDefinition<?>, MachineStyle> impl) {
        HOOK.install(impl);
    }

    public static boolean isInstalled() {
        return HOOK.isInstalled();
    }

    public static MachineStyle of(MachineDefinition<?> definition) {
        MachineStyle style = HOOK.require().apply(definition);
        if (style == null) {
            throw new IllegalStateException("Missing machine style: " + definition.id());
        }
        return style;
    }
}
