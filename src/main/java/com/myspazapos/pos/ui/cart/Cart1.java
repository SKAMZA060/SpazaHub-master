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
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.RenderingHints;
import java.awt.event.ActionListener;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Consumer;

/**
 * The payment side of the till: what is owed, and how it was paid.
 *
 * <p>The total is the largest thing on the screen because it is the number the cashier and the
 * customer both check. Payment methods are full-width targets below it, sized for touch, with the
 * primary action filled and the alternative outlined.
 */
public class Cart1 extends javax.swing.JPanel {

    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("EEEE · HH:mm");

    /**
     * One acquirer the shop has activated, ready to become a button.
     *
     * @param id    the gateway id the payment intent is created for
     * @param label the name the operator recognises, never a generic "Card payment"
     */
    public record Acquirer(String id, String label) {
    }

    private final JLabel itemCount = new JLabel("0 items");
    private final JLabel subtotalValue = new JLabel("R0.00");
    private final JLabel vatValue = new JLabel("R0.00");
    private final JLabel totalValue = new JLabel("R0.00");
    private final JLabel dateLabel = new JLabel();
    private final JLabel changeValue = new JLabel("R0.00");
    private final MyTextField tenderedField = new MyTextField();

    private PaymentButton cashButton;
    /** Every method side by side: the activated acquirers, then cash. Never an empty row. */
    private final JPanel methodsRow = new JPanel(new GridLayout(1, 0, 8, 0));
    /**
     * Wraps the row so it spans the card.
     *
     * <p>A {@link BorderLayout} panel is the pattern the rest of this card uses to reach the full
     * width: the card's {@code BoxLayout} gives a child its preferred width on the cross axis, so a
     * row added directly shrank to the width of its labels and drifted right - which clipped
     * "SnapScan" to "SnapS...". A {@link BorderLayout} child reports its maximum as unbounded, and
     * its CENTER component is then stretched to whatever width it gets.
     */
    private final JPanel methodsHolder = new JPanel(new BorderLayout());
    /** Says why there is no card option, so its absence does not look like a broken till. */
    private final JLabel gatewayHint = new JLabel();
    private Consumer<String> acquirerSelected;
    private List<Acquirer> acquirers = List.of();
    private String preferredAcquirer;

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

        gatewayHint.setFont(Brand.small());
        gatewayHint.setForeground(Brand.TEXT_FAINT);
        gatewayHint.setHorizontalAlignment(JLabel.LEFT);
        gatewayHint.setBorder(new EmptyBorder(6, 0, 0, 0));
        gatewayHint.setVisible(false);

        cashButton = paymentButton("Cash", true);
        methodsRow.add(cashButton);

        methodsRow.setOpaque(false);
        methodsHolder.setOpaque(false);
        methodsHolder.add(methodsRow, BorderLayout.CENTER);
        // The explanation sits tight under the row, left-aligned, so it reads as a note on the whole
        // payment area rather than a caption for the cash button.
        methodsHolder.add(gatewayHint, BorderLayout.SOUTH);

        // Nothing is added for a gateway here: those buttons arrive from setAcquirers once the server
        // has said which acquirers this shop actually holds credentials for.
        card.add(methodsHolder);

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
    /**
     * A payment target.
     *
     * <p>The filled/outlined choice is a field rather than a captured value because cash has to swap
     * between the two: it is the primary action when it is the only method a shop has, and the
     * alternative once a gateway is available.
     */
    private static final class PaymentButton extends JButton {
        private boolean primary;

        PaymentButton(String text, boolean primary) {
            super(text);
            this.primary = primary;
        }

        void setPrimary(boolean primary) {
            if (this.primary != primary) {
                this.primary = primary;
                setForeground(primary ? Brand.ON_PRIMARY : Brand.TEXT);
                repaint();
            }
        }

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
    }

    private PaymentButton paymentButton(String text, boolean primary) {
        PaymentButton button = new PaymentButton(text, primary);
        // Bold at 13 with narrow padding: three names side by side in a sidebar leaves roughly 120px
        // each, and 14pt with 16px padding clipped "Peach Payments" to an ellipsis.
        button.setFont(Brand.font(Font.BOLD, 13));
        button.setForeground(primary ? Brand.ON_PRIMARY : Brand.TEXT);
        button.setContentAreaFilled(false);
        button.setFocusPainted(false);
        button.setBorder(new EmptyBorder(12, 8, 12, 8));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setAlignmentX(LEFT_ALIGNMENT);
        return button;
    }

    private void updateDisplay() {
        dateLabel.setText(LocalDateTime.now().format(CLOCK));
    }

    // ---- API used by the terminal ---------------------------------------------------

    /**
     * Renders one button per acquirer the shop has activated, and cash underneath.
     *
     * <p>This is the whole payment offer: a shop that has not activated a merchant acquirer gets the
     * cash button alone, because a card button that can only fail is worse than no card button. The
     * previous version always showed a "Card payment" button and then added a second button for any
     * gateway the *channel* knew about - whether or not the shop held credentials for it - which is
     * how one shop ended up with two SnapScan buttons and no way to tell them apart.
     *
     * @param acquirers  activated acquirers, in the order they should appear; empty means cash only
     * @param preferred the acquirer to fill as the primary action, or null to fill the first
     * @param onSelected told the id of the acquirer that was pressed; cash is wired separately
     */
    public void setAcquirers(List<Acquirer> acquirers, String preferred, Consumer<String> onSelected) {
        this.acquirers = acquirers == null ? List.of() : List.copyOf(acquirers);
        this.preferredAcquirer = preferred;
        this.acquirerSelected = onSelected;

        methodsRow.removeAll();

        boolean anyPreferred = preferredAcquirer != null
                && this.acquirers.stream().anyMatch(a -> a.id().equals(preferredAcquirer));
        String filled = anyPreferred ? preferredAcquirer
                : (this.acquirers.isEmpty() ? null : this.acquirers.get(0).id());

        for (Acquirer acquirer : this.acquirers) {
            PaymentButton button = paymentButton(acquirer.label(), acquirer.id().equals(filled));
            button.addActionListener(e -> {
                if (this.acquirerSelected != null) {
                    this.acquirerSelected.accept(acquirer.id());
                }
            });
            methodsRow.add(button);
        }

        // Cash is the one method that never needs a credential, so it is always shown - and it takes
        // the filled style when it is the only thing on offer. Re-added last so it sits on the right.
        cashButton.setPrimary(this.acquirers.isEmpty());
        methodsRow.add(cashButton);

        gatewayHint.setText(this.acquirers.isEmpty()
                ? "Cash only - no acquirer activated"
                : "");
        gatewayHint.setVisible(this.acquirers.isEmpty());

        methodsHolder.revalidate();
        methodsHolder.repaint();
        revalidate();
        repaint();
    }

    /** What the panel is currently offering; used by the terminal to drive receipts and logging. */
    public List<Acquirer> acquirers() {
        return acquirers;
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
