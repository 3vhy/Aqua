package dev.aqua.client.phone.device;

import dev.aqua.client.setting.EnumSetting;

/** Colours of the phone's metal and glass. */
public enum Finish implements EnumSetting.Displayable {
    GRAPHITE("Graphite", 0xFF6E7178, 0xFF2B2D32, 0xFF3A3D43),
    SILVER("Silver", 0xFFE8EAEE, 0xFFE9EBEF, 0xFFF6F7F9),
    AQUA("Aqua", 0xFF7FC4E4, 0xFF9AD8F2, 0xFFB8E6F8),
    OCEAN("Deep ocean", 0xFF4A6690, 0xFF22385E, 0xFF2D4875),
    ORANGE("Sunset", 0xFFEB8A4C, 0xFFE97A3C, 0xFFF3925A),
    SAGE("Sage", 0xFFA9BBA0, 0xFFB8C9AE, 0xFFCAD8C1),
    ROSE("Rose", 0xFFE9B7C0, 0xFFF0C6CE, 0xFFF7D8DE),
    VIOLET("Violet", 0xFF9C8FC8, 0xFFB6A9E0, 0xFFC9BFEB);

    private final String label;
    public final int metal;
    public final int glass;
    public final int panel;

    Finish(String label, int metal, int glass, int panel) {
        this.label = label;
        this.metal = metal;
        this.glass = glass;
        this.panel = panel;
    }

    @Override
    public String displayName() {
        return label;
    }
}
