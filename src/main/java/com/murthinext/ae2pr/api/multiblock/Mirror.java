package com.murthinext.ae2pr.api.multiblock;

public enum Mirror {
    NONE(false, false),
    SIDE(true, false),
    FRONT(false, true),
    BOTH(true, true);

    private final boolean side;
    private final boolean front;

    Mirror(boolean side, boolean front) {
        this.side = side;
        this.front = front;
    }

    public boolean side() {
        return side;
    }

    public boolean front() {
        return front;
    }

    public static Mirror of(boolean side, boolean front) {
        if (!side) {
            return front ? FRONT : NONE;
        }
        return front ? BOTH : SIDE;
    }
}
