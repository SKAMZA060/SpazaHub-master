package com.myspazapos.pos.util;

import java.awt.Color;
import java.awt.Font;

/**
 * Design tokens for the MySpazaPOS terminal.
 *
 * <p>Light-first on purpose: a till is used under bright shop lighting and glanced at from a
 * distance, and the earlier dark forest background made every label compete with it. Surfaces are
 * near-white, one green carries the brand, and colour is reserved for meaning (stock, warnings,
 * failures) rather than decoration.
 *
 * <p>Everything visual reads from here, so the palette can change in one place.
 */
public final class Brand {

    private Brand() {
    }

    // ---- surfaces ----------------------------------------------------------
    /** App background: a barely-tinted off-white, not pure white, so cards read as raised. */
    public static final Color BG = new Color(0xf4, 0xf6, 0xf3);
    /** Cards and panels. */
    public static final Color SURFACE = Color.WHITE;
    /** Inset areas: search fields, table headers, pressed states. */
    public static final Color SURFACE_ALT = new Color(0xee, 0xf2, 0xed);
    /** Deeper inset. */
    public static final Color SURFACE_SUNK = new Color(0xe7, 0xed, 0xe5);

    // Legacy aliases so older paint code keeps compiling against the light palette.
    public static final Color BG2 = SURFACE;
    public static final Color BG3 = SURFACE_ALT;

    // ---- lines -------------------------------------------------------------
    public static final Color BORDER = new Color(0xe3, 0xe8, 0xe0);
    public static final Color BORDER_STRONG = new Color(0xcf, 0xd7, 0xcb);
    public static final Color BORDER_ACCENT = new Color(0x17, 0x86, 0x4f);

    // ---- brand -------------------------------------------------------------
    /** The single accent. Deep enough to pass contrast on white at small sizes. */
    public static final Color PRIMARY = new Color(0x17, 0x86, 0x4f);
    public static final Color PRIMARY_HOVER = new Color(0x12, 0x70, 0x3f);
    public static final Color PRIMARY_DIM = new Color(0x17, 0x86, 0x4f, 30);
    /** Brand highlight from the marketing site; used as a chip fill, never as body colour. */
    public static final Color LIME = new Color(0xb7, 0xff, 0x64);
    public static final Color ON_PRIMARY = Color.WHITE;
    public static final Color ON_ACCENT = new Color(0x08, 0x0e, 0x0a);

    // ---- text --------------------------------------------------------------
    public static final Color TEXT = new Color(0x14, 0x20, 0x1a);
    public static final Color TEXT_MUTED = new Color(0x64, 0x74, 0x6b);
    public static final Color TEXT_FAINT = new Color(0x97, 0xa5, 0x9c);

    // ---- semantic ----------------------------------------------------------
    public static final Color SUCCESS = new Color(0x16, 0xa3, 0x4a);
    public static final Color SUCCESS_DIM = new Color(0x16, 0xa3, 0x4a, 28);
    public static final Color WARNING = new Color(0xb4, 0x53, 0x09);
    public static final Color WARNING_DIM = new Color(0xd9, 0x77, 0x06, 28);
    public static final Color DANGER = new Color(0xdc, 0x26, 0x26);
    public static final Color DANGER_DIM = new Color(0xdc, 0x26, 0x26, 26);
    public static final Color AMBER = WARNING;
    public static final Color AMBER_DIM = WARNING_DIM;
    public static final Color RED = DANGER;
    public static final Color RED_DIM = DANGER_DIM;

    // ---- metrics -----------------------------------------------------------
    public static final int RADIUS = 16;
    public static final int RADIUS_SM = 10;
    public static final int GAP = 16;
    public static final int GAP_SM = 8;

    // ---- typography --------------------------------------------------------
    /**
     * Roboto, which ships with the client (flatlaf-fonts-roboto). The form editor's default
     * "Liberation Sans"/"Nimbus Sans" is the main reason the terminal looked unfinished.
     */
    public static final String FAMILY = "Roboto";

    public static Font font(int style, int size) {
        return new Font(FAMILY, style, size);
    }

    /** Section and screen titles. */
    public static Font display() {
        return font(Font.BOLD, 22);
    }

    public static Font h1() {
        return font(Font.BOLD, 17);
    }

    public static Font h2() {
        return font(Font.BOLD, 14);
    }

    public static Font body() {
        return font(Font.PLAIN, 13);
    }

    public static Font bodyMedium() {
        return font(Font.BOLD, 13);
    }

    public static Font small() {
        return font(Font.PLAIN, 11);
    }

    public static Font smallMedium() {
        return font(Font.BOLD, 11);
    }

    /** Totals: the numbers a cashier reads from a step back. */
    public static Font money(int size) {
        return font(Font.BOLD, size);
    }

    /** The accent at the given opacity, for focus rings and tinted fills. */
    public static Color accent(float alpha) {
        return shade(PRIMARY, alpha);
    }

    public static Color shade(Color base, float alpha) {
        return new Color(base.getRed(), base.getGreen(), base.getBlue(),
                Math.max(0, Math.min(255, Math.round(alpha * 255))));
    }

    /** A colour mixed toward white, for hover fills. */
    public static Color tint(Color base, float amount) {
        int r = Math.round(base.getRed() + (255 - base.getRed()) * amount);
        int g = Math.round(base.getGreen() + (255 - base.getGreen()) * amount);
        int b = Math.round(base.getBlue() + (255 - base.getBlue()) * amount);
        return new Color(r, g, b);
    }

    // ---- legacy detection used by ThemeSupport ----------------------------

    /** True for the whites and near-whites the generated forms were laid out with. */
    public static boolean isLegacyWhite(Color color) {
        return color != null && color.getRed() > 232 && color.getGreen() > 232 && color.getBlue() > 232;
    }

    /**
     * True for the dark green or charcoal blocks the old dark theme painted.
     *
     * <p>On a light screen these are the ones that must become light: they were chosen to sit on a
     * near-black background and read as heavy slabs against off-white.
     */
    public static boolean isLegacyDarkSurface(Color color) {
        if (color == null || color.getAlpha() < 255) {
            return false;
        }
        double luminance = (0.299 * color.getRed() + 0.587 * color.getGreen() + 0.114 * color.getBlue()) / 255.0;
        return luminance < 0.35;
    }

    /** True for very dark foregrounds - correct on a light surface, so left alone. */
    public static boolean isLegacyDarkText(Color color) {
        if (color == null) {
            return false;
        }
        double luminance = (0.299 * color.getRed() + 0.587 * color.getGreen() + 0.114 * color.getBlue()) / 255.0;
        return luminance < 0.30;
    }
}
