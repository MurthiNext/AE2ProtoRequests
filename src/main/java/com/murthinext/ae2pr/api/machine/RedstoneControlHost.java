package com.murthinext.ae2pr.api.machine;

public interface RedstoneControlHost {

    RedstoneMode getRedstoneMode();

    boolean cycleRedstoneMode();

    boolean isRedstoneBlocked();
}
