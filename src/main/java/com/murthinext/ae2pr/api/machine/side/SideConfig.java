package com.murthinext.ae2pr.api.machine.side;

import appeng.api.orientation.BlockOrientation;
import appeng.api.orientation.RelativeSide;
import com.murthinext.ae2pr.api.util.EnumUtils;
import java.util.EnumMap;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import org.jetbrains.annotations.Nullable;

public final class SideConfig {

    public enum Button {
        BOTTOM(RelativeSide.BOTTOM, 0),
        TOP(RelativeSide.TOP, 1),
        FRONT(RelativeSide.FRONT, 2),
        BACK(RelativeSide.BACK, 3),
        LEFT(RelativeSide.LEFT, 4),
        RIGHT(RelativeSide.RIGHT, 5),
        AUTO_PULL(null, 6),
        AUTO_PUSH(null, 7),
        CLEAR(null, 8);

        @Nullable
        private final RelativeSide side;

        private final int id;

        Button(@Nullable RelativeSide side, int id) {
            this.side = side;
            this.id = id;
        }

        public int id() {
            return id;
        }

        @Nullable
        public RelativeSide side() {
            return side;
        }

        @Nullable
        public static Button fromId(int id) {
            for (Button button : values()) {
                if (button.id == id) {
                    return button;
                }
            }
            return null;
        }

        public static Button fromSide(RelativeSide side) {
            return switch (side) {
                case BOTTOM -> BOTTOM;
                case TOP -> TOP;
                case FRONT -> FRONT;
                case BACK -> BACK;
                case LEFT -> LEFT;
                case RIGHT -> RIGHT;
            };
        }
    }

    private static final String TAG_MODES = "modes";

    private final EnumMap<RelativeSide, SideMode> modes = new EnumMap<>(RelativeSide.class);
    private final EnumMap<AutoTransfer, Boolean> autoTransfers = new EnumMap<>(AutoTransfer.class);

    public SideConfig() {
        reset(SideMode.INPUT);
    }

    public SideMode get(RelativeSide side) {
        return modes.getOrDefault(side, SideMode.INPUT);
    }

    public SideMode get(BlockOrientation orientation, Direction worldSide) {
        return get(orientation.getRelativeSide(worldSide));
    }

    public void set(RelativeSide side, SideMode mode) {
        modes.put(side, mode);
    }

    public void reset(SideMode mode) {
        for (RelativeSide side : RelativeSide.values()) {
            modes.put(side, mode);
        }
    }

    public boolean isAutoTransfer(AutoTransfer transfer) {
        return autoTransfers.getOrDefault(transfer, false);
    }

    public void setAutoTransfer(AutoTransfer transfer, boolean enabled) {
        autoTransfers.put(transfer, enabled);
    }

    public void toggleAutoTransfer(AutoTransfer transfer) {
        setAutoTransfer(transfer, !isAutoTransfer(transfer));
    }

    public boolean isAutoPull() {
        return isAutoTransfer(AutoTransfer.PULL);
    }

    public boolean isAutoPush() {
        return isAutoTransfer(AutoTransfer.PUSH);
    }

    public boolean pressButton(int id) {
        Button button = Button.fromId(id);
        return button != null && pressButton(button);
    }

    public boolean pressButton(@Nullable Button button) {
        if (button == null) {
            return false;
        }
        switch (button) {
            case BOTTOM, TOP, FRONT, BACK, LEFT, RIGHT -> {
                RelativeSide side = button.side();
                modes.put(side, get(side).next());
            }
            case AUTO_PULL -> toggleAutoTransfer(AutoTransfer.PULL);
            case AUTO_PUSH -> toggleAutoTransfer(AutoTransfer.PUSH);
            case CLEAR -> reset(SideMode.NONE);
        }
        return true;
    }

    public void save(CompoundTag tag) {
        CompoundTag modesTag = new CompoundTag();
        for (RelativeSide side : RelativeSide.values()) {
            modesTag.putString(side.name(), get(side).name());
        }
        tag.put(TAG_MODES, modesTag);
        for (AutoTransfer transfer : AutoTransfer.values()) {
            tag.putBoolean(transfer.tagKey(), isAutoTransfer(transfer));
        }
    }

    public void load(CompoundTag tag) {
        reset(SideMode.INPUT);
        if (tag.contains(TAG_MODES)) {
            CompoundTag modesTag = tag.getCompound(TAG_MODES);
            for (RelativeSide side : RelativeSide.values()) {
                String name = modesTag.getString(side.name());
                if (name.isEmpty()) {
                    continue;
                }
                SideMode mode = EnumUtils.byNameOrNull(SideMode.class, name);
                if (mode != null) {
                    modes.put(side, mode);
                }
            }
        }
        for (AutoTransfer transfer : AutoTransfer.values()) {
            setAutoTransfer(transfer, tag.getBoolean(transfer.tagKey()));
        }
    }

    public void writeToStream(FriendlyByteBuf buffer) {
        for (RelativeSide side : RelativeSide.values()) {
            buffer.writeByte(get(side).id());
        }
        for (AutoTransfer transfer : AutoTransfer.values()) {
            buffer.writeBoolean(isAutoTransfer(transfer));
        }
    }

    public void readFromStream(FriendlyByteBuf buffer) {
        for (RelativeSide side : RelativeSide.values()) {
            modes.put(side, SideMode.byId(buffer.readUnsignedByte()));
        }
        for (AutoTransfer transfer : AutoTransfer.values()) {
            setAutoTransfer(transfer, buffer.readBoolean());
        }
    }
}
