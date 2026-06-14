package Swing;

import javax.swing.*;
import java.awt.*;

/**
 * A customized quantity picker component that wraps a JSpinner 
 * safely inside a JPanel to guarantee a split layout [ - ] [ No. ] [ + ]
 * across all operating systems and Look and Feel themes.
 * * @author kamogelo-sekati
 */
public class QuantitySpinner extends JPanel {
    
    private final JSpinner spinner;

    public QuantitySpinner() {
        // 1. Configure the parent panel layout
        this.setLayout(new BorderLayout());
        this.setOpaque(false); // Clean background rendering

        // 2. Initialize a standard spinner with integer model (min: 1)
        spinner = new JSpinner(new SpinnerNumberModel(1, 1, 999, 1));
        
        // Hide the default stacked arrow buttons entirely
        spinner.setUI(new javax.swing.plaf.basic.BasicSpinnerUI() {
            @Override
            protected Component createNextButton() { return null; }
            @Override
            protected Component createPreviousButton() { return null; }
        });

        // 3. Style the spinner's center text field
        JSpinner.DefaultEditor editor = (JSpinner.DefaultEditor) spinner.getEditor();
        JTextField textField = editor.getTextField();
        textField.setHorizontalAlignment(JTextField.CENTER);
        textField.setEditable(false); // Lock direct keyboard inputs
        textField.setBackground(Color.WHITE);
        textField.setFont(new Font("Arial", Font.BOLD, 13));
        textField.setBorder(BorderFactory.createEmptyBorder()); // Remove inner borders

        // 4. Create our own independent Left (−) and Right (+) Buttons
        JButton prevBtn = new JButton("−");
        styleButton(prevBtn);
        prevBtn.addActionListener(e -> {
            Object prevValue = spinner.getPreviousValue();
            if (prevValue != null) spinner.setValue(prevValue);
        });

        JButton nextBtn = new JButton("+");
        styleButton(nextBtn);
        nextBtn.addActionListener(e -> {
            Object nextValue = spinner.getNextValue();
            if (nextValue != null) spinner.setValue(nextValue);
        });

        // 5. Explicitly arrange components in the parent panel container
        this.add(prevBtn, BorderLayout.WEST);
        this.add(spinner, BorderLayout.CENTER);
        this.add(nextBtn, BorderLayout.EAST);

        // 6. Apply uniform outer styling to match SpazaHub
        this.setBorder(BorderFactory.createLineBorder(new Color(200, 200, 200), 1));
        this.setPreferredSize(new Dimension(95, 28));
    }

    /**
     * Helper to style the standalone layout buttons uniformly.
     */
    private void styleButton(JButton button) {
        button.setFocusPainted(false);
        button.setMargin(new Insets(0, 0, 0, 0));
        button.setFont(new Font("Arial", Font.PLAIN, 14));
        button.setBackground(new Color(245, 245, 245));
        button.setBorder(BorderFactory.createEmptyBorder()); // Keeps it completely flat
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setPreferredSize(new Dimension(28, 28));
    }

    /**
     * Expose the core primitive value getter so your main app logic doesn't break.
     */
    public int getQuantity() {
        return (Integer) spinner.getValue();
    }

    /**
     * Allows your code to manually set the value if loading an existing cart.
     */
    public void setQuantity(int value) {
        if (value >= 1) {
            spinner.setValue(value);
        }
    }
}