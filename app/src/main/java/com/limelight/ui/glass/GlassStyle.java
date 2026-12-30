package com.limelight.ui.glass;

/** How thick and how dark a piece of glass is. */
public enum GlassStyle {
    /** Large surfaces with text on them. */
    PANEL(26, 10, 7, 0.50f, 1.35f, 0x0B0910),
    /** Cards and rows. */
    CARD(16, 7, 5, 0.42f, 1.5f, 0x100C16),
    /** Bars and buttons that float above other things. */
    BAR(20, 16, 4, 0.34f, 1.5f, 0x0D0A12),
    /** The selected or most important thing. */
    ACCENT(16, 9, 5, 0.62f, 1.6f, 0xB3183A),
    /** The menu over a running game, which can be bright and busy. */
    MENU_PANEL(26, 10, 7, 0.66f, 1.3f, 0x0B0910),
    MENU_ITEM(16, 7, 5, 0.66f, 1.4f, 0x1A1422);

    final float bezelDp, depthDp, blurDp, tint, saturation;
    final float red, green, blue;
    final int color;

    GlassStyle(float bezelDp, float depthDp, float blurDp, float tint, float saturation, int color) {
        this.bezelDp = bezelDp;
        this.depthDp = depthDp;
        this.blurDp = blurDp;
        this.tint = tint;
        this.saturation = saturation;
        this.color = color;
        red = ((color >> 16) & 0xFF) / 255f;
        green = ((color >> 8) & 0xFF) / 255f;
        blue = (color & 0xFF) / 255f;
    }
}
