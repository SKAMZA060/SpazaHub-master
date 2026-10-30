package com.myspazapos.pos.ui.widget;

import com.myspazapos.pos.util.Brand;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JPasswordField;
import javax.swing.border.EmptyBorder;

public class MyPasswordField extends JPasswordField {

    private Icon prefixIcon;
    private Icon suffixIcon;
    private Icon showPasswordIcon;
    private Icon hidePasswordIcon;
    private String hint = "";
    private Color hintColor = Brand.TEXT_FAINT;
    private Color backgroundColor = Brand.SURFACE;
    private boolean passwordVisible = false;
    private boolean isOverSuffixIcon = false;

    public MyPasswordField() {
        setBorder(new EmptyBorder(10, 10, 10, 10));
        setOpaque(false);
        setForeground(Color.decode("#7A8C8D"));
        setFont(new java.awt.Font("sansserif", 0, 13));
        setSelectionColor(Brand.accent(0.35f));
        
        // Create default show/hide icons
        showPasswordIcon = createDefaultShowIcon();
        hidePasswordIcon = createDefaultHideIcon();
        suffixIcon = showPasswordIcon;
        
        initBorder();
        
        // Add mouse listener for clickable suffix icon
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (isSuffixIconClicked(e.getPoint())) {
                    togglePasswordVisibility();
                }
            }
            
