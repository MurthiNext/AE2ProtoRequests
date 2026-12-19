package com.murthinext.ae2pr.api.machine.side;

import java.util.EnumMap;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import org.jetbrains.annotations.Nullable;

public final class SideConfig {

    public enum Button {
        DOWN(Direction.DOWN, 0),
        UP(Direction.UP, 1),
        NORTH(Direction.NORTH, 2),
        SOUTH(Direction.SOUTH, 3),
        WEST(Direction.WEST, 4),
        EAST(Direction.EAST, 5),
        AUTO_PULL(null, 6),
        AUTO_PUSH(null, 7),
        CLEAR(null, 8);

        @Nullable
        private final Direction direction;
        private final int id;

        Button(@Nullable Direction direction, int id) {
            this.direction = direction;
            this.id = id;
        }

        public int id() {
            return id;
        }

        @Nullable
        public Direction direction() {
            return direction;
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

        public static Button fromDirection(Direction dir) {
            return switch (dir) {
                case DOWN -> DOWN;
                case UP -> UP;
                case NORTH -> NORTH;
                case SOUTH -> SOUTH;
                case WEST -> WEST;
                case EAST -> EAST;
            };
        }
    }

    private static final String TAG_MODES = "modes";

    private final EnumMap<Direction, SideMode> modes = new EnumMap<>(Direction.class);
    private final EnumMap<AutoTransfer, Boolean> autoTransfers = new EnumMap<>(AutoTransfer.class);

    public SideConfig() {
        reset(SideMode.INPUT);
    }

    public SideMode get(Direction dir) {
        return modes.getOrDefault(dir, SideMode.INPUT);
    }

    public void reset(SideMode mode) {
        for (Direction dir : Direction.values()) {
            modes.put(dir, mode);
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

    // 菜单按钮协议边界：按 id 解析为按钮枚举，未知 id 返回 false
    public boolean pressButton(int id) {
        Button button = Button.fromId(id);
        return button != null && pressButton(button);
    }

    public boolean pressButton(@Nullable Button button) {
        if (button == null) {
            return false;
        }
        switch (button) {
            case DOWN, UP, NORTH, SOUTH, WEST, EAST -> {
                Direction dir = button.direction();
                modes.put(dir, get(dir).next());
            }
            case AUTO_PULL -> toggleAutoTransfer(AutoTransfer.PULL);
            case AUTO_PUSH -> toggleAutoTransfer(AutoTransfer.PUSH);
            case CLEAR -> reset(SideMode.NONE);
        }
        return true;
    }

    public static int directionButton(Direction dir) {
        return Button.fromDirection(dir).id();
    }

    public void save(CompoundTag tag) {
        CompoundTag modesTag = new CompoundTag();
        for (Direction dir : Direction.values()) {
            modesTag.putString(dir.getName(), get(dir).name());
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
            for (Direction dir : Direction.values()) {
                String name = modesTag.getString(dir.getName());
                if (name.isEmpty()) {
                    continue;
                }
                try {
                    modes.put(dir, SideMode.valueOf(name));
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        for (AutoTransfer transfer : AutoTransfer.values()) {
            setAutoTransfer(transfer, tag.getBoolean(transfer.tagKey()));
        }
    }

    public void writeToStream(FriendlyByteBuf buffer) {
        for (Direction dir : Direction.values()) {
            buffer.writeByte(get(dir).id());
        }
        for (AutoTransfer transfer : AutoTransfer.values()) {
            buffer.writeBoolean(isAutoTransfer(transfer));
        }
    }

    public void readFromStream(FriendlyByteBuf buffer) {
        for (Direction dir : Direction.values()) {
            modes.put(dir, SideMode.byId(buffer.readUnsignedByte()));
        }
        for (AutoTransfer transfer : AutoTransfer.values()) {
            setAutoTransfer(transfer, buffer.readBoolean());
        }
    }
}
