package MainApplication;


import Service.CartService;
import Service.ProductService;
import UIDesigns.ItemQuantity;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.sql.SQLException;
import java.util.List;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import model.ModelCartItem;
import model.ModelProduct;
import raven.toast.Notifications;

public class MainApplication extends javax.swing.JPanel {

 
    private ProductService productService;
    private CartService cartService;
    private int OwnersID = 2;

    public MainApplication() {
        Initializers();
        initComponents();
        init();
        setupBarcodeScanner();

    }

 private void init() {
    Display();
    clearCart();
    
    // Create container for cart items
    itemsContainer = new JPanel();
    itemsContainer.setLayout(new BoxLayout(itemsContainer, BoxLayout.Y_AXIS));
    itemsContainer.setBackground(Color.WHITE);
    scroll.setViewportView(itemsContainer);
    scroll.setBorder(null);
    
    updateCartDisplay();  
    
    itemScanner1.getField().setText("6002222222222");
     this.addContainerListener(new java.awt.event.ContainerAdapter() {
        @Override
        public void componentAdded(java.awt.event.ContainerEvent e) {
           
            SwingUtilities.invokeLater(() -> {
                itemScanner1.getField().requestFocusInWindow();
            });
        }
    });
}

    private void Initializers() {

        try {
            productService = new ProductService();
            cartService = new CartService(OwnersID);
        } catch (SQLException ex) {
            System.getLogger(MainApplication.class.getName()).log(System.Logger.Level.ERROR, (String) null, ex);
        }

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
        // ensure this returns the text
        if (itemBarcode.isEmpty()) {
            return; // nothing to do
        }

        ModelProduct product = productService.getProductbyBacrode(itemBarcode);
       
        if (product == null) {
            Notifications.getInstance().show(Notifications.Type.WARNING,
                    Notifications.Location.TOP_CENTER,
                    "No item found with the requested barcode");
            // Clear field and keep focus
            itemScanner1.getField().setText("");
            itemScanner1.getField().requestFocusInWindow();
            return;
        }

        // Product found – display and add
        displayProductInfo(product);
        addToCartWithQuantity(product);

        // Clear field for next scan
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
                // Show a user-friendly error
                Notifications.getInstance().show(Notifications.Type.ERROR, "Database error: " + ex.getMessage());
            }
        });
        // Request focus so the user can start scanning immediately
        barcodeField.requestFocusInWindow();
    }

    private void displayProductInfo(ModelProduct product) {
        String receipt = buildProductReceipt(product);
        itemScanner1.getTextArea().setText(receipt);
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
            // Append a confirmation block to the existing receipt
            String confirm = String.format(
                    "\n\n✅  Added 1 x %s (R%.2f) to cart\n"
                    + "   Cart now has %d item%s.",
                    product.getProductName(),
                    product.getUnitPrice(),
                    cartService.getTotalItems(),
                    cartService.getTotalItems() > 1 ? "s" : ""
            );
            itemScanner1.getTextArea().append(confirm);

            // Optionally, show a toast notification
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
    // Clear container
    itemsContainer.removeAll();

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
            // Give it a reasonable size
            itemPanel.setPreferredSize(new Dimension(400, 60));
            itemPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60));
            itemsContainer.add(itemPanel);
            itemsContainer.add(Box.createVerticalStrut(5));
        }
    }

    // Refresh the container
    itemsContainer.revalidate();
    itemsContainer.repaint();

    // Update totals labels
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
        calculatorButtons1 = new Methods.CalculatorButtons();
        itemsContainer = new javax.swing.JPanel();
        scroll = new javax.swing.JScrollPane();

        jPanel1.setBackground(new java.awt.Color(255, 255, 255));

        jPanel2.setBackground(new java.awt.Color(255, 255, 255));
        jPanel2.setLayout(new java.awt.BorderLayout());
        jPanel2.add(calculatorButtons1, java.awt.BorderLayout.CENTER);

        itemsContainer.setBackground(new java.awt.Color(255, 255, 255));
        itemsContainer.setLayout(new java.awt.BorderLayout());

        scroll.setBackground(new java.awt.Color(255, 255, 255));
        itemsContainer.add(scroll, java.awt.BorderLayout.CENTER);

        javax.swing.GroupLayout jPanel1Layout = new javax.swing.GroupLayout(jPanel1);
        jPanel1.setLayout(jPanel1Layout);
        jPanel1Layout.setHorizontalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(header1, javax.swing.GroupLayout.DEFAULT_SIZE, 757, Short.MAX_VALUE)
                    .addGroup(jPanel1Layout.createSequentialGroup()
                        .addComponent(itemsContainer, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addGroup(jPanel1Layout.createSequentialGroup()
                                .addComponent(itemScanner1, javax.swing.GroupLayout.PREFERRED_SIZE, 547, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(5, 5, 5))
                            .addComponent(jPanel2, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))))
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
                        .addComponent(itemScanner1, javax.swing.GroupLayout.PREFERRED_SIZE, 0, Short.MAX_VALUE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(jPanel2, javax.swing.GroupLayout.PREFERRED_SIZE, 253, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addContainerGap())
                    .addComponent(itemsContainer, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)))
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
    private Methods.CalculatorButtons calculatorButtons1;
    private Carts.Cart1 cart11;
    private UIDesigns.Header header1;
    private UIDesigns.ItemScanner itemScanner1;
    private javax.swing.JPanel itemsContainer;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JPanel jPanel2;
    private javax.swing.JScrollPane scroll;
    // End of variables declaration//GEN-END:variables
}
