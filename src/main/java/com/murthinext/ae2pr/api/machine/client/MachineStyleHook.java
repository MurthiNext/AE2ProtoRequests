package com.murthinext.ae2pr.api.machine.client;

import com.murthinext.ae2pr.api.machine.MachineDefinition;
import java.util.Objects;
import java.util.function.Function;

public final class MachineStyleHook {

    private static volatile Function<MachineDefinition<?>, MachineStyle> lookup;

    private MachineStyleHook() {}

    public static synchronized void install(Function<MachineDefinition<?>, MachineStyle> impl) {
        if (lookup != null) {
            throw new IllegalStateException("MachineStyleHook already installed");
        }
        lookup = Objects.requireNonNull(impl, "impl");
    }

    public static boolean isInstalled() {
        return lookup != null;
    }

    public static MachineStyle of(MachineDefinition<?> definition) {
        Function<MachineDefinition<?>, MachineStyle> installed = lookup;
        if (installed == null) {
            throw new IllegalStateException("MachineStyleHook not installed");
        }
        MachineStyle style = installed.apply(definition);
        if (style == null) {
            throw new IllegalStateException("Missing machine style: " + definition.id());
        }
        return style;
    }
}
