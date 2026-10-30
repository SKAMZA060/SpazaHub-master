/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.myspazapos.pos.ui.widget;

/**
 *
 * @author Kamogelo
 */
import javax.swing.*;
import java.awt.*;

public class DotLabel extends JLabel {
    private Color dotColor;
    private int dotSize;
    private String labelText;

    public DotLabel() {
        this("Status", Color.RED, 10);
    }

    public DotLabel(String text, Color color, int size) {
        this.labelText = text;
        this.dotColor = color;
        this.dotSize = size;
        setHorizontalAlignment(SwingConstants.LEFT);
        setVerticalAlignment(SwingConstants.CENTER);
        updateDisplay();
    }

    private void updateDisplay() {
        setIcon(new DotIcon(dotColor, dotSize));
        setText(" " + labelText); // Space between dot and text
        setIconTextGap(5); // Additional gap between icon and text
    }

    // Getters and Setters
    public Color getDotColor() {
        return dotColor;
    }

    public void setDotColor(Color dotColor) {
        this.dotColor = dotColor;
        updateDisplay();
    }

    public int getDotSize() {
        return dotSize;
    }

    public void setDotSize(int dotSize) {
        this.dotSize = dotSize;
        updateDisplay();
    }

    public String getLabelText() {
        return labelText;
    }

    public void setLabelText(String labelText) {
        this.labelText = labelText;
        updateDisplay();
    }

    // Custom Icon class for the dot
    private class DotIcon implements Icon {
        private final Color color;
        private final int size;

        public DotIcon(Color color, int size) {
            this.color = color;
            this.size = size;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2d = (Graphics2D) g.create();
            g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2d.setColor(color);
            g2d.fillOval(x, y + (getIconHeight() - size) / 2, size, size);
            g2d.dispose();
        }

        @Override
        public int getIconWidth() {
            return size + 2; // Extra space for padding
        }

        @Override
        public int getIconHeight() {
            return size;
        }
    }
}