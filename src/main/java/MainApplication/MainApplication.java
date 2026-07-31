package MainApplication;

import Service.CartService;
import Service.ProductService;
import Utility.LicenseManager;
import Utility.ApiClient;
import UIDesigns.ItemQuantity;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;
import javax.swing.AbstractAction;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import modal.PaymentProcessing;
import model.ModelCartItem;
import model.ModelProduct;
import raven.toast.Notifications;

public class MainApplication extends JPanel {

    private ProductService productService;
    private CartService cartService;
    private int OwnersID = -1;
    private String apiToken;

    public MainApplication() {
        Initializers();
        initComponents();
        init();
        setupBarcodeScanner();
    }

    private void init() {
        Display();
        clearCart();
        Data();
  
this.getInputMap(JPanel.WHEN_IN_FOCUSED_WINDOW).put(
    KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0), "refreshProducts"
);
this.getActionMap().put("refreshProducts", new AbstractAction() {
    @Override
    public void actionPerformed(ActionEvent e) {
        try {
            refreshProducts();
        } catch (IOException ex) {
            System.getLogger(MainApplication.class.getName()).log(System.Logger.Level.ERROR, (String) null, ex);
        }
    }
});
    
    }

    private void Data() {
        // Setup cart items container
        itemsContainer = new JPanel();
        itemsContainer.setLayout(new BoxLayout(itemsContainer, BoxLayout.Y_AXIS));
        itemsContainer.setBackground(Color.WHITE);
        scroll.setViewportView(itemsContainer);
        scroll.setBorder(null);

        updateCartDisplay();

        // Hide calculator initially
        calculatorButtons.setVisible(false);

        // Set up calculator button listeners
        setupCalculatorListeners();

        // Card button -> open payment modal
        cart11.addCardButtonActionListener(e -> openCardPaymentModal());

        // Cash button -> show calculator
        cart11.addCashButtonActionListener(e -> showCashCalculator());

        // Auto-request focus when panel is added
        this.addContainerListener(new java.awt.event.ContainerAdapter() {
            @Override
            public void componentAdded(java.awt.event.ContainerEvent e) {
                SwingUtilities.invokeLater(() -> {
                    itemScanner1.getField().requestFocusInWindow();
                });
            }
        });
        
        
        Timer refreshTimer = new Timer(30000, e -> {
        if (productService != null) {
            try {
                productService.refreshProducts();
            } catch (IOException ex) {
                System.getLogger(MainApplication.class.getName()).log(System.Logger.Level.ERROR, (String) null, ex);
            }
            SwingUtilities.invokeLater(() -> {
                updateCartDisplay();
                System.out.println("🔄 Auto-refreshed products. Count: " + productService.getProductCount());
            });
        }
    });
    refreshTimer.start();
    
    // Add F5 shortcut to refresh
    this.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(
        KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0), "refreshProducts"
    );
    this.getActionMap().put("refreshProducts", new AbstractAction() {
        @Override
        public void actionPerformed(ActionEvent e) {
            if (productService != null) {
                try {
                    productService.refreshProducts();
                } catch (IOException ex) {
                    System.getLogger(MainApplication.class.getName()).log(System.Logger.Level.ERROR, (String) null, ex);
                }
                updateCartDisplay();
                Notifications.getInstance().show(Notifications.Type.SUCCESS, 
                    Notifications.Location.TOP_CENTER, 
                    "Inventory refreshed! (" + productService.getProductCount() + " products)");
            }
        }
    });
    }

    
    private void Initializers() {
    try {
        // Get owner ID from LicenseManager
        OwnersID = LicenseManager.getOwnerId();
        if (OwnersID == -1) {
            Notifications.getInstance().show(Notifications.Type.ERROR,
                    "Owner ID not found. Please restart and activate your license.");
            return;
        }

        // ✅ Get API token from LicenseManager (store it during onboarding)
        String apiToken = LicenseManager.getApiToken();
        
        // If no token stored, try to login automatically
        if (apiToken == null || apiToken.isEmpty()) {
            String[] data = LicenseManager.getSavedData();
            if (data.length >= 5) {
                String email = data[4].trim(); // email is stored at index 4
                // You need to store the password or use a different auth method
                // For now, we'll show a login dialog or use a stored token
            }
        } else {
            // Set the token in ApiClient
            ApiClient.getInstance().setToken(apiToken);
        }

        // Initialize product service - this will now load products from API
        productService = new ProductService(OwnersID);
        cartService = new CartService(OwnersID, productService);

    } catch (Exception ex) {
        ex.printStackTrace();
        Notifications.getInstance().show(Notifications.Type.ERROR, 
            "Failed to initialize application: " + ex.getMessage());
    }
}

    // -------------------------------------------------------------------------
    // Setup the calculator buttons
    // -------------------------------------------------------------------------
    private void setupCalculatorListeners() {
        JTextField tenderedField = cart11.TenderedAmountfield();
        JLabel changeLabel = cart11.Change();

        // Digit buttons (0-9)
        calculatorButtons.addDigitButtonListener(e -> {
            JButton src = (JButton) e.getSource();
            String digit = src.getText();
            String current = tenderedField.getText();
            // If current is "0.00" or empty, replace; else append
            if (current.isEmpty() || current.equals("0.00")) {
                tenderedField.setText(digit);
            } else {
                tenderedField.setText(current + digit);
            }
            updateChange(tenderedField, changeLabel);
        });

        // Backspace
        calculatorButtons.addBackspaceListener(e -> {
            String current = tenderedField.getText();
            if (current.length() > 0) {
                tenderedField.setText(current.substring(0, current.length() - 1));
                if (tenderedField.getText().isEmpty()) {
                    tenderedField.setText("0.00");
                }
                updateChange(tenderedField, changeLabel);
            }
        });

        // OK button -> process cash checkout
        calculatorButtons.addOkListener(e -> {
            processCashCheckout(tenderedField, changeLabel);
        });
    }

    // -------------------------------------------------------------------------
    // Show the cash calculator
    // -------------------------------------------------------------------------
    private void showCashCalculator() {
        if (cartService.isEmpty()) {
            Notifications.getInstance().show(Notifications.Type.WARNING, "Cart is empty!");
            return;
        }

        JTextField tenderedField = cart11.TenderedAmountfield();
        JLabel changeLabel = cart11.Change();

        // Enable and clear the field
        tenderedField.setEditable(true);
        tenderedField.setText("0.00");
        changeLabel.setText("Change: R0.00");

        // Show the calculator
        calculatorButtons.setVisible(true);
        calculatorButtons.requestFocusInWindow();
    }

    // -------------------------------------------------------------------------
    // Process cash checkout (called when OK is pressed)
    // -------------------------------------------------------------------------
    private void processCashCheckout(JTextField tenderedField, JLabel changeLabel) {
        try {
            BigDecimal total = cartService.getTotal();
            String text = tenderedField.getText().trim();
            if (text.isEmpty()) text = "0";
            double tendered = Double.parseDouble(text);

            if (tendered < total.doubleValue()) {
                Notifications.getInstance().show(Notifications.Type.WARNING,
                        "Tendered amount is less than total!");
                return;
            }

            double change = tendered - total.doubleValue();
            int confirm = JOptionPane.showConfirmDialog(this,
                    String.format("Pay R%.2f with Cash? Change: R%.2f", total, change),
                    "Confirm Cash Payment",
                    JOptionPane.YES_NO_OPTION);
            if (confirm != JOptionPane.YES_OPTION) {
                return;
            }

            // Perform checkout
            boolean success = cartService.checkout("Cash", OwnersID);
            if (success) {
                // Show change
                JOptionPane.showMessageDialog(this,
                        String.format("Payment successful!\nChange due: R%.2f", change),
                        "Cash Payment",
                        JOptionPane.INFORMATION_MESSAGE);

                // Reset UI
                updateCartDisplay();
                itemScanner1.getTextArea().setText("");
                itemScanner1.getField().requestFocusInWindow();
                resetCashUI(tenderedField, changeLabel);
                 Notifications.getInstance().show(Notifications.Type.SUCCESS, "Sale completed!");
            } else {
                Notifications.getInstance().show(Notifications.Type.ERROR,
                        "Checkout failed. Please try again.");
            }
        } catch (NumberFormatException ex) {
            Notifications.getInstance().show(Notifications.Type.WARNING,
                    "Invalid amount entered!");
        }
    }

    // -------------------------------------------------------------------------
    // Reset cash UI after checkout or cancellation
    // -------------------------------------------------------------------------
    private void resetCashUI(JTextField tenderedField, JLabel changeLabel) {
        tenderedField.setEditable(false);
        tenderedField.setText("0.00");
        changeLabel.setText("Change: R0.00");
        calculatorButtons.setVisible(false);
    }

    // -------------------------------------------------------------------------
    // Update the change label based on tendered amount
    // -------------------------------------------------------------------------
    private void updateChange(JTextField tenderedField, JLabel changeLabel) {
        try {
            BigDecimal total = cartService.getTotal();
            String text = tenderedField.getText().trim();
            if (text.isEmpty()) text = "0";
            double tendered = Double.parseDouble(text);
            double change = tendered - total.doubleValue();
            changeLabel.setText(String.format("Change: R%.2f", change));
        } catch (NumberFormatException ex) {
            changeLabel.setText("Change: R0.00");
        }
    }
    