            @Override
            public void mouseExited(MouseEvent e) {
                if (isOverSuffixIcon) {
                    isOverSuffixIcon = false;
                    setCursor(Cursor.getDefaultCursor());
                }
            }
        });
        
        // Add mouse motion listener to detect hovering over suffix icon
        addMouseMotionListener(new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                boolean currentlyOverSuffix = isSuffixIconClicked(e.getPoint());
                
                if (currentlyOverSuffix && !isOverSuffixIcon) {
                    isOverSuffixIcon = true;
                    setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                } else if (!currentlyOverSuffix && isOverSuffixIcon) {
                    isOverSuffixIcon = false;
                    setCursor(Cursor.getDefaultCursor());
                }
            }
        });
        
        addPropertyChangeListener("background", evt -> repaint());
    }

    private Icon createDefaultShowIcon() {
        return new Icon() {
            @Override
            public void paintIcon(java.awt.Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Color.GRAY);
                g2.fillOval(x, y, 16, 16);
                g2.setColor(Brand.TEXT);
                g2.fillOval(x + 4, y + 4, 8, 8);
                g2.dispose();
            }

            @Override
            public int getIconWidth() { return 16; }

            @Override
            public int getIconHeight() { return 16; }
        };
    }

    private Icon createDefaultHideIcon() {
        return new Icon() {
            @Override
            public void paintIcon(java.awt.Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Color.GRAY);
                g2.fillOval(x, y, 16, 16);
                g2.setColor(Brand.TEXT);
                g2.fillOval(x + 4, y + 4, 8, 8);
                g2.setColor(Color.RED);
                g2.drawLine(x, y, x + 16, y + 16);
                g2.dispose();
            }

            @Override
            public int getIconWidth() { return 16; }

            @Override
            public int getIconHeight() { return 16; }
        };
    }

    private boolean isSuffixIconClicked(Point point) {
        if (suffixIcon != null) {
            int iconX = getWidth() - suffixIcon.getIconWidth() - 10;
            int iconY = (getHeight() - suffixIcon.getIconHeight()) / 2;
            
            return point.x >= iconX && 
                   point.x <= iconX + suffixIcon.getIconWidth() &&
                   point.y >= iconY && 
                   point.y <= iconY + suffixIcon.getIconHeight();
        }
        return false;
    }

    public void setShowPasswordIcon(Icon icon) {
        this.showPasswordIcon = icon;
        if (!passwordVisible) {
            suffixIcon = showPasswordIcon;
            repaint();
        }
    }

    public void setHidePasswordIcon(Icon icon) {
        this.hidePasswordIcon = icon;
        if (passwordVisible) {
            suffixIcon = hidePasswordIcon;
            repaint();
        }
    }

    // Convenience methods for setting icons from String paths
    public void setShowPasswordIcon(String imagePath) {
        setShowPasswordIcon(new ImageIcon(imagePath));
    }

    public void setHidePasswordIcon(String imagePath) {
        setHidePasswordIcon(new ImageIcon(imagePath));
    }

    public void setShowPasswordIconFromResource(String resourcePath) {
        setShowPasswordIcon(new ImageIcon(getClass().getResource(resourcePath)));
    }

    public void setHidePasswordIconFromResource(String resourcePath) {
        setHidePasswordIcon(new ImageIcon(getClass().getResource(resourcePath)));
    }

    private void togglePasswordVisibility() {
        passwordVisible = !passwordVisible;
        
        if (passwordVisible) {
            setEchoChar((char) 0); // Show password
            suffixIcon = hidePasswordIcon;
        } else {
            setEchoChar('•'); // Hide password
            suffixIcon = showPasswordIcon;
        }
        
        initBorder();
        repaint();
        requestFocus();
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
        if (!(suffixIcon == showPasswordIcon || suffixIcon == hidePasswordIcon)) {
            this.showPasswordIcon = suffixIcon;
            this.hidePasswordIcon = suffixIcon;
        }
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

    public boolean isPasswordVisible() {
        return passwordVisible;
    }

    public void setPasswordVisible(boolean visible) {
        if (this.passwordVisible != visible) {
            togglePasswordVisibility();
        }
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
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        
        g2.setColor(backgroundColor);
        g2.fillRoundRect(0, 0, getWidth(), getHeight(), 5, 5);
        
        paintIcon(g);
        
        Graphics2D g2d = (Graphics2D) g.create();
        try {
            int leftInset = 10;
            int rightInset = 10;
            
            if (prefixIcon != null) leftInset = prefixIcon.getIconWidth() + 20;
            if (suffixIcon != null) rightInset = suffixIcon.getIconWidth() + 20;
            
            g2d.clipRect(leftInset - 5, 0, getWidth() - leftInset - rightInset + 10, getHeight());
            super.paintComponent(g2d);
        } finally {
            g2d.dispose();
        }
    }

    @Override
    public void paint(Graphics g) {
        super.paint(g);
        if (getPassword().length == 0 && !hint.isEmpty()) {
            int h = getHeight();
            ((Graphics2D) g).setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            
            int x = 10;
            if (prefixIcon != null) x = prefixIcon.getIconWidth() + 15;
            
            FontMetrics fm = g.getFontMetrics();
            g.setColor(hintColor);
            g.drawString(hint, x, h / 2 + fm.getAscent() / 2 - 2);
        }
    }

    private void paintIcon(Graphics g) {
        Graphics2D g2 = (Graphics2D) g;
        
        if (prefixIcon != null) {
            int y = (getHeight() - prefixIcon.getIconHeight()) / 2;
            prefixIcon.paintIcon(this, g2, 10, y);
        }
        
        if (suffixIcon != null) {
            int y = (getHeight() - suffixIcon.getIconHeight()) / 2;
            int x = getWidth() - suffixIcon.getIconWidth() - 10;
            suffixIcon.paintIcon(this, g2, x, y);
        }
    }

    private void initBorder() {
        int left = 10;
        int right = 10;
        
        if (prefixIcon != null) left = prefixIcon.getIconWidth() + 20;
        if (suffixIcon != null) right = suffixIcon.getIconWidth() + 20;
        
        setBorder(new EmptyBorder(10, left, 10, right));
    }

    @Override
    public Dimension getPreferredSize() {
        Dimension dim = super.getPreferredSize();
        if (prefixIcon != null) dim.width += prefixIcon.getIconWidth() + 10;
        if (suffixIcon != null) dim.width += suffixIcon.getIconWidth() + 10;
        return dim;
    }

    @Override
    public Dimension getMinimumSize() {
        Dimension dim = super.getMinimumSize();
        if (prefixIcon != null) dim.width += prefixIcon.getIconWidth() + 10;
        if (suffixIcon != null) dim.width += suffixIcon.getIconWidth() + 10;
        return dim;
    }

    @Override
    public void updateUI() {
        super.updateUI();
        setOpaque(false);
        setEchoChar('•');
        initBorder();
    }
}