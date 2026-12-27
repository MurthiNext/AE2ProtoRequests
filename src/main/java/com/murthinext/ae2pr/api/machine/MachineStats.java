package com.murthinext.ae2pr.api.machine;

import net.minecraft.network.FriendlyByteBuf;

public record MachineStats(MachineStat speed, MachineStat energy, MachineStat parallel) {

    public MachineStat stat(DataStat type) {
        return switch (type) {
            case SPEED -> speed;
            case ENERGY -> energy;
            case PARALLEL -> parallel;
        };
    }

    public void write(FriendlyByteBuf buffer) {
        speed.write(buffer);
        energy.write(buffer);
        parallel.write(buffer);
    }

    public static MachineStats read(FriendlyByteBuf buffer) {
        return new MachineStats(MachineStat.read(buffer), MachineStat.read(buffer), MachineStat.read(buffer));
    }
}