private void refreshProducts() throws IOException {
    if (productService != null) {
        productService.refreshProducts();
        Notifications.getInstance().show(Notifications.Type.INFO, "Products refreshed!");
    }
}

    // -------------------------------------------------------------------------
    // Common checkout execution (used by Card and Cash)
    // -------------------------------------------------------------------------
   private void doCheckout(String method) {
    System.out.println("🔄 Processing " + method + " checkout...");
    
    boolean success = cartService.checkout(method, OwnersID);
    
    if (success) {
        Notifications.getInstance().show(Notifications.Type.SUCCESS, 
            Notifications.Location.TOP_CENTER, 
            "✅ Sale completed!");
        updateCartDisplay();
        itemScanner1.getTextArea().setText("");
        itemScanner1.getField().requestFocusInWindow();
    } else {
        Notifications.getInstance().show(Notifications.Type.ERROR, 
            Notifications.Location.TOP_CENTER,
            "❌ Checkout failed. Please try again.");
    }
}

    // -------------------------------------------------------------------------
    // Card payment flow
    // -------------------------------------------------------------------------
    private void openCardPaymentModal() {
    if (cartService.isEmpty()) {
        Notifications.getInstance().show(Notifications.Type.WARNING, "Cart is empty!");
        return;
    }

    PaymentProcessing paymentDialog = new PaymentProcessing(
            (JFrame) SwingUtilities.getWindowAncestor(this), true);

    paymentDialog.AddOkbuttonActionListner(e -> {
        // The user clicked OK on the card payment modal
        System.out.println("🔄 Card payment confirmed by user. Processing checkout...");
        doCheckout("Card");
        paymentDialog.dispose();
    });

    paymentDialog.setVisible(true);
}


    private void Display() {
        try {
            if (Utility.LicenseManager.isLicenseSaved()) {
                String[] data = Utility.LicenseManager.getSavedData();
                if (data.length >= 3) {
                    header1.setShopDetails(data[2], data[1]);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

   private void processBarcode() throws SQLException {
    String itemBarcode = itemScanner1.BardoceField();
    if (itemBarcode.isEmpty()) {
        return;
    }

    System.out.println("🔍 Scanning barcode: " + itemBarcode);

    ModelProduct product = productService.getProductbyBacrode(itemBarcode);
    
    if (product == null) {
        // Debug: print all cached product barcodes
        System.out.println("❌ Product not found. Cached products:");
        for (ModelProduct p : productService.getProductsByOwner(OwnersID)) {
            System.out.println("   - Barcode: " + p.getBarcode() + " | Name: " + p.getProductName());
        }
        
        Notifications.getInstance().show(Notifications.Type.WARNING,
                Notifications.Location.TOP_CENTER,
                "No item found with barcode: " + itemBarcode);
        itemScanner1.getField().setText("");
        itemScanner1.getField().requestFocusInWindow();
        return;
    }

    System.out.println("✅ Found product: " + product.getProductName());
    displayProductInfo(product);
    addToCartWithQuantity(product);
    itemScanner1.getField().setText("");
    itemScanner1.getField().requestFocusInWindow();
}

    private void setupBarcodeScanner() {
        javax.swing.JTextField barcodeField = itemScanner1.getField();
        barcodeField.addActionListener(e -> {
            try {
                processBarcode();
            } catch (SQLException ex) {
                ex.printStackTrace();
                Notifications.getInstance().show(Notifications.Type.ERROR,
                        "Database error: " + ex.getMessage());
            }
        });
        barcodeField.requestFocusInWindow();
    }

    private void displayProductInfo(ModelProduct product) {
        itemScanner1.getTextArea().setText(buildProductReceipt(product));
    }

    private String buildProductReceipt(ModelProduct product) {
        StringBuilder sb = new StringBuilder();
        String line = "═══════════════════════════════════════";
        String thinLine = "───────────────────────────────────────";

        sb.append(line).append("\n");
        sb.append("          📦  PRODUCT FOUND\n");
        sb.append(line).append("\n\n");

        sb.append(String.format("%-15s : %s\n", "Item", product.getProductName()));
        sb.append(String.format("%-15s : %s\n", "Barcode", product.getBarcode()));
        sb.append(String.format("%-15s : %s\n", "SKU", product.getSku()));
        sb.append(String.format("%-15s : %s\n", "Brand", product.getBrand() != null ? product.getBrand() : "N/A"));
        sb.append(String.format("%-15s : %s\n", "Category", product.getCategory()));
        sb.append(String.format("%-15s : R%.2f\n", "Unit Price", product.getUnitPrice()));
        sb.append(String.format("%-15s : %d units\n", "Stock", product.getQuantity()));
        sb.append(String.format("%-15s : %d\n", "Reorder Level", product.getReorderLevel()));

        if (product.needsReorder()) {
            sb.append("\n⚠️  LOW STOCK – Reorder required!\n");
        }

        sb.append("\n").append(thinLine).append("\n");
        sb.append(line);

        return sb.toString();
    }

    private void addToCartWithQuantity(ModelProduct product) {
        boolean added = cartService.addToCart(product.getId(), 1);
        if (added) {
            updateCartDisplay();
            Notifications.getInstance().show(Notifications.Type.SUCCESS, "Item added!");
        } else {
            itemScanner1.getTextArea().append(
                    "\n\n❌  Failed to add! Insufficient stock.\n"
                    + "   Available: " + product.getQuantity() + " units"
            );
            Notifications.getInstance().show(Notifications.Type.ERROR, "Insufficient stock!");
        }
    }

    private void updateCartDisplay() {
        itemsContainer.removeAll();

    // Check if cartService is available
    if (cartService == null) {
        JLabel errorLabel = new JLabel("Cart service unavailable. Please restart.");
        errorLabel.setFont(new Font("SansSerif", Font.BOLD, 14));
        errorLabel.setForeground(Color.RED);
        itemsContainer.add(errorLabel);
        itemsContainer.revalidate();
        itemsContainer.repaint();
        return;
    }

    List<ModelCartItem> items = cartService.getCartItems();
       
        if (items.isEmpty()) {
            JLabel emptyLabel = new JLabel("No items in cart");
            emptyLabel.setFont(new Font("SansSerif", Font.ITALIC, 14));
            emptyLabel.setForeground(Color.GRAY);
            emptyLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
            itemsContainer.add(emptyLabel);
        } else {
            for (ModelCartItem item : items) {
                ItemQuantity itemPanel = new ItemQuantity(cartService, item, this::updateCartDisplay);
                itemPanel.setPreferredSize(new Dimension(400, 60));
                itemPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60));
                itemsContainer.add(itemPanel);
                itemsContainer.add(Box.createVerticalStrut(5));
            }
        }
        
    

        itemsContainer.revalidate();
        itemsContainer.repaint();

        cart11.getlabelItem().setText("Items: " + cartService.getTotalItems());
        cart11.getlabelTotal().setText("Total: R" + cartService.getTotal());
    }
    private void clearCart() {
        itemScanner1.addClearActionListner((ActionEvent ae) -> {
            cartService.clearCart();
            updateCartDisplay();
            Notifications.getInstance().show(Notifications.Type.INFO, "Cart cleared!");
            itemScanner1.getTextArea().setText("");
        });
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jPanel1 = new javax.swing.JPanel();
        itemScanner1 = new UIDesigns.ItemScanner();
        cart11 = new Carts.Cart1();
        header1 = new UIDesigns.Header();
        jPanel2 = new javax.swing.JPanel();
        calculatorButtons = new Methods.CalculatorButtons();
        itemsContainer = new javax.swing.JPanel();
        scroll = new javax.swing.JScrollPane();
        imageAvatar1 = new Swing.ImageAvatar();

        jPanel1.setBackground(new java.awt.Color(255, 255, 255));

        jPanel2.setBackground(new java.awt.Color(255, 255, 255));
        jPanel2.setLayout(new java.awt.BorderLayout());
        jPanel2.add(calculatorButtons, java.awt.BorderLayout.CENTER);

        itemsContainer.setBackground(new java.awt.Color(255, 255, 255));
        itemsContainer.setLayout(new java.awt.BorderLayout());

        scroll.setBackground(new java.awt.Color(255, 255, 255));
        itemsContainer.add(scroll, java.awt.BorderLayout.CENTER);

        imageAvatar1.setIcon(new javax.swing.ImageIcon(getClass().getResource("/images/Gemini_Generated_Image_6c6ywp6c6ywp6c6y.png"))); // NOI18N

        javax.swing.GroupLayout jPanel1Layout = new javax.swing.GroupLayout(jPanel1);
        jPanel1.setLayout(jPanel1Layout);
        jPanel1Layout.setHorizontalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(header1, javax.swing.GroupLayout.PREFERRED_SIZE, 0, Short.MAX_VALUE)
                    .addGroup(jPanel1Layout.createSequentialGroup()
                        .addComponent(imageAvatar1, javax.swing.GroupLayout.DEFAULT_SIZE, 207, Short.MAX_VALUE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(itemsContainer, javax.swing.GroupLayout.PREFERRED_SIZE, 552, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                                .addGroup(jPanel1Layout.createSequentialGroup()
                                    .addComponent(itemScanner1, javax.swing.GroupLayout.PREFERRED_SIZE, 547, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addGap(5, 5, 5))
                                .addComponent(jPanel2, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)))))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(cart11, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
        );
        jPanel1Layout.setVerticalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel1Layout.createSequentialGroup()
                .addComponent(header1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel1Layout.createSequentialGroup()
                        .addComponent(itemsContainer, javax.swing.GroupLayout.PREFERRED_SIZE, 54, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(itemScanner1, javax.swing.GroupLayout.PREFERRED_SIZE, 0, Short.MAX_VALUE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(jPanel2, javax.swing.GroupLayout.PREFERRED_SIZE, 253, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addContainerGap())
                    .addComponent(imageAvatar1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)))
            .addComponent(cart11, javax.swing.GroupLayout.DEFAULT_SIZE, 553, Short.MAX_VALUE)
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                .addComponent(jPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGap(0, 0, 0))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );
    }// </editor-fold>//GEN-END:initComponents


    // Variables declaration - do not modify//GEN-BEGIN:variables
    private Methods.CalculatorButtons calculatorButtons;
    private Carts.Cart1 cart11;
    private UIDesigns.Header header1;
    private Swing.ImageAvatar imageAvatar1;
    private UIDesigns.ItemScanner itemScanner1;
    private javax.swing.JPanel itemsContainer;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JPanel jPanel2;
    private javax.swing.JScrollPane scroll;
    // End of variables declaration//GEN-END:variables
}
