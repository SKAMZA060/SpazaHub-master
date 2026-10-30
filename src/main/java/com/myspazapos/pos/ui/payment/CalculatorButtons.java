package com.myspazapos.pos.ui.payment;

import com.myspazapos.pos.util.Brand;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.List;

/**
 * The cash keypad.
 *
 * <p>Laid out like a phone keypad, because that is what a cashier's hand already knows. Keys are
 * large, evenly spaced and neutral; only the confirm key carries colour, so the eye goes to the
 * action that finishes the sale.
 */
public class CalculatorButtons extends javax.swing.JPanel {

    private final List<JButton> digitButtons = new ArrayList<>();
    private JButton backspaceButton;
    private JButton okButton;

    public CalculatorButtons() {
        build();
    }

    private void build() {
        setOpaque(false);
        setLayout(new BorderLayout());
        setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0));

        JPanel grid = new JPanel(new GridLayout(4, 3, 8, 8));
        grid.setOpaque(false);

        for (int digit = 1; digit <= 9; digit++) {
            JButton key = key(String.valueOf(digit), false);
            digitButtons.add(key);
            grid.add(key);
        }

        backspaceButton = key("⌫", false);
        grid.add(backspaceButton);

        JButton zero = key("0", false);
        digitButtons.add(zero);
        grid.add(zero);

        okButton = key("OK", true);
        grid.add(okButton);

        add(grid, BorderLayout.CENTER);
    }

    private JButton key(String text, boolean primary) {
        JButton button = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                try {
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                            RenderingHints.VALUE_ANTIALIAS_ON);
                    Color fill = primary ? Brand.PRIMARY : Brand.SURFACE_ALT;
                    if (getModel().isPressed()) {
                        fill = primary ? Brand.PRIMARY_HOVER : Brand.SURFACE_SUNK;
                    } else if (getModel().isRollover()) {
                        fill = primary ? Brand.PRIMARY_HOVER : Brand.BORDER;
                    }
                    g2.setColor(fill);
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
                } finally {
                    g2.dispose();
                }
                super.paintComponent(g);
            }
        };
        button.setFont(Brand.font(Font.BOLD, 18));
        button.setForeground(primary ? Brand.ON_PRIMARY : Brand.TEXT);
        button.setContentAreaFilled(false);
        button.setFocusPainted(false);
        button.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setPreferredSize(new Dimension(72, 54));
        return button;
    }

    public void addDigitButtonListener(ActionListener listener) {
        for (JButton button : digitButtons) {
            button.addActionListener(listener);
        }
    }

    public void addBackspaceListener(ActionListener listener) {
        backspaceButton.addActionListener(listener);
    }

    public void addOkListener(ActionListener listener) {
        okButton.addActionListener(listener);
    }
}
