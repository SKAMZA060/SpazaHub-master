package com.myspazapos.pos.util;

import com.formdev.flatlaf.extras.FlatSVGIcon;

import javax.swing.Icon;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.net.URL;

/**
 * The product mark: the MySpazaPOS elephant.
 *
 * <p>The same file the web application serves at {@code /elephant.svg}, copied into the client so
 * the till, the dashboard and the marketing site all carry one logo. It is a vector, so it stays
 * sharp at every size used here - a 16px taskbar icon and a 96px splash mark.
 *
 * <p>Every method returns {@code null} rather than throwing when the asset is missing: a missing
 * image must never stop a shop from taking a sale.
 */
public final class AppIcon {

    private static final String SVG_PATH = "/images/elephant.svg";

    private AppIcon() {
    }

    /** A scalable icon for embedding in a Swing component. */
    public static Icon icon(int size) {
        URL url = AppIcon.class.getResource(SVG_PATH);
        if (url == null) {
            System.out.println("⚠️ " + SVG_PATH + " is missing; no logo will be shown.");
            return null;
        }
        try {
            return new FlatSVGIcon(url).derive(size, size);
        } catch (Exception e) {
            System.out.println("⚠️ Could not load " + SVG_PATH + ": " + e.getMessage());
            return null;
        }
    }

    /**
     * A raster copy for {@link java.awt.Window#setIconImage}, which cannot take a vector.
     *
     * <p>Rendered at the requested size with antialiasing rather than scaling the SVG's default
     * 64px output, so the taskbar and title bar icons stay crisp.
     */
    public static Image image(int size) {
        Icon source = icon(size);
        if (source == null) {
            return null;
        }
        try {
            BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2 = image.createGraphics();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                        RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                source.paintIcon(null, g2, 0, 0);
            } finally {
                g2.dispose();
            }
            return image;
        } catch (Exception e) {
            System.out.println("⚠️ Could not rasterise the logo: " + e.getMessage());
            return null;
        }
    }
}
