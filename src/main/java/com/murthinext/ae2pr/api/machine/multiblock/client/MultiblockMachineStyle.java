package com.murthinext.ae2pr.api.machine.multiblock.client;

import com.murthinext.ae2pr.api.machine.client.MachineStyle;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMode;
import java.util.Map;

public interface MultiblockMachineStyle extends MachineStyle {

    Map<MultiblockMode, MultiblockModeButton.Icon> modeIcons();
}
