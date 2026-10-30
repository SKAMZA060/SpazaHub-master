package com.myspazapos.pos.ui.component;

import com.myspazapos.pos.util.Animation;
import com.myspazapos.pos.util.Brand;

import javax.swing.JComponent;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;

/**
 * The illustration on the activation screen: a phone showing the app with a licence key on it.
 *
 * <p>It exists to fill what was otherwise a blank half of the screen with something that says what
 * the product is. Motion is a slow vertical drift plus a floating key, which reads as "alive"
 * without pulling attention away from the field the shopkeeper has to fill in.
 *
 * <p>All drawing is vector and antialiased, so it stays sharp at any window size, and the timer
 * stops when the component is off screen. With reduce-motion enabled it paints a single still
 * frame - nothing here is required for the screen to work.
 */
public class LicenseIllustration extends JComponent {

    /** One full drift cycle. Slow enough to be calm, fast enough to read as movement. */
    private static final double CYCLE_SECONDS = 7.0;
    private static final int FRAME_MS = 33;

    private static final int PHONE_W = 152;
    private static final int PHONE_H = 290;

    private Timer timer;

    public LicenseIllustration() {
        setOpaque(false);
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(320, 340);
    }

    /** Without this a space-allocating layout can shrink the art to nothing. */
    @Override
    public Dimension getMinimumSize() {
        return new Dimension(180, 200);
    }

    @Override
    public void addNotify() {
        super.addNotify();
        if (Animation.isReduceMotion()) {
            return;
        }
        timer = new Timer(FRAME_MS, e -> repaint());
        timer.start();
    }

    @Override
    public void removeNotify() {
        super.removeNotify();
        if (timer != null) {
            timer.stop();
            timer = null;
        }
    }

