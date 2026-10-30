package com.myspazapos.pos.util;

import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.RootPaneContainer;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.Window;

/**
 * Small, cheap motion helpers used when a screen appears.
 *
 * <p>Everything here is a reveal: the content is already laid out and painted, and a translucent
 * layer over the window fades away to show it. That is deliberate - Swing has no per-component
 * opacity, and animating a live component by repainting it at partial alpha produces visible
 * flashes. Fading a layer over a finished screen cannot break layout, cannot drop a frame, and
 * cannot leave a half-painted control behind.
 *
 * <p>Motion is cosmetic, so it can be turned off: run with {@code -Dspazahub.reduceMotion=true},
 * or set {@code SPAZAHUB_REDUCE_MOTION=1}. Nothing here is required for the app to work, and every
 * method fails silently rather than interrupt a cashier.
 */
public final class Animation {

    /** Total reveal duration. Short enough to feel instant on a till, long enough to read as motion. */
    private static final int REVEAL_MS = 260;
    private static final int FRAME_MS = 16;

    private Animation() {
    }

    public static boolean isReduceMotion() {
        String property = System.getProperty("spazahub.reduceMotion");
        if (property != null && Boolean.parseBoolean(property)) {
            return true;
        }
        String env = System.getenv("SPAZAHUB_REDUCE_MOTION");
        return env != null && (env.equals("1") || env.equalsIgnoreCase("true"));
    }

    /**
     * Reveals the window that holds this component.
     *
     * <p>Called after a screen has been added and validated, which is when the swap would otherwise
     * be a hard cut.
     */
    public static void reveal(Component component) {
        if (component == null) {
            return;
        }
        Component window = SwingUtilities.getWindowAncestor(component);
        if (window instanceof Window w) {
            reveal(w);
        }
    }

    /** Reveals the window: a fade from the brand background to the content. */
    public static void reveal(Window window) {
        if (window == null || isReduceMotion() || !window.isShowing()) {
            return;
        }
        try {
            fadeOverlay(window, Brand.BG);
        } catch (Exception ignored) {
            // Motion must never be the reason a screen fails to open.
        }
    }

    /**
     * Fades the window itself, where the platform supports translucent windows.
     *
     * @return true when the fade actually ran
     */
    public static boolean fadeIn(Window window) {
        if (window == null || isReduceMotion()) {
            return false;
        }
        try {
            GraphicsDevice device = window.getGraphicsConfiguration() == null
                    ? null : window.getGraphicsConfiguration().getDevice();
            if (device == null
                    || !device.isWindowTranslucencySupported(GraphicsDevice.WindowTranslucency.TRANSLUCENT)) {
                return false;
            }
            window.setOpacity(0f);
            long start = System.currentTimeMillis();
            Timer timer = new Timer(FRAME_MS, null);
            timer.addActionListener(e -> {
                float t = Math.min(1f, (System.currentTimeMillis() - start) / (float) REVEAL_MS);
                window.setOpacity(easeOutCubic(t));
                if (t >= 1f) {
                    timer.stop();
                }
            });
            timer.start();
            return true;
        } catch (Exception e) {
            // Some window managers refuse opacity outright; a plain window is a fine fallback.
            return false;
        }
    }

    /**
     * Draws a fading layer over the window's content.
     *
     * <p>The layer lives in the root pane's glass pane, so it sits above every child without
     * becoming one - no layout is recomputed and no component is added to a GroupLayout.
     */
    private static void fadeOverlay(Window window, Color color) {
        if (!(window instanceof RootPaneContainer container)) {
            return;
        }
        JRootPane root = container.getRootPane();
        if (root == null) {
            return;
        }
        // Do not stack a second reveal on top of one already running.
        Component current = root.getGlassPane();
        if (current instanceof FadeLayer && current.isVisible()) {
            return;
        }

        FadeLayer layer = new FadeLayer(color);
        root.setGlassPane(layer);
        layer.setVisible(true);

        long start = System.currentTimeMillis();
        Timer timer = new Timer(FRAME_MS, null);
        timer.addActionListener(e -> {
            float t = Math.min(1f, (System.currentTimeMillis() - start) / (float) REVEAL_MS);
            layer.setAlpha(1f - easeOutCubic(t));
            layer.repaint();
            if (t >= 1f) {
                timer.stop();
                layer.setVisible(false);
                // Restore an inert glass pane so clicks reach the content underneath.
                root.setGlassPane(new JPanel());
                root.getGlassPane().setVisible(false);
            }
        });
        timer.start();
    }

    /**
     * Fades a window out and then runs {@code onDone} on the event thread.
     *
     * <p>Used when a splash or dialog hands over to the real window. If the platform cannot fade a
     * window, or motion is disabled, the callback still runs - a cosmetic effect must never be able
     * to strand the application on a screen that never closes.
     */
    public static void fadeOut(Window window, Runnable onDone) {
        if (window == null) {
            runSafely(onDone);
            return;
        }
        if (isReduceMotion() || !supportsOpacity(window)) {
            runSafely(onDone);
            return;
        }
        try {
            long start = System.currentTimeMillis();
            Timer timer = new Timer(FRAME_MS, null);
            timer.addActionListener(e -> {
                float t = Math.min(1f, (System.currentTimeMillis() - start) / (float) REVEAL_MS);
                window.setOpacity(1f - easeOutCubic(t));
                if (t >= 1f) {
                    timer.stop();
                    runSafely(onDone);
                }
            });
            timer.start();
        } catch (Exception e) {
            runSafely(onDone);
        }
    }

    private static boolean supportsOpacity(Window window) {
        try {
            GraphicsDevice device = window.getGraphicsConfiguration() == null
                    ? null : window.getGraphicsConfiguration().getDevice();
            return device != null && device.isWindowTranslucencySupported(
                    GraphicsDevice.WindowTranslucency.TRANSLUCENT);
        } catch (Exception e) {
            return false;
        }
    }

    private static void runSafely(Runnable action) {
        if (action == null) {
            return;
        }
        if (SwingUtilities.isEventDispatchThread()) {
            action.run();
        } else {
            SwingUtilities.invokeLater(action);
        }
    }

    /** Decelerating curve: fast at the start, settling at the end. Reads as smoother than linear. */
    private static float easeOutCubic(float t) {
        float inverse = 1f - t;
        return 1f - inverse * inverse * inverse;
    }

    /** Translucent cover used for the reveal. Never takes input. */
    private static final class FadeLayer extends JPanel {
        private final Color color;
        private float alpha = 1f;

        FadeLayer(Color color) {
            this.color = color;
            setOpaque(false);
            setCursor(Cursor.getDefaultCursor());
        }

        void setAlpha(float alpha) {
            this.alpha = Math.max(0f, Math.min(1f, alpha));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setComposite(AlphaComposite.SrcOver.derive(alpha));
                g2.setColor(color);
                g2.fillRect(0, 0, getWidth(), getHeight());
            } finally {
                g2.dispose();
            }
        }
    }
}
