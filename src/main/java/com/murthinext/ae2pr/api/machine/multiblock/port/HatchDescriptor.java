package com.murthinext.ae2pr.api.machine.multiblock.port;

import java.util.Objects;
import org.jetbrains.annotations.Nullable;

public record HatchDescriptor(
        HatchKind kind,
        HatchSharePolicy sharePolicy,
        @Nullable String descriptionKey) {

    public static final HatchDescriptor DEFAULT = new HatchDescriptor(HatchKind.BASIC, HatchSharePolicy.ALLOWED, null);

    public HatchDescriptor {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(sharePolicy, "sharePolicy");
    }

    public static HatchDescriptor allowed(HatchKind kind, @Nullable String descriptionKey) {
        return new HatchDescriptor(kind, HatchSharePolicy.ALLOWED, descriptionKey);
    }

    public static HatchDescriptor denied(HatchKind kind, @Nullable String descriptionKey) {
        return new HatchDescriptor(kind, HatchSharePolicy.FORBIDDEN, descriptionKey);
    }
}
