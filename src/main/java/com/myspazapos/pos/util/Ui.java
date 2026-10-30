package com.myspazapos.pos.util;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.RenderingHints;

/**
 * Small building blocks for the terminal's look: cards, pills, dividers and spacing.
 *
 * <p>The generated forms can only express flat rectangles, which is why the old screens read as a
 * grid of slabs. These helpers give every surface the same corner radius, border weight and inner
 * padding, which is what makes a Swing app look deliberate rather than assembled.
 */
public final class Ui {

    private Ui() {
    }

    /** Standard card padding: 18px inside, so text never touches a border. */
    public static EmptyBorder cardPadding() {
        return new EmptyBorder(18, 18, 18, 18);
    }

    public static EmptyBorder padding(int top, int left, int bottom, int right) {
        return new EmptyBorder(top, left, bottom, right);
    }

    /** A white card with a hairline border and generous padding. */
    public static RoundedCard card(LayoutManager layout) {
        RoundedCard card = new RoundedCard(Brand.SURFACE, Brand.RADIUS);
        if (layout != null) {
            card.setLayout(layout);
        }
        card.setBorder(cardPadding());
        return card;
    }

    /** A quieter panel for nested content: tinted, no border. */
    public static RoundedCard inset(LayoutManager layout) {
        RoundedCard card = new RoundedCard(Brand.SURFACE_ALT, Brand.RADIUS_SM);
        if (layout != null) {
            card.setLayout(layout);
        }
        card.setBorder(padding(12, 14, 12, 14));
        return card;
    }

    public static JLabel title(String text) {
        JLabel label = new JLabel(text);
        label.setFont(Brand.h1());
        label.setForeground(Brand.TEXT);
        return label;
    }

    public static JLabel label(String text) {
        JLabel label = new JLabel(text);
        label.setFont(Brand.body());
        label.setForeground(Brand.TEXT_MUTED);
        return label;
    }

    public static JLabel eyebrow(String text) {
        JLabel label = new JLabel(text.toUpperCase());
        label.setFont(Brand.smallMedium());
        label.setForeground(Brand.TEXT_FAINT);
        return label;
    }

    /** Draws the card: soft shadow, white fill, hairline border. */
    public static class RoundedCard extends JPanel {
        private final Color fill;
        private final int arc;
        private boolean shadow = true;
        private Color borderColor = Brand.BORDER;

        public RoundedCard(Color fill, int arc) {
            this.fill = fill;
            this.arc = arc;
            setOpaque(false);
        }

        public void setShadow(boolean shadow) {
            this.shadow = shadow;
        }

        public void setBorderColor(Color borderColor) {
            this.borderColor = borderColor;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth();
                int h = getHeight();
                int inset = shadow ? 3 : 0;

                if (shadow) {
                    // Layered translucent rounded rects: cheap, and needs no cached bitmap.
                    for (int i = inset; i >= 1; i--) {
                        g2.setColor(new Color(0x14, 0x20, 0x1a, 8 + (inset - i) * 3));
                        g2.fillRoundRect(i, i, w - i * 2, h - i * 2, arc + i, arc + i);
                    }
                }

                g2.setColor(fill);
                g2.fillRoundRect(inset, inset, w - inset * 2 - 1, h - inset * 2 - 1, arc, arc);

                if (borderColor != null) {
                    g2.setColor(borderColor);
                    g2.setStroke(new BasicStroke(1f));
                    g2.drawRoundRect(inset, inset, w - inset * 2 - 1, h - inset * 2 - 1, arc, arc);
                }
            } finally {
                g2.dispose();
            }
            super.paintComponent(g);
        }
    }

    /** A small rounded status chip, e.g. "3 pending sync" or "In stock". */
    public static class Pill extends JLabel {
        private Color fill;
        private final int arc = 999;

        public Pill(String text, Color fill, Color foreground) {
            super(text);
            this.fill = fill;
            setForeground(foreground);
            setFont(Brand.smallMedium());
            setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
            setOpaque(false);
        }

        public void setFill(Color fill) {
            this.fill = fill;
            repaint();
        }

        @Override
        public void setForeground(Color fg) {
            super.setForeground(fg);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(fill);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), arc, arc);
            } finally {
                g2.dispose();
            }
            super.paintComponent(g);
        }
    }

    /** A one-pixel horizontal rule that sits on the card surface without a hard black line. */
    public static JComponent divider() {
        JPanel line = new JPanel();
        line.setOpaque(false);
        line.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Brand.BORDER));
        line.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, 1));
        line.setPreferredSize(new java.awt.Dimension(1, 1));
        return line;
    }

    /** Applies the standard font to a tree, for form-editor components with baked-in fonts. */
    public static void useBodyFont(Component root) {
        if (root == null) {
            return;
        }
        if (root.getFont() != null && !Brand.FAMILY.equals(root.getFont().getFamily())) {
            root.setFont(Brand.body());
        }
        if (root instanceof java.awt.Container container) {
            for (Component child : container.getComponents()) {
                useBodyFont(child);
            }
        }
    }
}
