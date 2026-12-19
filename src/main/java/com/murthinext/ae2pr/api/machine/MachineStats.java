package com.murthinext.ae2pr.api.machine;

import net.minecraft.network.FriendlyByteBuf;

public record MachineStats(
        MachineStat speed,
        MachineStat energy,
        MachineStat parallel,
        double energyBase,
        EnergyMode energyMode) {

    public enum EnergyMode {
        PASSIVE(0),
        FIXED(1),
        RECIPE(2);

        private static final EnergyMode[] BY_ID = buildById();

        private final int id;

        EnergyMode(int id) {
            this.id = id;
        }

        public int id() {
            return id;
        }

        public static EnergyMode byId(int id) {
            return id >= 0 && id < BY_ID.length && BY_ID[id] != null ? BY_ID[id] : FIXED;
        }

        private static EnergyMode[] buildById() {
            int max = 0;
            for (EnergyMode mode : values()) {
                max = Math.max(max, mode.id);
            }
            EnergyMode[] byId = new EnergyMode[max + 1];
            for (EnergyMode mode : values()) {
                byId[mode.id] = mode;
            }
            return byId;
        }
    }

    public void write(FriendlyByteBuf buffer) {
        speed.write(buffer);
        energy.write(buffer);
        parallel.write(buffer);
        buffer.writeDouble(energyBase);
        buffer.writeByte(energyMode.id());
    }

    public static MachineStats read(FriendlyByteBuf buffer) {
        return new MachineStats(
                MachineStat.read(buffer),
                MachineStat.read(buffer),
                MachineStat.read(buffer),
                buffer.readDouble(),
                EnergyMode.byId(buffer.readUnsignedByte()));
    }
}
