package com.myspazapos.pos.util;

import javax.swing.JComponent;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.text.JTextComponent;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Window;

/**
 * Reconciles the form editor's generated colours with the current palette.
 *
 * <p>Most screens were laid out in the NetBeans form editor, and their {@code initComponents()}
 * blocks hardcode colours - including the dark-green slabs of the old dark theme. Those blocks are
 * marked "do not modify" and are regenerated on the next save, so editing them is wasted work.
 *
 * <p>With a light palette the rules are narrow: any near-black block becomes a light surface, and
 * text that was painted white for a dark background becomes readable text. Genuine whites and dark
 * body text are already correct and are left alone.
 */
public final class ThemeSupport {

    private ThemeSupport() {
    }

    /** Reconciles every component in the given tree. Safe to call more than once. */
    public static void apply(Component root) {
        if (root == null) {
            return;
        }
        walk(root);
    }

    private static void walk(Component component) {
        if (component instanceof JComponent jComponent) {
            restyle(jComponent);
        }
        if (component instanceof Window window) {
            window.setBackground(Brand.BG);
        }
        if (component instanceof Container container) {
            for (Component child : container.getComponents()) {
                walk(child);
            }
        }
    }

    private static void restyle(JComponent component) {
        Color background = component.getBackground();

        // A block that was chosen for a near-black page reads as a heavy slab on off-white.
        if (Brand.isLegacyDarkSurface(background)) {
            component.setBackground(component instanceof JScrollPane || component instanceof JViewport
                    ? Brand.SURFACE_ALT : Brand.SURFACE);
        }

        // Text painted white to sit on that block is invisible once the block is light.
        Color foreground = component.getForeground();
        if (foreground != null && Brand.isLegacyWhite(foreground)) {
            component.setForeground(Brand.TEXT);
        }

        if (component instanceof JTextComponent text) {
            text.setCaretColor(Brand.PRIMARY);
            text.setSelectionColor(Brand.accent(0.25f));
            text.setSelectedTextColor(Brand.TEXT);
            if (Brand.isLegacyDarkSurface(text.getBackground())) {
                text.setBackground(Brand.SURFACE);
            }
            if (text.getForeground() != null && Brand.isLegacyWhite(text.getForeground())) {
                text.setForeground(Brand.TEXT);
            }
        }

        if (component instanceof JViewport viewport) {
            viewport.setBackground(Brand.SURFACE);
        }
    }
}
