package com.murthinext.ae2pr.api.machine;

public enum WorkPhase {
    IDLE(false, false, false, false),
    RUNNING(true, false, false, false),
    PAUSED_MANUAL_IDLE(false, true, false, false),
    PAUSED_MANUAL_JOB(true, true, false, false),
    PAUSE_PENDING(true, true, true, false),
    PAUSED_ERROR_IDLE(false, false, false, true),
    PAUSED_ERROR_JOB(true, false, false, true),
    PAUSED_ERROR_MANUAL_IDLE(false, true, false, true),
    PAUSED_ERROR_MANUAL_JOB(true, true, false, true),
    PAUSED_ERROR_PAUSE_PENDING(true, true, true, true);

    private final boolean hasJob;
    private final boolean workPaused;
    private final boolean pending;
    private final boolean hasError;
    private final boolean paused;

    WorkPhase(boolean hasJob, boolean workPaused, boolean pending, boolean hasError) {
        this.hasJob = hasJob;
        this.workPaused = workPaused;
        this.pending = pending;
        this.hasError = hasError;
        this.paused = hasError || (workPaused && !(pending && hasJob));
    }

    public boolean hasJob() {
        return hasJob;
    }

    public boolean workPaused() {
        return workPaused;
    }

    public boolean pending() {
        return pending;
    }

    public boolean hasError() {
        return hasError;
    }

    public boolean paused() {
        return paused;
    }

    public static WorkPhase resolve(boolean hasJob, boolean workPaused, boolean pending, boolean hasError) {
        boolean pendingValid = pending && workPaused && hasJob;
        if (hasError) {
            if (!workPaused) {
                return hasJob ? PAUSED_ERROR_JOB : PAUSED_ERROR_IDLE;
            }
            if (pendingValid) {
                return PAUSED_ERROR_PAUSE_PENDING;
            }
            return hasJob ? PAUSED_ERROR_MANUAL_JOB : PAUSED_ERROR_MANUAL_IDLE;
        }
        if (!workPaused) {
            return hasJob ? RUNNING : IDLE;
        }
        if (pendingValid) {
            return PAUSE_PENDING;
        }
        return hasJob ? PAUSED_MANUAL_JOB : PAUSED_MANUAL_IDLE;
    }
}
