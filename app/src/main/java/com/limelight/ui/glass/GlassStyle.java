package com.limelight.ui.glass;

/** How thick and how dark a piece of glass is. */
public enum GlassStyle {
    /** Large surfaces with text on them. */
    PANEL(26, 10, 7, 0.66f, 1.2f, 0x040405),
    /** Cards and rows. */
    CARD(16, 7, 5, 0.46f, 1.2f, 0x08080A),
    /** Bars and buttons that float above other things. */
    BAR(20, 16, 4, 0.38f, 1.2f, 0x060607),
    /** The selected or most important thing: polished chrome. Text on it is black. */
    ACCENT(16, 9, 5, 0.82f, 1.1f, 0xDDE2EA),
    /** The menu over a running game, which can be bright and busy. */
    MENU_PANEL(26, 10, 7, 0.70f, 1.2f, 0x040405),
    MENU_ITEM(16, 7, 5, 0.66f, 1.2f, 0x111114);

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
