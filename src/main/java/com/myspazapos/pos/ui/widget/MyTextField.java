package com.myspazapos.pos.ui.widget;

import com.myspazapos.pos.util.Brand;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import javax.swing.Icon;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;

public class MyTextField extends JTextField {

    private Icon prefixIcon;
    private Icon suffixIcon;
    private String hint = "";
    private Color hintColor = Brand.TEXT_FAINT;
    private Color backgroundColor = Brand.SURFACE;
    private Color borderColor = Brand.BORDER;
    private Color focusBorderColor = Brand.PRIMARY;
    private int borderRadius = 15; // Default border radius
    private int borderThickness = 1; // Default border thickness
    private boolean hasFocus = false;

    public MyTextField() {
        setBorder(new EmptyBorder(10, 10, 10, 10));
        setOpaque(false); // Make it transparent so our custom painting works
        setForeground(Brand.TEXT);
        setFont(new java.awt.Font("sansserif", 0, 13));
        setSelectionColor(Brand.accent(0.35f));
        
        // Add focus listener to track focus state
        addFocusListener(new FocusListener() {
            @Override
            public void focusGained(FocusEvent e) {
                hasFocus = true;
                repaint();
            }

            @Override
            public void focusLost(FocusEvent e) {
                hasFocus = false;
                repaint();
            }
        });
        
        // Listen for property changes to handle background color changes
        addPropertyChangeListener("background", evt -> {
            repaint();
        });
    }

    // Getters and setters for new properties
    public int getBorderRadius() {
        return borderRadius;
    }

    public void setBorderRadius(int borderRadius) {
        this.borderRadius = borderRadius;
        repaint();
    }

    public Color getBorderColor() {
        return borderColor;
    }

    public void setBorderColor(Color borderColor) {
        this.borderColor = borderColor;
        repaint();
    }

    public Color getFocusBorderColor() {
        return focusBorderColor;
    }

    public void setFocusBorderColor(Color focusBorderColor) {
        this.focusBorderColor = focusBorderColor;
        repaint();
    }

    public int getBorderThickness() {
        return borderThickness;
    }

    public void setBorderThickness(int borderThickness) {
        this.borderThickness = borderThickness;
        repaint();
    }

    public String getHint() {
        return hint;
    }

    public void setHint(String hint) {
        this.hint = hint;
        repaint();
    }

    public Icon getPrefixIcon() {
        return prefixIcon;
    }

    public void setPrefixIcon(Icon prefixIcon) {
        this.prefixIcon = prefixIcon;
        initBorder();
        repaint();
    }

    public Icon getSuffixIcon() {
        return suffixIcon;
    }

    public void setSuffixIcon(Icon suffixIcon) {
        this.suffixIcon = suffixIcon;
        initBorder();
        repaint();
    }

    public Color getHintColor() {
        return hintColor;
    }

    public void setHintColor(Color hintColor) {
        this.hintColor = hintColor;
        repaint();
    }

    public Color getBackgroundColor() {
        return backgroundColor;
    }

    public void setBackgroundColor(Color backgroundColor) {
        this.backgroundColor = backgroundColor;
        repaint();
    }

    @Override
    public void setBackground(Color bg) {
        backgroundColor = bg;
        repaint();
    }

    @Override
    public Color getBackground() {
        return backgroundColor;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        
        // Paint the background with rounded corners
        g2.setColor(backgroundColor);
        g2.fillRoundRect(borderThickness, borderThickness, 
                        getWidth() - (borderThickness * 2), 
                        getHeight() - (borderThickness * 2), 
                        borderRadius, borderRadius);
        
        // Paint border with rounded corners
        g2.setColor(hasFocus ? focusBorderColor : borderColor);
        g2.setStroke(new java.awt.BasicStroke(borderThickness));
        g2.drawRoundRect(borderThickness / 2, borderThickness / 2, 
                        getWidth() - borderThickness, 
                        getHeight() - borderThickness, 
                        borderRadius, borderRadius);
        
        g2.dispose();
        
        // Paint icons
        paintIcon(g);
        
        // Paint the component content with proper margins for icons
        Graphics2D g2d = (Graphics2D) g.create();
        try {
            // Set clipping area to avoid painting over icons
            int leftInset = 10;
            int rightInset = 10;
            
            if (prefixIcon != null) {
                leftInset = prefixIcon.getIconWidth() + 20;
            }
            if (suffixIcon != null) {
                rightInset = suffixIcon.getIconWidth() + 20;
            }
            
            g2d.clipRect(leftInset - 5, 0, getWidth() - leftInset - rightInset + 10, getHeight());
            super.paintComponent(g2d);
        } finally {
            g2d.dispose();
        }
    }

    @Override
    public void paint(Graphics g) {
        super.paint(g);
        if (getText().isEmpty() && !hint.isEmpty()) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            Insets ins = getInsets();
            FontMetrics fm = g2.getFontMetrics();
            
            // Adjust hint position based on prefix icon
            int x = ins.left;
            if (prefixIcon != null) {
                x = prefixIcon.getIconWidth() + 15;
            }
            
            g2.setColor(hintColor);
            g2.drawString(hint, x, getHeight() / 2 + fm.getAscent() / 2 - 2);
            g2.dispose();
        }
    }

    private void paintIcon(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        
        // Paint prefix icon
        if (prefixIcon != null) {
            int y = (getHeight() - prefixIcon.getIconHeight()) / 2;
            prefixIcon.paintIcon(this, g2, 10, y);
        }
        
        // Paint suffix icon
        if (suffixIcon != null) {
            int y = (getHeight() - suffixIcon.getIconHeight()) / 2;
            int x = getWidth() - suffixIcon.getIconWidth() - 10;
            prefixIcon.paintIcon(this, g2, x, y);
        }
        
        g2.dispose();
    }

    private void initBorder() {
        int left = 10;
        int right = 10;
        
        if (prefixIcon != null) {
            left = prefixIcon.getIconWidth() + 20;
        }
        if (suffixIcon != null) {
            right = suffixIcon.getIconWidth() + 20;
        }
        setBorder(new EmptyBorder(10, left, 10, right));
    }

    @Override
    public Dimension getPreferredSize() {
        Dimension dim = super.getPreferredSize();
        if (prefixIcon != null) {
            dim.width += prefixIcon.getIconWidth() + 10;
        }
        if (suffixIcon != null) {
            dim.width += suffixIcon.getIconWidth() + 10;
        }
        return dim;
    }

    @Override
    public Dimension getMinimumSize() {
        Dimension dim = super.getMinimumSize();
        if (prefixIcon != null) {
            dim.width += prefixIcon.getIconWidth() + 10;
        }
        if (suffixIcon != null) {
            dim.width += suffixIcon.getIconWidth() + 10;
        }
        return dim;
    }

    // Ensure proper UI updates when look and feel changes
    @Override
    public void updateUI() {
        super.updateUI();
        setOpaque(false);
        initBorder();
    }
}