    /** Phase in radians; frozen at zero when motion is disabled. */
    private double phase() {
        if (Animation.isReduceMotion()) {
            return 0;
        }
        return (System.nanoTime() / 1_000_000_000.0) * 2 * Math.PI / CYCLE_SECONDS;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            if (getWidth() < 60 || getHeight() < 60) {
                return;
            }

            double phase = phase();
            int drift = (int) Math.round(Math.sin(phase) * 7);

            int cx = getWidth() / 2;
            int cy = getHeight() / 2;

            drawAmbient(g2, cx, cy, phase);
            drawPhone(g2, cx - PHONE_W / 2, cy - PHONE_H / 2 + drift);
            drawKeyBadge(g2, cx + PHONE_W / 2 - 6, cy - PHONE_H / 2 + 34 + drift,
                    (int) Math.round(Math.sin(phase + Math.PI) * 5));
            drawVerifiedBadge(g2, cx - PHONE_W / 2 + 4, cy + 34 + drift,
                    (int) Math.round(Math.cos(phase) * 4));
        } finally {
            g2.dispose();
        }
    }

    /** Two soft concentric rings, breathing slowly, to give the phone something to sit in. */
    private void drawAmbient(Graphics2D g2, int cx, int cy, double phase) {
        double breath = 1 + Math.sin(phase) * 0.02;
        g2.setStroke(new BasicStroke(1f));

        for (int i = 0; i < 2; i++) {
            int radius = (int) ((118 + i * 34) * breath);
            g2.setColor(new Color(0x17, 0x86, 0x4f, i == 0 ? 26 : 14));
            g2.drawOval(cx - radius, cy - radius / 2, radius * 2, radius);
        }
    }

    private void drawPhone(Graphics2D g2, int x, int y) {
        int arc = 30;

        // Soft drop shadow, layered rather than blurred so no image buffer is needed.
        for (int i = 6; i >= 1; i--) {
            g2.setColor(new Color(0x14, 0x20, 0x1a, 6 + (6 - i) * 3));
            g2.fill(new RoundRectangle2D.Float(x - i / 2, y + i, PHONE_W + i, PHONE_H + i, arc, arc));
        }

        // Body
        g2.setColor(new Color(0x14, 0x20, 0x1a));
        g2.fill(new RoundRectangle2D.Float(x, y, PHONE_W, PHONE_H, arc, arc));

        // Screen
        int inset = 7;
        int sx = x + inset;
        int sy = y + inset;
        int sw = PHONE_W - inset * 2;
        int sh = PHONE_H - inset * 2;
        g2.setColor(Brand.SURFACE);
        g2.fill(new RoundRectangle2D.Float(sx, sy, sw, sh, arc - 10, arc - 10));

        // Notch
        int notchW = 46;
        g2.setColor(new Color(0x14, 0x20, 0x1a));
        g2.fill(new RoundRectangle2D.Float(sx + (sw - notchW) / 2, sy + 6, notchW, 10, 10, 10));

        drawScreenContent(g2, sx, sy, sw, sh);
    }

    /** A miniature of the real app: a header, the licence card, and a couple of list rows. */
    private void drawScreenContent(Graphics2D g2, int sx, int sy, int sw, int sh) {
        int pad = 12;
        int left = sx + pad;
        int width = sw - pad * 2;
        int y = sy + 26;

        // Header: brand dot + two muted bars, like the real terminal header.
        g2.setColor(Brand.PRIMARY);
        g2.fillOval(left, y, 12, 12);
        g2.setColor(Brand.SURFACE_SUNK);
        g2.fillRoundRect(left + 18, y + 1, width - 46, 4, 4, 4);
        g2.fillRoundRect(left + 18, y + 8, width - 70, 4, 4, 4);

        // The licence card: white, green hairline, key dots and a verified tick.
        y += 30;
        int cardH = 62;
        g2.setColor(Brand.SURFACE);
        g2.fill(new RoundRectangle2D.Float(left, y, width, cardH, 12, 12));
        g2.setColor(new Color(0x17, 0x86, 0x4f, 70));
        g2.setStroke(new BasicStroke(1.2f));
        g2.draw(new RoundRectangle2D.Float(left + 0.5f, y + 0.5f, width - 1, cardH - 1, 12, 12));

        g2.setColor(Brand.TEXT_FAINT);
        g2.setFont(Brand.smallMedium());
        g2.drawString("LICENCE KEY", left + 12, y + 19);

        // Masked key: five rounded dashes read as a secret at this size.
        int dotY = y + 32;
        int dotW = 14;
        int dotGap = 5;
        for (int i = 0; i < 5; i++) {
            g2.setColor(i < 4 ? Brand.TEXT : Brand.SURFACE_SUNK);
            g2.fillRoundRect(left + 12 + i * (dotW + dotGap), dotY, dotW, 5, 5, 5);
        }

        // Verified tick, bottom right of the card.
        int tickR = 9;
        int tx = left + width - 22;
        int ty = y + cardH - 20;
        g2.setColor(Brand.SUCCESS);
        g2.fillOval(tx, ty, tickR * 2, tickR * 2);
        g2.setColor(Color.WHITE);
        g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.drawLine(tx + 5, ty + 9, tx + 8, ty + 12);
        g2.drawLine(tx + 8, ty + 12, tx + 13, ty + 6);

        // List rows, suggesting the product catalogue behind the key.
        y += cardH + 14;
        for (int i = 0; i < 3 && y + 16 < sy + sh - 10; i++) {
            g2.setColor(Brand.SURFACE_ALT);
            g2.fillRoundRect(left, y, width, 16, 8, 8);
            g2.setColor(Brand.SURFACE_SUNK);
            g2.fillRoundRect(left + 6, y + 6, 5, 5, 5, 5);
            g2.fillRoundRect(left + 16, y + 6, width / 2, 4, 4, 4);
            y += 22;
        }
    }

    /** A key that floats beside the phone, with a small shadow disc under it. */
    private void drawKeyBadge(Graphics2D g2, int x, int y, int offsetY) {
        int size = 44;
        int bx = x - size / 2;
        int by = y + offsetY;

        g2.setColor(new Color(0x14, 0x20, 0x1a, 24));
        g2.fillOval(bx + 2, by + 4, size, size);

        g2.setColor(Brand.PRIMARY);
        g2.fillOval(bx, by, size, size);

        // Key: ring, shaft, two teeth - drawn vector so it stays crisp.
        g2.setColor(Color.WHITE);
        g2.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        int kx = bx + 13;
        int ky = by + 13;
        g2.drawOval(kx, ky, 11, 11);
        g2.drawLine(kx + 10, ky + 10, kx + 19, ky + 19);
        g2.drawLine(kx + 15, ky + 15, kx + 12, ky + 18);
        g2.drawLine(kx + 18, ky + 18, kx + 15, ky + 21);
    }

    /** A green tick disc on the other side, drifting out of phase with the key. */
    private void drawVerifiedBadge(Graphics2D g2, int x, int y, int offsetY) {
        int size = 34;
        int bx = x - size / 2;
        int by = y + offsetY;

        g2.setColor(new Color(0x14, 0x20, 0x1a, 20));
        g2.fillOval(bx + 1, by + 3, size, size);

        g2.setColor(Brand.SUCCESS);
        g2.fillOval(bx, by, size, size);

        g2.setColor(Color.WHITE);
        g2.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.drawLine(bx + 10, by + 17, bx + 15, by + 22);
        g2.drawLine(bx + 15, by + 22, bx + 24, by + 12);
    }
}
