package com.myspazapos.pos.ui.widget;

import com.myspazapos.pos.util.Brand;

import javax.swing.*;
import javax.swing.event.ChangeListener;
import java.awt.*;

public class QuantitySpinner extends JPanel {

    private final JSpinner spinner;
    private ChangeListener listener; // store the listener

    public QuantitySpinner() {
        this.setLayout(new BorderLayout());
        this.setOpaque(false);

        spinner = new JSpinner(new SpinnerNumberModel(1, 1, 999, 1));
        spinner.setUI(new javax.swing.plaf.basic.BasicSpinnerUI() {
            @Override protected Component createNextButton() { return null; }
            @Override protected Component createPreviousButton() { return null; }
        });

        JSpinner.DefaultEditor editor = (JSpinner.DefaultEditor) spinner.getEditor();
        JTextField textField = editor.getTextField();
        textField.setHorizontalAlignment(JTextField.CENTER);
        textField.setEditable(false);
        textField.setBackground(Brand.SURFACE);
        textField.setFont(new Font("Arial", Font.BOLD, 13));
        textField.setBorder(BorderFactory.createEmptyBorder());

        JButton prevBtn = new JButton("−");
        styleButton(prevBtn);
        prevBtn.addActionListener(e -> {
            Object prevValue = spinner.getPreviousValue();
            if (prevValue != null) {
                spinner.setValue(prevValue);
                fireChange(); // notify listener
            }
        });

        JButton nextBtn = new JButton("+");
        styleButton(nextBtn);
        nextBtn.addActionListener(e -> {
            Object nextValue = spinner.getNextValue();
            if (nextValue != null) {
                spinner.setValue(nextValue);
                fireChange(); // notify listener
            }
        });

        this.add(prevBtn, BorderLayout.WEST);
        this.add(spinner, BorderLayout.CENTER);
        this.add(nextBtn, BorderLayout.EAST);

        this.setBorder(BorderFactory.createLineBorder(Brand.BORDER, 1));
        this.setPreferredSize(new Dimension(95, 28));
    }

    private void styleButton(JButton button) {
        button.setFocusPainted(false);
        button.setMargin(new Insets(0, 0, 0, 0));
        button.setFont(new Font("Arial", Font.PLAIN, 14));
        button.setBackground(Brand.SURFACE_ALT);
        button.setBorder(BorderFactory.createEmptyBorder());
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setPreferredSize(new Dimension(28, 28));
    }

    public int getQuantity() {
        return (Integer) spinner.getValue();
    }

    public void setQuantity(int value) {
        if (value >= 1) {
            spinner.setValue(value);
        }
    }

    // Add a change listener
    public void addChangeListener(ChangeListener listener) {
        this.listener = listener;
    }

    // Fire the change event
    private void fireChange() {
        if (listener != null) {
            listener.stateChanged(new javax.swing.event.ChangeEvent(this));
        }
    }
}