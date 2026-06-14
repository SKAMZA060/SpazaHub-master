/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package Swing;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import javax.swing.JProgressBar;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicProgressBarUI;

/**
 * A sleek, modern custom JProgressBar with smooth anti-aliased corners, 
 * designed to complement dark UI layouts.
 * * @author kamogelo-sekati
 */
public class CustomerBar extends JProgressBar {

    // Modern color palette constants
    private static final Color BACKGROUND_COLOR = new Color(25, 30, 28); // Slightly lighter than [10, 15, 12] for definition
    private static final Color ACCENT_COLOR = new Color(52, 152, 219);     // Modern electric blue fill
    private static final Color ACCENT_COLOR_GRAD = new Color(46, 204, 113); // Soft mint for a premium subtle gradient
    private static final Color TEXT_COLOR = new Color(240, 240, 240);       // Clean off-white text

    public CustomerBar() {
        setOpaque(false); // Allows us to draw custom rounded shapes
        setBorder(new EmptyBorder(5, 5, 5, 5)); // Clean internal padding
        setBackground(BACKGROUND_COLOR);
        setForeground(ACCENT_COLOR);
        setFont(new Font("Segoe UI", Font.BOLD, 11)); // Crisp modern font typography
        setUI(new ModernProgressBarUI());
    }

    /**
     * Inner UI Class to handle specialized geometric vector drawing
     */
    private class ModernProgressBarUI extends BasicProgressBarUI {

        protected void paintBackground(Graphics g, javax.swing.JComponent c) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int width = c.getWidth();
            int height = c.getHeight();
            
            // Draw track with a highly modern capsule/pill radius shape
            g2.setColor(c.getBackground());
            g2.fill(new RoundRectangle2D.Float(0, 0, width, height, height, height));
            g2.dispose();
        }

        @Override
        protected void paintDeterminate(Graphics g, javax.swing.JComponent c) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            Insets b = progressBar.getInsets(); // Area reserved for borders
            int barRectWidth = progressBar.getWidth() - (b.right + b.left);
            int barRectHeight = progressBar.getHeight() - (b.top + b.bottom);

            if (barRectWidth <= 0 || barRectHeight <= 0) {
                return;
            }

            // Calculate current width based on value bounds
            int amountFull = getAmountFull(b, barRectWidth, barRectHeight);

            if (amountFull > 0) {
                // Creates a high-end subtle horizontal color shift inside the bar
                java.awt.GradientPaint gradient = new java.awt.GradientPaint(
                        b.left, b.top, ACCENT_COLOR, 
                        amountFull, b.top, ACCENT_COLOR_GRAD
                );
                g2.setPaint(gradient);
                
                // Draw the actual progress fill dynamically keeping rounded cap edges
                g2.fill(new RoundRectangle2D.Float(b.left, b.top, amountFull, barRectHeight, barRectHeight, barRectHeight));
            }

            // Deal with percentage text strings safely if user calls setStringPainted(true)
            if (progressBar.isStringPainted()) {
                paintString(g2, b.left, b.top, barRectWidth, barRectHeight, amountFull, b);
            }

            g2.dispose();
        }

        @Override
        protected void paintIndeterminate(Graphics g, javax.swing.JComponent c) {
            // Inherits structure for basic loading loops but guarantees proper clean color fills
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            
            // Draw sleek underlying track
            g2.setColor(c.getBackground());
            g2.fill(new RoundRectangle2D.Float(0, 0, c.getWidth(), c.getHeight(), c.getHeight(), c.getHeight()));
            g2.dispose();
            
            // Leverage default animation looping while applying our custom rendering logic
            super.paintIndeterminate(g, c);
        }

        protected void paintString(Graphics g, int x, int y, int width, int height, int amountFull, Insets b) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setFont(progressBar.getFont());

            String progressString = progressBar.getString();
            FontMetrics fontMetrics = g2.getFontMetrics();
            int stringWidth = fontMetrics.stringWidth(progressString);
            int stringHeight = fontMetrics.getAscent();

            // Center calculations
            int textX = x + (width - stringWidth) / 2;
            int textY = y + (height + stringHeight) / 2 - 2;

            g2.setColor(TEXT_COLOR);
            g2.drawString(progressString, textX, textY);
            g2.dispose();
        }
    }
}