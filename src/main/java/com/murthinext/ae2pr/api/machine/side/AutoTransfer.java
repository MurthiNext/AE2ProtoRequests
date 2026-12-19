package com.murthinext.ae2pr.api.machine.side;

public enum AutoTransfer {
    PULL(6, "autoPull", "gui.ae2pr.side_config.auto_pull", "gui.ae2pr.machine_part.auto.pull"),
    PUSH(7, "autoPush", "gui.ae2pr.side_config.auto_push", "gui.ae2pr.machine_part.auto.push");

    private final int buttonId;
    private final String tagKey;
    private final String panelTitleKey;
    private final String buttonTitleKey;

    AutoTransfer(int buttonId, String tagKey, String panelTitleKey, String buttonTitleKey) {
        this.buttonId = buttonId;
        this.tagKey = tagKey;
        this.panelTitleKey = panelTitleKey;
        this.buttonTitleKey = buttonTitleKey;
    }

    public int buttonId() {
        return buttonId;
    }

    public String tagKey() {
        return tagKey;
    }

    public String panelTitleKey() {
        return panelTitleKey;
    }

    public String buttonTitleKey() {
        return buttonTitleKey;
    }
}
