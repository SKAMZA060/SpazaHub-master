package com.myspazapos.pos.ui.cart;

import com.myspazapos.pos.ui.widget.MyTextField;
import com.myspazapos.pos.util.Brand;
import com.myspazapos.pos.util.Ui;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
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
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * The payment side of the till: what is owed, and how it was paid.
 *
 * <p>The total is the largest thing on the screen because it is the number the cashier and the
 * customer both check. Payment methods are full-width targets below it, sized for touch, with the
 * primary action filled and the alternative outlined.
 */
public class Cart1 extends javax.swing.JPanel {

    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("EEEE · HH:mm");

    private final JLabel itemCount = new JLabel("0 items");
    private final JLabel subtotalValue = new JLabel("R0.00");
    private final JLabel vatValue = new JLabel("R0.00");
    private final JLabel totalValue = new JLabel("R0.00");
    private final JLabel dateLabel = new JLabel();
    private final JLabel changeValue = new JLabel("R0.00");
    private final MyTextField tenderedField = new MyTextField();

    private JButton cardButton;
    private JButton cashButton;
    /** Shown only when SnapScan is configured, so no button ever offers a dead gateway. */
    private JButton snapscanButton;

    public Cart1() {
        build();
        updateDisplay();
        // The clock only needs to be right to the minute; a 1s repaint just burns the till's CPU.
        javax.swing.Timer timer = new javax.swing.Timer(30_000, e -> updateDisplay());
        timer.start();
    }

