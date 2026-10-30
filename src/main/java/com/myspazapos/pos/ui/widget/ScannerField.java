package com.myspazapos.pos.ui.widget;

import com.myspazapos.pos.util.Brand;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;

public class ScannerField extends JPanel {

    private JTextField textField;
    private String placeholder = "";
    private Color bracketColor = Brand.BORDER_ACCENT;
    private Color focusBracketColor = Brand.LIME;
    private Color textColor = Brand.TEXT;
    private Color placeholderColor = Brand.TEXT_FAINT;
    private Color scanLineColor = Brand.accent(0.4f);
    private int bracketThickness = 3;
    private int bracketSize = 20;
    private boolean hasFocus = false;
    private boolean isScanning = false;
    private int scanY = 0;
    private Timer scanTimer;
    private String label = "";

    public ScannerField() {
        setOpaque(false);
        setLayout(null);
        
        textField = new JTextField();
        textField.setOpaque(false);
        textField.setBorder(new EmptyBorder(5, 15, 5, 15));
        textField.setFont(new Font("Monospaced", Font.PLAIN, 16));
        textField.setForeground(textColor);
        textField.setCaretColor(Brand.LIME);
        
        textField.addFocusListener(new FocusListener() {
            @Override
            public void focusGained(FocusEvent e) {
                hasFocus = true;
                startScanning();
                repaint();
            }

            @Override
            public void focusLost(FocusEvent e) {
                hasFocus = false;
                stopScanning();
                repaint();
            }
        });
        
        add(textField);
        
        // Create scanning timer
        scanTimer = new Timer(20, new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                scanY += 4;
                if (scanY > getHeight()) {
                    scanY = 0;
                }
                repaint();
            }
        });
    }

    private void startScanning() {
        if (!isScanning && hasFocus) {
            isScanning = true;
            scanY = 0;
            scanTimer.start();
        }
    }

    private void stopScanning() {
        if (isScanning) {
            isScanning = false;
            scanTimer.stop();
            repaint();
        }
    }

    public JTextField getTextField() {
        return textField;
    }

    public String getPlaceholder() {
        return placeholder;
    }

    public void setPlaceholder(String placeholder) {
        this.placeholder = placeholder;
        repaint();
    }

    public Color getBracketColor() {
        return bracketColor;
    }

    public void setBracketColor(Color bracketColor) {
        this.bracketColor = bracketColor;
        repaint();
    }

    public Color getFocusBracketColor() {
        return focusBracketColor;
    }

    public void setFocusBracketColor(Color focusBracketColor) {
        this.focusBracketColor = focusBracketColor;
        repaint();
    }

    public Color getScanLineColor() {
        return scanLineColor;
    }

    public void setScanLineColor(Color scanLineColor) {
        this.scanLineColor = scanLineColor;
        repaint();
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
        updateTextFieldBounds();
        repaint();
    }

    @Override
    public void setBounds(int x, int y, int width, int height) {
        super.setBounds(x, y, width, height);
        updateTextFieldBounds();
    }

    @Override
    public void setSize(Dimension d) {
        super.setSize(d);
        updateTextFieldBounds();
    }

    @Override
    public void setSize(int width, int height) {
        super.setSize(width, height);
        updateTextFieldBounds();
    }

    private void updateTextFieldBounds() {
        if (textField != null) {
            int labelWidth = 0;
            if (label != null && !label.isEmpty()) {
                FontMetrics fm = getFontMetrics(getFont());
                labelWidth = fm.stringWidth(label) + 15;
            }
            textField.setBounds(labelWidth, 0, getWidth() - labelWidth - 10, getHeight());
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        
        Color currentBracketColor = hasFocus ? focusBracketColor : bracketColor;
        
        int labelWidth = 0;
        if (label != null && !label.isEmpty()) {
            FontMetrics fm = g2.getFontMetrics();
            labelWidth = fm.stringWidth(label) + 15;
            
            g2.setFont(getFont());
            g2.setColor(textColor);
            g2.drawString(label, 0, getHeight() / 2 + fm.getAscent() / 2 - 2);
        }
        
        int startX = labelWidth;
        int endX = getWidth() - 10;
        
        // Draw bracket corners with glow effect when focused
        if (hasFocus) {
            g2.setStroke(new BasicStroke(bracketThickness + 1));
            g2.setColor(new Color(focusBracketColor.getRed(), focusBracketColor.getGreen(), 
                                 focusBracketColor.getBlue(), 50));
            
            // Draw glow
            for (int i = 0; i < 3; i++) {
                drawBrackets(g2, startX, endX, bracketThickness + i);
            }
        }
        
        // Draw main brackets
        g2.setStroke(new BasicStroke(bracketThickness));
        g2.setColor(currentBracketColor);
        drawBrackets(g2, startX, endX, bracketThickness);
        
        // Draw scanning line
        if (isScanning && hasFocus) {
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.6f));
            g2.setColor(scanLineColor);
            g2.setStroke(new BasicStroke(2));
            g2.drawLine(startX + 5, scanY, endX - 5, scanY);
            
            // Draw gradient effect on the scanning line
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.3f));
            g2.setColor(new Color(scanLineColor.getRed(), scanLineColor.getGreen(), 
                                  scanLineColor.getBlue(), 50));
            g2.fillRect(startX + 5, scanY - 8, endX - startX - 10, 16);
        }
        
        g2.dispose();
        
        // Draw placeholder
        if (textField.getText().isEmpty() && !placeholder.isEmpty() && !hasFocus) {
            Graphics2D g2d = (Graphics2D) g.create();
            g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2d.setColor(placeholderColor);
            g2d.setFont(textField.getFont());
            FontMetrics fm = g2d.getFontMetrics();
            int x = labelWidth + 15;
            int y = getHeight() / 2 + fm.getAscent() / 2 - 2;
            g2d.drawString(placeholder, x, y);
            g2d.dispose();
        }
    }

    private void drawBrackets(Graphics2D g2, int startX, int endX, int thickness) {
        // Top-left bracket
        g2.drawLine(startX, bracketSize, startX, thickness);
        g2.drawLine(startX, thickness, startX + bracketSize, thickness);
        
        // Top-right bracket
        g2.drawLine(endX - bracketSize, thickness, endX, thickness);
        g2.drawLine(endX, thickness, endX, bracketSize);
        
        // Bottom-left bracket
        g2.drawLine(startX, getHeight() - bracketSize, startX, getHeight() - thickness);
        g2.drawLine(startX, getHeight() - thickness, startX + bracketSize, getHeight() - thickness);
        
        // Bottom-right bracket
        g2.drawLine(endX - bracketSize, getHeight() - thickness, endX, getHeight() - thickness);
        g2.drawLine(endX, getHeight() - bracketSize, endX, getHeight() - thickness);
    }

    public String getText() {
        return textField.getText();
    }

    public void setText(String text) {
        textField.setText(text);
        repaint();
    }
}