package com.myspazapos.pos.ui.widget;

import com.myspazapos.pos.util.Brand;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.JPanel;

public class PanelRound extends JPanel {

    private Color backgroundColor = Brand.SURFACE;
    private int borderRadius = 20;

    public PanelRound() {
        setOpaque(false);
    }

    public Color getBackgroundColor() {
        return backgroundColor;
    }

    public void setBackgroundColor(Color backgroundColor) {
        this.backgroundColor = backgroundColor;
        repaint();
    }

    public int getBorderRadius() {
        return borderRadius;
    }

    public void setBorderRadius(int borderRadius) {
        this.borderRadius = borderRadius;
        repaint();
    }

    // Override setBackground to work with NetBeans properties panel
    @Override
    public void setBackground(Color bg) {
        setBackgroundColor(bg);
    }

    // Override getBackground to return the custom background color
    @Override
    public Color getBackground() {
        return backgroundColor;
    }

    @Override
    protected void paintComponent(Graphics grphcs) {
        Graphics2D g2 = (Graphics2D) grphcs;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(backgroundColor);
        g2.fillRoundRect(0, 0, getWidth(), getHeight(), borderRadius, borderRadius);
        super.paintComponent(grphcs);
    }
}