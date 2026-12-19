package com.murthinext.ae2pr.api.multiblock;

import java.util.Objects;
import net.minecraft.core.Direction;

public record StructureOrientation(Direction front, Direction up, Mirror mirror) {

    public StructureOrientation {
        Objects.requireNonNull(mirror, "mirror");
    }

    public Direction direction(RelativeDirection relative) {
        return relative.getFacing(front, up, mirror);
    }
}
