package com.myspazapos.pos.ui.widget;

import com.myspazapos.pos.util.Brand;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import javax.swing.JButton;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import org.jdesktop.animation.timing.Animator;
import org.jdesktop.animation.timing.TimingTarget;
import org.jdesktop.animation.timing.TimingTargetAdapter;

public class ButtonMenu extends JButton {

    public Color getEffectColor() {
        return effectColor;
    }

    public void setEffectColor(Color effectColor) {
        this.effectColor = effectColor;
        repaint();
    }

    public Color getNormalBackground() {
        return normalBackground;
    }

    public void setNormalBackground(Color normalBackground) {
        this.normalBackground = normalBackground;
        setBackground(normalBackground);
        repaint();
    }

    public Color getSelectedBackground() {
        return selectedBackground;
    }

    public void setSelectedBackground(Color selectedBackground) {
        this.selectedBackground = selectedBackground;
        repaint();
    }

    private Animator animator;
    private int targetSize;
    private float animatSize;
    private Point pressedPoint;
    private float alpha;
    private Color effectColor = Brand.shade(Brand.PRIMARY, 0.12f);
    private Color normalBackground;
    private Color selectedBackground;

    public ButtonMenu() {
        // Initialize colors from UIManager or use defaults
        normalBackground = UIManager.getColor("Button.background");
        if (normalBackground == null) {
            normalBackground = Brand.SURFACE_ALT;
        }
        
        selectedBackground = UIManager.getColor("Button.select");
        if (selectedBackground == null) {
            selectedBackground = Brand.SURFACE_SUNK;
        }
        
        setContentAreaFilled(false);
        setBorder(new EmptyBorder(8, 10, 8, 10));
        setHorizontalAlignment(JButton.LEFT);
        setBackground(normalBackground);
        setForeground(UIManager.getColor("Button.foreground"));
        if (getForeground() == null) {
            setForeground(Brand.TEXT);
        }
        setCursor(new Cursor(Cursor.HAND_CURSOR));
        setOpaque(false);
        
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent me) {
                targetSize = Math.max(getWidth(), getHeight()) * 2;
                animatSize = 0;
                pressedPoint = me.getPoint();
                alpha = 0.5f;
                if (animator.isRunning()) {
                    animator.stop();
                }
                animator.start();
            }
            
            @Override
            public void mouseReleased(MouseEvent e) {
                pressedPoint = null;
                repaint();
            }
        });
        
        TimingTarget target = new TimingTargetAdapter() {
            @Override
            public void timingEvent(float fraction) {
                if (fraction > 0.5f) {
                    alpha = 1 - fraction;
                }
                animatSize = fraction * targetSize;
                repaint();
            }
        };
        animator = new Animator(400, target);
        animator.setResolution(0);
    }

    @Override
    protected void paintComponent(Graphics grphcs) {
        int width = getWidth();
        int height = getHeight();
        Graphics2D g2 = (Graphics2D) grphcs.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        
        // Draw background
        if (isSelected()) {
            g2.setColor(selectedBackground);
            g2.fillRoundRect(0, 0, width, height, 10, 10);
        } else {
            g2.setColor(getBackground());
            g2.fillRoundRect(0, 0, width, height, 10, 10);
        }
        
        // Draw ripple effect
        if (pressedPoint != null && animatSize > 0) {
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_ATOP, alpha));
            g2.setColor(effectColor);
            Ellipse2D.Double ellipse = new Ellipse2D.Double(
                (pressedPoint.x - animatSize / 2), 
                (pressedPoint.y - animatSize / 2), 
                animatSize, 
                animatSize
            );
            g2.fill(ellipse);
        }
        
        g2.dispose();
        super.paintComponent(grphcs);
    }
}