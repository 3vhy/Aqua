package dev.aqua.client.stream.show;

import dev.aqua.client.setting.EnumSetting;

/** Where the draw is played. */
public enum ShowPlace implements EnumSetting.Displayable {
    GLASS("Glass screen"), OVERLAY("Over the game"), WORLD("In the world");

    private final String label;

    ShowPlace(String label) {
        this.label = label;
    }

    @Override
    public String displayName() {
        return label;
    }
}
