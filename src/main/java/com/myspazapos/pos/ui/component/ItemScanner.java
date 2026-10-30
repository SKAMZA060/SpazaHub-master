package com.myspazapos.pos.ui.component;

import com.myspazapos.pos.ui.widget.MyTextField;
import com.myspazapos.pos.util.Brand;
import com.myspazapos.pos.util.Ui;

import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.ScrollPaneConstants;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.event.ActionListener;

/**
 * Scan or search, plus the detail of whatever was last scanned.
 *
 * <p>The old panel printed a boxed ASCII receipt into a raw text area - a wall of rules and emoji
 * that no cashier reads at speed. The same information is now a quiet card: the product name, then
 * price and stock on one line, and a stock warning only when there is one.
 */
public class ItemScanner extends javax.swing.JPanel {

    private MyTextField barcodeField;
    private JTextArea detailArea;
    private JButton clearButton;

    public ItemScanner() {
        build();
    }

    private void build() {
        setOpaque(false);
        setLayout(new BorderLayout(0, 12));

        Ui.RoundedCard card = Ui.card(new BorderLayout(0, 12));

        JPanel head = new JPanel(new BorderLayout(12, 0));
        head.setOpaque(false);
        head.add(Ui.eyebrow("Scan or search"), BorderLayout.WEST);

        clearButton = new JButton("Clear");
        clearButton.setFont(Brand.smallMedium());
        clearButton.setForeground(Brand.TEXT_MUTED);
        clearButton.setFocusable(false);
        clearButton.setContentAreaFilled(false);
        clearButton.setBorder(new EmptyBorder(2, 10, 2, 10));
        clearButton.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        head.add(clearButton, BorderLayout.EAST);

        barcodeField = new MyTextField();
        barcodeField.setHint("Scan a barcode, or type a name, SKU or barcode");
        barcodeField.setFont(Brand.font(java.awt.Font.PLAIN, 15));
        barcodeField.setPreferredSize(new Dimension(100, 46));
        barcodeField.setBorder(new EmptyBorder(0, 4, 0, 4));

        detailArea = new JTextArea();
        detailArea.setEditable(false);
        detailArea.setFocusable(false);
        detailArea.setOpaque(false);
        detailArea.setFont(Brand.body());
        detailArea.setForeground(Brand.TEXT);
        detailArea.setLineWrap(true);
        detailArea.setWrapStyleWord(true);
        detailArea.setBorder(new EmptyBorder(0, 0, 0, 0));
        detailArea.setText("Ready. The last scanned item appears here.");

        JScrollPane scroll = new JScrollPane(detailArea);
        scroll.setBorder(null);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);

        Ui.RoundedCard detailCard = Ui.inset(new BorderLayout());
        detailCard.add(scroll, BorderLayout.CENTER);

        JPanel top = new JPanel(new BorderLayout(0, 8));
        top.setOpaque(false);
        top.add(head, BorderLayout.NORTH);
        top.add(barcodeField, BorderLayout.CENTER);

        card.add(top, BorderLayout.NORTH);
        card.add(detailCard, BorderLayout.CENTER);

        add(card, BorderLayout.CENTER);
    }

    public String BardoceField() {
        return barcodeField.getText().trim();
    }

    public javax.swing.JTextField getField() {
        return barcodeField;
    }

    public void addClearActionListner(ActionListener listener) {
        clearButton.addActionListener(listener);
    }

    public JTextArea getTextArea() {
        return detailArea;
    }
}
