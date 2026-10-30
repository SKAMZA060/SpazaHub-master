package com.myspazapos.pos.ui.component;

import com.myspazapos.pos.service.CartService;
import com.myspazapos.pos.util.Brand;
import com.myspazapos.pos.util.Ui;
import com.myspazapos.pos.model.ModelCartItem;
import com.myspazapos.pos.model.ModelProduct;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.math.BigDecimal;

/**
 * One line in the cart.
 *
 * <p>Read left to right: what it is, how many, what it costs. The quantity control sits next to
 * the quantity it changes rather than at the far edge of the row, and the line total is right
 * aligned in a column so a cashier can scan the money without hunting.
 */
public class ItemQuantity extends javax.swing.JPanel {

    private final CartService service;
    private final ModelCartItem item;
    private final Runnable onUpdate;

    private final JLabel quantityLabel = new JLabel("1", JLabel.CENTER);
    private final JLabel lineTotal = new JLabel();

    public ItemQuantity(CartService service, ModelCartItem item, Runnable onUpdate) {
        this.service = service;
        this.item = item;
        this.onUpdate = onUpdate;
        build();
    }

    private void build() {
        setOpaque(false);
        setLayout(new BorderLayout(12, 0));
        setBorder(javax.swing.BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Brand.BORDER),
                new javax.swing.border.EmptyBorder(10, 4, 10, 4)));

        ModelProduct product = item.GetProduct();

        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));

        JLabel name = new JLabel(elide(product.getProductName(), 26));
        name.setFont(Brand.bodyMedium());
        name.setForeground(Brand.TEXT);
        name.setToolTipText(product.getProductName());

        JLabel meta = new JLabel(unitPriceHint());
        meta.setFont(Brand.small());
        meta.setForeground(Brand.TEXT_FAINT);

        text.add(name);
        text.add(Box.createVerticalStrut(3));
        text.add(meta);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        right.setOpaque(false);
        right.add(stepper());

        lineTotal.setFont(Brand.money(14));
        lineTotal.setForeground(Brand.TEXT);
        lineTotal.setHorizontalAlignment(JLabel.RIGHT);
        lineTotal.setPreferredSize(new Dimension(84, 24));
        updateLineTotal();
        right.add(lineTotal);

        JButton remove = new JButton("✕");
        remove.setFont(Brand.small());
        remove.setForeground(Brand.TEXT_FAINT);
        remove.setFocusable(false);
        remove.setContentAreaFilled(false);
        remove.setBorder(new javax.swing.border.EmptyBorder(4, 6, 4, 6));
        remove.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        remove.setToolTipText("Remove " + product.getProductName());
        remove.addActionListener(e -> {
            service.removeFromCart(product.getId());
            if (onUpdate != null) {
                onUpdate.run();
            }
        });
        right.add(remove);

        add(text, BorderLayout.CENTER);
        add(right, BorderLayout.EAST);
    }

    private JPanel stepper() {
        JPanel stepper = new JPanel(new FlowLayout(FlowLayout.CENTER, 4, 0));
        stepper.setOpaque(false);

        stepper.add(stepButton("−", -1));
        quantityLabel.setFont(Brand.bodyMedium());
        quantityLabel.setForeground(Brand.TEXT);
        quantityLabel.setPreferredSize(new Dimension(26, 24));
        stepper.add(quantityLabel);
        stepper.add(stepButton("+", 1));
        refreshQuantity();
        return stepper;
    }

    private JButton stepButton(String glyph, int delta) {
        JButton button = new JButton(glyph) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                try {
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                            RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(isEnabled() ? Brand.SURFACE_ALT : Brand.SURFACE_SUNK);
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
                } finally {
                    g2.dispose();
                }
                super.paintComponent(g);
            }
        };
        button.setFont(Brand.font(Font.BOLD, 14));
        button.setForeground(Brand.TEXT);
        button.setFocusable(false);
        button.setContentAreaFilled(false);
        button.setBorder(new javax.swing.border.EmptyBorder(2, 8, 2, 8));
        button.setPreferredSize(new Dimension(28, 26));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.addActionListener(e -> {
            int next = item.getQuantity() + delta;
            if (next < 1) {
                return;
            }
            service.updateQuantity(item.GetProduct().getId(), next);
            if (onUpdate != null) {
                onUpdate.run();
            }
        });
        return button;
    }

    private String unitPriceHint() {
        BigDecimal unit = item.getUnitPrice();
        String price = unit == null ? "" : "R" + unit.setScale(2, java.math.RoundingMode.HALF_UP);
        String code = item.GetProduct().getBarcode();
        if (code == null || code.isBlank()) {
            return price;
        }
        return price + "  ·  " + code;
    }

    private void refreshQuantity() {
        quantityLabel.setText(String.valueOf(item.getQuantity()));
    }

    private void updateLineTotal() {
        BigDecimal total = item.subtotal();
        lineTotal.setText(total == null ? "" :
                "R" + total.setScale(2, java.math.RoundingMode.HALF_UP));
    }

    /** Publishes a changed quantity so a stale row cannot be acted on again. */
    public void updateQuantity(int newQty) {
        item.setQuantity(newQty);
        refreshQuantity();
        updateLineTotal();
    }

    private static String elide(String value, int max) {
        if (value == null) {
            return "";
        }
        return value.length() <= max ? value : value.substring(0, max - 1) + "…";
    }

    @Override
    public Color getBackground() {
        return Brand.SURFACE;
    }
}
