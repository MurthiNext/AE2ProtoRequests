package com.murthinext.ae2pr.api.machine;

public interface WorkSwitchHost {

    boolean isWorkPaused();

    boolean isPauseAfterRound();

    boolean pressWorkSwitch(boolean delayed);
}