    private void build() {
        setOpaque(false);
        setLayout(new BorderLayout());
        setBorder(new EmptyBorder(0, 0, 0, 0));

        Ui.RoundedCard card = Ui.card(null);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));

        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.add(Ui.eyebrow("Current sale"), BorderLayout.WEST);

        dateLabel.setFont(Brand.small());
        dateLabel.setForeground(Brand.TEXT_FAINT);
        head.add(dateLabel, BorderLayout.EAST);

        itemCount.setFont(Brand.small());
        itemCount.setForeground(Brand.TEXT_MUTED);

        card.add(head);
        card.add(Box.createVerticalStrut(2));
        card.add(itemCount);
        card.add(Box.createVerticalStrut(14));
        card.add(Ui.divider());
        card.add(Box.createVerticalStrut(14));

        card.add(moneyRow("Subtotal", subtotalValue, Brand.body(), Brand.TEXT_MUTED));
        card.add(Box.createVerticalStrut(8));
        card.add(moneyRow("VAT included", vatValue, Brand.body(), Brand.TEXT_MUTED));
        card.add(Box.createVerticalStrut(14));
        card.add(Ui.divider());
        card.add(Box.createVerticalStrut(12));

        JPanel totalRow = new JPanel(new BorderLayout());
        totalRow.setOpaque(false);
        JLabel totalCaption = new JLabel("Total");
        totalCaption.setFont(Brand.h2());
        totalCaption.setForeground(Brand.TEXT_MUTED);
        totalValue.setFont(Brand.money(30));
        totalValue.setForeground(Brand.TEXT);
        totalValue.setHorizontalAlignment(JLabel.RIGHT);
        totalRow.add(totalCaption, BorderLayout.WEST);
        totalRow.add(totalValue, BorderLayout.EAST);
        card.add(totalRow);

        card.add(Box.createVerticalStrut(18));
        card.add(Ui.eyebrow("Method of payment"));
        card.add(Box.createVerticalStrut(10));

        cardButton = paymentButton("Card payment", true);
        cardButton.setPreferredSize(new Dimension(100, 50));
        cardButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, 50));
        cashButton = paymentButton("Cash payment", false);
        cashButton.setPreferredSize(new Dimension(100, 50));
        cashButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, 50));

        // SnapScan gets its own button rather than being a label on the card button: the two are
        // separate gateways with separate merchant accounts, so a shop may well have both.
        snapscanButton = paymentButton("SnapScan", false);
        snapscanButton.setPreferredSize(new Dimension(100, 50));
        snapscanButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, 50));
        snapscanButton.setVisible(false);

        card.add(cardButton);
        card.add(Box.createVerticalStrut(10));
        card.add(snapscanButton);
        card.add(Box.createVerticalStrut(10));
        card.add(cashButton);

        card.add(Box.createVerticalStrut(16));
        card.add(Ui.divider());
        card.add(Box.createVerticalStrut(14));

        JPanel cashRow = new JPanel(new GridLayout(2, 1, 0, 6));
        cashRow.setOpaque(false);
        JLabel tenderedCaption = new JLabel("Cash tendered");
        tenderedCaption.setFont(Brand.small());
        tenderedCaption.setForeground(Brand.TEXT_MUTED);
        tenderedField.setHint("R0.00");
        tenderedField.setFont(Brand.bodyMedium());
        tenderedField.setPreferredSize(new Dimension(100, 38));
        tenderedField.setEditable(false);
        tenderedField.setBackground(Brand.SURFACE);
        cashRow.add(tenderedCaption);
        cashRow.add(tenderedField);
        card.add(cashRow);

        card.add(Box.createVerticalStrut(12));

        JPanel changeRow = new JPanel(new BorderLayout());
        changeRow.setOpaque(false);
        JLabel changeCaption = new JLabel("Change");
        changeCaption.setFont(Brand.body());
        changeCaption.setForeground(Brand.TEXT_MUTED);
        changeValue.setFont(Brand.money(16));
        changeValue.setForeground(Brand.PRIMARY);
        changeValue.setHorizontalAlignment(JLabel.RIGHT);
        changeRow.add(changeCaption, BorderLayout.WEST);
        changeRow.add(changeValue, BorderLayout.EAST);
        card.add(changeRow);

        card.add(Box.createVerticalGlue());
        add(card, BorderLayout.CENTER);
    }

    private JPanel moneyRow(String caption, JLabel value, Font font, Color colour) {
        JPanel row = new JPanel(new BorderLayout());
        row.setOpaque(false);
        JLabel label = new JLabel(caption);
        label.setFont(font);
        label.setForeground(colour);
        value.setFont(font);
        value.setForeground(Brand.TEXT);
        value.setHorizontalAlignment(JLabel.RIGHT);
        row.add(label, BorderLayout.WEST);
        row.add(value, BorderLayout.EAST);
        return row;
    }

    /** Primary actions are filled, alternatives outlined; both are large enough to hit in a hurry. */
    private JButton paymentButton(String text, boolean primary) {
        JButton button = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                try {
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                            RenderingHints.VALUE_ANTIALIAS_ON);
                    Color fill = primary ? Brand.PRIMARY : Brand.SURFACE;
                    if (getModel().isPressed()) {
                        fill = primary ? Brand.PRIMARY_HOVER : Brand.SURFACE_SUNK;
                    } else if (getModel().isRollover()) {
                        fill = primary ? Brand.PRIMARY_HOVER : Brand.SURFACE_ALT;
                    }
                    g2.setColor(fill);
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
                    if (!primary) {
                        g2.setColor(Brand.BORDER_STRONG);
                        g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
                    }
                } finally {
                    g2.dispose();
                }
                super.paintComponent(g);
            }
        };
        button.setFont(Brand.font(Font.BOLD, 14));
        button.setForeground(primary ? Brand.ON_PRIMARY : Brand.TEXT);
        button.setContentAreaFilled(false);
        button.setFocusPainted(false);
        button.setBorder(new EmptyBorder(12, 16, 12, 16));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setAlignmentX(LEFT_ALIGNMENT);
        return button;
    }

    private void updateDisplay() {
        dateLabel.setText(LocalDateTime.now().format(CLOCK));
    }

    // ---- API used by the terminal ---------------------------------------------------

    /**
     * Renames the card button to the gateway this shop charges through.
     *
     * <p>"Card payment" was a label with no meaning: the till never takes a card itself, it hands
     * the customer to a gateway. Naming the gateway makes what will happen obvious before the
     * operator clicks.
     */
    public void setCardButtonLabel(String text) {
        cardButton.setText(text);
        cardButton.repaint();
    }

    public void addCardButtonActionListener(ActionListener listener) {
        cardButton.addActionListener(listener);
    }

    /**
     * Shows or hides the SnapScan button.
     *
     * <p>Hidden by default: offering it to a shop that has no SnapScan key would send the operator
     * into a payment that cannot be taken.
     */
    public void setSnapscanAvailable(boolean available) {
        snapscanButton.setVisible(available);
        snapscanButton.revalidate();
        snapscanButton.repaint();
    }

    public void addSnapscanButtonActionListener(ActionListener listener) {
        snapscanButton.addActionListener(listener);
    }

    public void addCashButtonActionListener(ActionListener listener) {
        cashButton.addActionListener(listener);
    }

    /** Sets the money block. The viewer formats; the till only supplies numbers. */
    public void setTotals(BigDecimal subtotal, BigDecimal vat, BigDecimal total, int items) {
        subtotalValue.setText(money(subtotal));
        vatValue.setText(money(vat));
        totalValue.setText(money(total));
        itemCount.setText(items == 1 ? "1 item" : items + " items");
    }

    public void setChange(BigDecimal change) {
        changeValue.setText(money(change));
    }

    private static String money(BigDecimal value) {
        BigDecimal safe = value == null ? BigDecimal.ZERO : value;
        return "R" + safe.setScale(2, java.math.RoundingMode.HALF_UP);
    }

    public JLabel getlabelTotal() {
        return totalValue;
    }

    public JLabel getlabelItem() {
        return itemCount;
    }

    public javax.swing.JTextField TenderedAmountfield() {
        return tenderedField;
    }

    public String getAmount() {
        return tenderedField.getText();
    }

    public JLabel Change() {
        return changeValue;
    }
}
