package com.myspazapos.pos.app;

import com.myspazapos.pos.util.Log;

import com.myspazapos.pos.util.Brand;

import com.myspazapos.pos.util.Animation;
import com.myspazapos.pos.util.ThemeSupport;

import com.myspazapos.pos.service.CartService;
import com.myspazapos.pos.service.ProductService;
import com.myspazapos.pos.service.SaleSyncService;
import com.myspazapos.pos.service.TerminalHeartbeatService;
import com.myspazapos.pos.util.LicenseManager;
import com.myspazapos.pos.util.ShopProfile;
import com.myspazapos.pos.util.ApiClient;
import com.myspazapos.pos.util.PinManager;
import com.myspazapos.pos.util.SaleQueue;
import com.myspazapos.pos.util.UpdateService;
import com.myspazapos.pos.ui.settings.SettingsDialog;
import com.myspazapos.pos.ui.component.ItemQuantity;
import com.myspazapos.pos.util.ReceiptPrinter;
import com.myspazapos.pos.util.OrderClearCode;
import com.myspazapos.pos.dto.SaleOrderResponseDTO;
import javax.swing.JPasswordField;
import java.util.Optional;
import java.awt.Color;
import java.awt.Window;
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
import com.myspazapos.pos.ui.modal.PaymentProcessing;
import com.myspazapos.pos.ui.modal.QrPaymentDialog;
import com.myspazapos.pos.service.PaymentGatewayService;
import javax.swing.SwingWorker;
import com.myspazapos.pos.model.ModelCartItem;
import com.myspazapos.pos.model.ModelProduct;
import raven.toast.Notifications;

public class MainApplication extends JPanel {

    private ProductService productService;
    private CartService cartService;
    private SaleSyncService saleSyncService;
    private TerminalHeartbeatService heartbeatService;
    private Timer syncTimer;
    private boolean revealed;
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

        startSaleSync();
        refreshPaymentButtonLabel();
    }

    /**
     * Labels the payment button after the gateway this shop is configured for.
     *
     * <p>Falls back to the neutral "Card payment" when no gateway is usable, which is the same state
     * that makes the button open the manual recording screen.
     */
    private void refreshPaymentButtonLabel() {
        new SwingWorker<PaymentGatewayService.Capabilities, Void>() {
            @Override
            protected PaymentGatewayService.Capabilities doInBackground() {
                try {
                    return new PaymentGatewayService().capabilities();
                } catch (Exception e) {
                    // Silently swallowing this is what made a broken configuration look like a shop
                    // with no gateways: the button fell back to "Card payment" and nothing anywhere
                    // said why. The reason goes to the log, where support can see it.
                    Log.warn("Could not read payment capabilities, so the till will record payments "
                            + "instead of charging them: " + e.getMessage());
                    return null;
                }
            }

            @Override
            protected void done() {
                PaymentGatewayService.Capabilities caps;
                try {
                    caps = get();
                } catch (Exception e) {
                    caps = null;
                }
                if (PaymentGatewayService.canCharge(caps)) {
                    cart11.setCardButtonLabel(
                            PaymentGatewayService.displayName(caps.preferredProvider));
                } else {
                    cart11.setCardButtonLabel("Card payment");
                    // A shop that has configured a gateway but is showing the fallback needs to know
                    // the difference between "we could not reach the server" and "nothing is set up".
                    Log.warn("No gateway is usable on this till. If one is configured, check the "
                            + "server address and that this shop's credentials are still valid.");
                }
                // Only offer SnapScan when the server says this shop can actually charge on it.
                cart11.setSnapscanAvailable(
                        PaymentGatewayService.providerIds(caps).contains("snapscan"));
            }
        }.execute();
    }

    /**
     * Pushes sales taken offline back to the server.
     *
     * <p>Runs once at start-up and then every minute. Each sale keeps the idempotency key it was
     * queued under, so a repeat send is recognised by the server instead of charging twice. The
     * network call is off the UI thread so a slow link cannot freeze the till.
     */
    private void startSaleSync() {
        saleSyncService = new SaleSyncService();
        updatePendingIndicator();
        syncTimer = new Timer(60000, e -> syncSalesNow());
        syncTimer.start();
        syncSalesNow();

        // Tells the Hub this till is alive, and - when it recovers - how long it was not. The
        // operator otherwise has no way to tell a trading shop from a switched-off one.
        heartbeatService = new TerminalHeartbeatService(ApiClient.getInstance(), saleSyncService);
        heartbeatService.start();

        if (header1 != null) {
            header1.setOnCloseTill(this::closeTill);
            header1.setOnOpenSettings(this::openSettings);

            // A verified download waits here, and is offered in the header rather than interrupting
            // whatever the cashier is doing.
            new UpdateService().staged().ifPresent(staged ->
                    header1.setUpdateReady("Update " + staged.info().version() + " ready",
                            this::offerStagedUpdate));
        }

        startUpdateCheck();
    }

    /**
     * Opens Settings, asking for the manager PIN first when one is set.
     *
     * <p>The PIN is what separates "a cashier is signed in" from "the owner is standing here". Without
     * it, anyone behind the counter can re-point the server or change the receipt printer.
     */
    private void openSettings() {
        if (PinManager.isSet() && !askForPin()) {
            return;
        }
        java.awt.Window window = javax.swing.SwingUtilities.getWindowAncestor(this);
        new SettingsDialog(window, ShopProfile.shopName(), ShopProfile.ownerName(),
                terminalId()).setVisible(true);
    }

    /** @return true when the PIN entered matches, after up to three attempts */
    private boolean askForPin() {
        JPasswordField field = new JPasswordField(10);
        field.setFont(Brand.body());

        for (int attempt = 1; attempt <= 3; attempt++) {
            Object[] message = {"Enter the manager PIN", field};
            int choice = JOptionPane.showConfirmDialog(this, message, "Manager PIN",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (choice != JOptionPane.OK_OPTION) {
                return false;
            }
            if (PinManager.verify(new String(field.getPassword()))) {
                return true;
            }
            field.setText("");
            if (attempt < 3) {
                JOptionPane.showMessageDialog(this, "That PIN is not correct. Try again.",
                        "Manager PIN", JOptionPane.WARNING_MESSAGE);
            }
        }
        Log.warn("Three failed manager PIN attempts");
        return false;
    }

    /**
     * Checks for an update in the background, without touching the UI thread.
     *
     * <p>Runs once at start. Failure is silent by design: a shop with no internet must be able to
     * trade, and an update check that pops up an error is an update check that gets in the way.
     */
    private void startUpdateCheck() {
        if (!UpdateService.autoDownloadEnabled()) {
            return;
        }
        Thread checker = new Thread(() -> {
            UpdateService updates = new UpdateService();
            updates.check().ifPresent(info -> {
                updates.download(info).ifPresent(jar -> SwingUtilities.invokeLater(() -> {
                    if (header1 != null) {
                        header1.setUpdateReady("Update " + info.version() + " ready",
                                this::offerStagedUpdate);
                    }
                }));
            });
        }, "update-check");
        checker.setDaemon(true);
        checker.start();
    }

    /**
     * Offers to install a staged update.
     *
     * <p>Installing restarts the till, so it is never done silently mid-shift. With
     * {@code update.autoInstall} the operator has already said "do it when I close", and it still
     * waits for that close. Anyone else is asked, and told what will happen.
     */
    private void offerStagedUpdate() {
        Optional<UpdateService.Staged> staged = new UpdateService().staged();
        if (staged.isEmpty()) {
            JOptionPane.showMessageDialog(this, "There is no update waiting.",
                    "Updates", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        UpdateService.Staged update = staged.get();
        int pending = SaleQueue.count();

        String message = "Version " + update.info().version() + " is downloaded and verified.\n\n"
                + "Installing closes the till and reopens it on the new version.\n"
                + (pending == 0
                        ? "Nothing is waiting to sync, so it is safe right now."
                        : pending + " sale(s) have not reached the server yet. Close the till "
                                + "normally first - the update will install on the way out.");

        int choice = JOptionPane.showConfirmDialog(this,
                message + "\n\nInstall now?", "Update ready",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (choice != JOptionPane.OK_OPTION) {
            return;
        }

        if (pending > 0) {
            JOptionPane.showMessageDialog(this,
                    "The update will install when you close the till and everything has been sent.",
                    "Update waiting", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        if (!new UpdateService().installAndRestart()) {
            JOptionPane.showMessageDialog(this,
                    "The update could not be installed. The till is unchanged and can keep trading.",
                    "Update failed", JOptionPane.WARNING_MESSAGE);
        }
    }

    /**
     * The per-install terminal id, shown in diagnostics so support can identify this till.
     *
     * <p>Read from the same file the heartbeat writes. Asking the heartbeat service would couple the
     * settings screen to a network component for a value that is just a string on disk.
     */
    private String terminalId() {
        try {
            java.nio.file.Path file = java.nio.file.Paths.get(
                    System.getProperty("user.home"), ".spazahub", "terminal-id");
            return java.nio.file.Files.exists(file)
                    ? java.nio.file.Files.readString(file).trim() : "(not yet assigned)";
        } catch (Exception e) {
            return "(unreadable)";
        }
    }

    /**
     * Closes the till properly.
     *
     * <p>The window is undecorated, so this is the only exit a cashier has. It exists because
     * nothing could be sent after the process died: an offline queue is only useful if it is given
     * a chance to drain. So the sequence is confirm, try to flush, then stop.
     *
     * <p>Never blocks indefinitely. A shop closing up on a dead network must still be able to go
     * home, so an unsent queue is reported and the app closes anyway - the queue persists on disk
     * and drains the next time the till opens.
     */
    private void closeTill() {
        int pending = saleSyncService == null ? 0 : saleSyncService.pendingCount();
        String message = pending == 0
                ? "Close MySpazaPOS?"
                : "Close MySpazaPOS?\n\n" + pending + " sale(s) have not reached the server yet. "
                        + "They are kept on this till and sent the next time it opens.";

        int choice = JOptionPane.showConfirmDialog(this, message, "Close till",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (choice != JOptionPane.OK_OPTION) {
            return;
        }

        if (syncTimer != null) {
            syncTimer.stop();
        }
        if (heartbeatService != null) {
            heartbeatService.stop();
        }

        Notifications.getInstance().show(Notifications.Type.INFO,
                pending == 0 ? "Closing till…" : "Sending " + pending + " waiting sale(s)…");

        // Give the queue a bounded chance to drain; the till must not hang on a dead network.
        Thread closer = new Thread(() -> {
            int sent = 0;
            try {
                if (saleSyncService != null) {
                    sent = saleSyncService.syncPending();
                }
            } catch (Exception e) {
                Log.warn("Could not flush pending sales before closing: " + e.getMessage());
            }
            int remaining = saleSyncService == null ? 0 : saleSyncService.pendingCount();
            Log.info("Closing till. Flushed " + sent + ", still pending " + remaining);
            final int left = remaining;
            SwingUtilities.invokeLater(() -> {
                if (left > 0) {
                    JOptionPane.showMessageDialog(this,
                            left + " sale(s) could not be sent and will be sent the next time "
                                    + "the till opens. Do not delete the .spazahub folder.",
                            "Closed with unsent sales", JOptionPane.WARNING_MESSAGE);
                }
                System.exit(0);
            });
        }, "close-till");
        closer.setDaemon(false);
        closer.start();
    }

    private void syncSalesNow() {
        if (saleSyncService == null) {
            return;
        }
        int waitingBefore = saleSyncService.pendingCount();
        Thread worker = new Thread(() -> {
            int synced = saleSyncService.syncPending();
            // Sales waiting and none of them moving means the Hub is unreachable. Timing the outage
            // from here is more accurate than waiting for the next heartbeat to fail.
            if (synced == 0 && waitingBefore > 0 && heartbeatService != null) {
                heartbeatService.noteUnreachable();
            }
            SwingUtilities.invokeLater(() -> {
                updatePendingIndicator();
                if (synced > 0) {
                    Notifications.getInstance().show(Notifications.Type.SUCCESS,
                            synced + " offline sale(s) sent to the server.");
                }
            });
        }, "sale-sync");
        worker.setDaemon(true);
        worker.start();
    }

    /** Shows how many sales are still waiting, in the title bar and the header. */
    private void updatePendingIndicator() {
        int pending = saleSyncService == null ? 0 : saleSyncService.pendingCount();
        Window window = SwingUtilities.getWindowAncestor(this);
        if (window instanceof JFrame frame) {
            frame.setTitle(pending == 0
                    ? "MySpazaPOS"
                    : "MySpazaPOS - " + pending + " sale(s) waiting to sync");
        }
        if (header1 != null) {
            header1.setSyncStatus(pending == 0 ? null : pending + " pending sync");
        }
    }

    @Override
    public void addNotify() {
        super.addNotify();
        updatePendingIndicator();
        // Reveal once, on first display. The barcode field already has focus by the time the
        // layer clears, so a scan during the 260ms fade is not lost.
        if (!revealed) {
            revealed = true;
            SwingUtilities.invokeLater(() -> Animation.reveal(this));
        }
    }

    private void Data() {
        // Setup cart items container
        itemsContainer = new JPanel();
        itemsContainer.setLayout(new BoxLayout(itemsContainer, BoxLayout.Y_AXIS));
        itemsContainer.setBackground(Brand.BG2);
        scroll.setViewportView(itemsContainer);
        scroll.setBorder(null);

        updateCartDisplay();

        // Hide calculator initially
        calculatorButtons.setVisible(false);

        // Set up calculator button listeners
        setupCalculatorListeners();

        // Card button -> open payment modal
        cart11.addCardButtonActionListener(e -> openCardPaymentModal());

        // SnapScan is its own gateway, so it gets its own button rather than sharing the card one.
        cart11.addSnapscanButtonActionListener(e -> startGatewayPayment("snapscan"));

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
                    Log.info("🔄 Auto-refreshed products. Count: " + productService.getProductCount());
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

            // Keep the receipt header in step with the shop record, including for terminals that
            // were installed before the shop had an address to print.
            ShopProfile.refreshFromServer();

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
        // 1. Capture items BEFORE checkout
        List<ModelCartItem> items = cartService.getCartItems();
        if (items.isEmpty()) {
            Notifications.getInstance().show(Notifications.Type.WARNING, "Cart is empty!");
            return;
        }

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
        
        BigDecimal subtotal = cartService.getSubtotal();
        BigDecimal vat = cartService.getTax();
    

        // 2. Perform checkout (clears the cart)
        boolean success = cartService.checkout("Cash", OwnersID);
        if (success) {
            // 3. Print receipt using captured items
            printReceipt("Cash", change, items, subtotal, vat, total);
            JOptionPane.showMessageDialog(this,
                    String.format("Payment successful!\nChange due: R%.2f", change),
                    "Cash Payment",
                    JOptionPane.INFORMATION_MESSAGE);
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
            if (text.isEmpty()) {
                text = "0";
            }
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
    // 1. Capture current cart items BEFORE checkout clears them
    List<ModelCartItem> items = cartService.getCartItems();
    if (items.isEmpty()) {
        Notifications.getInstance().show(Notifications.Type.WARNING, "Cart is empty!");
        return;
    }

     BigDecimal subtotal = cartService.getSubtotal();
    BigDecimal vat = cartService.getTax();
    BigDecimal total = cartService.getTotal();

 
    // 2. Perform checkout (this clears the cart)
    boolean success = cartService.checkout(method, OwnersID);
    if (success) {
        // 3. Print receipt using the captured items
        printReceipt(method, 0, items, subtotal, vat, total);
        Notifications.getInstance().show(Notifications.Type.SUCCESS, "Sale completed!");
        updateCartDisplay();
        itemScanner1.getTextArea().setText("");
        itemScanner1.getField().requestFocusInWindow();
    } else {
        Notifications.getInstance().show(Notifications.Type.ERROR, "Checkout failed. Please try again.");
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

        // Ask the server what this shop can actually do before offering anything: a shop without a
        // usable gateway key, or without recent two-factor verification, must fall back to recording.
        new SwingWorker<PaymentGatewayService.Capabilities, Void>() {
            @Override
            protected PaymentGatewayService.Capabilities doInBackground() {
                try {
                    return new PaymentGatewayService().capabilities();
                } catch (Exception e) {
                    System.getLogger(MainApplication.class.getName())
                            .log(System.Logger.Level.WARNING, "No payment capabilities", e);
                    return null;
                }
            }

            @Override
            protected void done() {
                PaymentGatewayService.Capabilities caps;
                try {
                    caps = get();
                } catch (Exception e) {
                    caps = null;
                }
                if (PaymentGatewayService.canCharge(caps)) {
                    startGatewayPayment(caps.preferredProvider);
                    return;
                }
                // Falling back silently made a working till look broken, so say which of the three
                // reasons applies before offering the manual recording screen.
                if (caps == null) {
                    Notifications.getInstance().show(Notifications.Type.WARNING,
                            "Could not reach the payment server - record the card payment manually.");
                } else if (caps.isRecordedOnly()) {
                    Notifications.getInstance().show(Notifications.Type.WARNING,
                            caps.reason != null && !caps.reason.isBlank()
                                    ? caps.reason
                                    : "No payment gateway is set up - record the card payment manually.");
                } else {
                    Notifications.getInstance().show(Notifications.Type.WARNING,
                            "No default gateway is set. Choose one in Settings > Security > Payment gateways.");
                }
                openManualCardModal();
            }
        }.execute();
    }

    /** Records a card payment the till did not verify. Used when no gateway can be charged. */
    private void openManualCardModal() {
        PaymentProcessing paymentDialog = new PaymentProcessing(
                (JFrame) SwingUtilities.getWindowAncestor(this), true);

        paymentDialog.AddOkbuttonActionListner(e -> {
            doCheckout("Card");
            paymentDialog.dispose();
        });

        paymentDialog.setVisible(true);
    }

    /**
     * Takes the payment through the merchant's configured gateway.
     *
     * <p>The sale is recorded first because the server prices the charge from the recorded sale and
     * never from an amount the till sends. A charge that does not settle therefore leaves a sale row
     * behind, and the operator is told so rather than shown a paid receipt.
     */
    private void startGatewayPayment(String provider) {
        List<ModelCartItem> items = cartService.getCartItems();
        BigDecimal subtotal = cartService.getSubtotal();
        BigDecimal vat = cartService.getTax();
        BigDecimal total = cartService.getTotal();

        new SwingWorker<GatewayOutcome, Void>() {
            @Override
            protected GatewayOutcome doInBackground() {
                if (!cartService.checkout(provider, OwnersID)) {
                    return GatewayOutcome.refused();
                }
                String requestId = cartService.getLastRequestId();
                if (requestId == null) {
                    return GatewayOutcome.offline();
                }
                try {
                    return GatewayOutcome.started(
                            new PaymentGatewayService().createIntent(requestId, provider));
                } catch (Exception e) {
                    return GatewayOutcome.failed(e.getMessage());
                }
            }

            @Override
            protected void done() {
                GatewayOutcome outcome;
                try {
                    outcome = get();
                } catch (Exception e) {
                    outcome = GatewayOutcome.failed(e.getMessage());
                }

                switch (outcome.kind) {
                    case REFUSED:
                        Notifications.getInstance().show(Notifications.Type.ERROR,
                                "Checkout failed. Please try again.");
                        break;
                    case OFFLINE:
                        printReceipt(provider, 0, items, subtotal, vat, total);
                        Notifications.getInstance().show(Notifications.Type.WARNING,
                                "Saved offline - take the payment manually.");
                        updateCartDisplay();
                        break;
                    case FAILED:
                        Notifications.getInstance().show(Notifications.Type.WARNING,
                                "Sale recorded, but the gateway refused the charge: "
                                        + outcome.reason);
                        updateCartDisplay();
                        break;
                    case STARTED:
                        updateCartDisplay();
                        showQr(provider, outcome.intent, items, subtotal, vat, total);
                        break;
                }
            }
        }.execute();
    }

    private void showQr(String provider, PaymentGatewayService.Intent intent,
            List<ModelCartItem> items, BigDecimal subtotal, BigDecimal vat, BigDecimal total) {
        if (intent == null || intent.id == 0 || intent.qrPayload == null) {
            Notifications.getInstance().show(Notifications.Type.WARNING,
                    "The gateway did not return a payment code. Sale recorded - check it, then retry.");
            return;
        }
        QrPaymentDialog dialog = new QrPaymentDialog(
                (JFrame) SwingUtilities.getWindowAncestor(this), intent.id, provider,
                new QrPaymentDialog.Listener() {
                    @Override
                    public void onPaid(String paidProvider) {
                        printReceipt(paidProvider, 0, items, subtotal, vat, total,
                                intent.qrPayload);
                        Notifications.getInstance().show(Notifications.Type.SUCCESS, "Sale completed!");
                        updateCartDisplay();
                    }

                    @Override
                    public void onNotPaid(String reason) {
                        Notifications.getInstance().show(Notifications.Type.WARNING,
                                "Payment " + reason
                                        + ". The sale is recorded - reverse it or take payment again.");
                    }

                    /**
                     * The cashier confirmed an unsigned code by eye.
                     *
                     * <p>The receipt says so. A slip that looks identical to a gateway-verified one
                     * would hide exactly the thing the owner needs to know when the day's takings
                     * do not reconcile.
                     */
                    @Override
                    public void onConfirmedByHand(String confirmedProvider, String reason) {
                        printReceipt(confirmedProvider, 0, items, subtotal, vat, total,
                                intent.qrPayload);
                        Notifications.getInstance().show(Notifications.Type.SUCCESS,
                                "Sale completed - confirmed by hand. Checked: " + reason);
                        updateCartDisplay();
                    }

                    /**
                     * The code lapsed before it was scanned.
                     *
                     * <p>Asks the server for a fresh code for the SAME recorded sale rather than
                     * starting a new checkout - the sale already exists, and a second one would
                     * charge the customer for one basket twice.
                     */
                    @Override
                    public boolean onExpired() {
                        String requestId = cartService.getLastRequestId();
                        if (requestId == null) {
                            return false;
                        }
                        new SwingWorker<PaymentGatewayService.Intent, Void>() {
                            @Override
                            protected PaymentGatewayService.Intent doInBackground() throws Exception {
                                return new PaymentGatewayService()
                                        .createIntent(requestId, provider);
                            }

                            @Override
                            protected void done() {
                                try {
                                    PaymentGatewayService.Intent fresh = get();
                                    if (fresh != null && fresh.qrPayload != null) {
                                        showQr(provider, fresh, items, subtotal, vat, total);
                                        return;
                                    }
                                } catch (Exception e) {
                                    // Falls through to the warning below.
                                }
                                Notifications.getInstance().show(Notifications.Type.WARNING,
                                        "Could not start a new payment code. The sale is recorded - "
                                                + "reverse it or take payment again.");
                            }
                        }.execute();
                        return true;
                    }
                });
        dialog.setVisible(true);
    }

    /** What {@link #startGatewayPayment(String)} managed to do, so the UI can be honest about it. */
    private static final class GatewayOutcome {
        enum Kind { REFUSED, OFFLINE, FAILED, STARTED }

        final Kind kind;
        final PaymentGatewayService.Intent intent;
        final String reason;

        private GatewayOutcome(Kind kind, PaymentGatewayService.Intent intent, String reason) {
            this.kind = kind;
            this.intent = intent;
            this.reason = reason;
        }

        static GatewayOutcome refused() {
            return new GatewayOutcome(Kind.REFUSED, null, null);
        }

        static GatewayOutcome offline() {
            return new GatewayOutcome(Kind.OFFLINE, null, null);
        }

        static GatewayOutcome failed(String reason) {
            return new GatewayOutcome(Kind.FAILED, null, reason);
        }

        static GatewayOutcome started(PaymentGatewayService.Intent intent) {
            return new GatewayOutcome(Kind.STARTED, intent, null);
        }
    }

    private void Display() {
        try {
            if (com.myspazapos.pos.util.LicenseManager.isLicenseSaved()) {
                String[] data = com.myspazapos.pos.util.LicenseManager.getSavedData();
                if (data.length >= 3) {
                    header1.setShopDetails(data[2], data[1]);
                }
            }
        } catch (Exception e) {
            Log.error("Unexpected failure", e);
        }
    }

    private void processBarcode() throws SQLException {
        String itemBarcode = itemScanner1.BardoceField();
        if (itemBarcode.isEmpty()) {
            return;
        }

        Log.info("🔍 Scanning barcode: " + itemBarcode);

        ModelProduct product = productService.getProductbyBacrode(itemBarcode);

        if (product == null) {
            // Debug: print all cached product barcodes
            Log.info("❌ Product not found. Cached products:");
            for (ModelProduct p : productService.getProductsByOwner(OwnersID)) {
                Log.info("   - Barcode: " + p.getBarcode() + " | Name: " + p.getProductName());
            }

            Notifications.getInstance().show(Notifications.Type.WARNING,
                    Notifications.Location.TOP_CENTER,
                    "No item found with barcode: " + itemBarcode);
            itemScanner1.getField().setText("");
            itemScanner1.getField().requestFocusInWindow();
            return;
        }

        Log.info("✅ Found product: " + product.getProductName());
        displayProductInfo(product);
        addToCartWithQuantity(product);
        itemScanner1.getField().setText("");
        itemScanner1.getField().requestFocusInWindow();
    }

    private void setupBarcodeScanner() {
        javax.swing.JTextField barcodeField = itemScanner1.getField();
        barcodeField.addActionListener(e -> {
            String scanned = barcodeField.getText().trim();
            if (OrderClearCode.isOrderCode(scanned)) {
                barcodeField.setText("");
                Long saleId = OrderClearCode.decode(scanned);
                if (saleId == null) {
                    Notifications.getInstance().show(Notifications.Type.ERROR,
                            "Invalid SpazaHub order code.");
                } else {
                    clearOrderFromHub(saleId);
                }
                barcodeField.requestFocusInWindow();
                return;
            }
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

    private void showOpenOrders() {
        new SwingWorker<List<SaleOrderResponseDTO>, Void>() {
            @Override
            protected List<SaleOrderResponseDTO> doInBackground() throws Exception {
                return ApiClient.getInstance().getList("/sales/open", SaleOrderResponseDTO.class);
            }

            @Override
            protected void done() {
                try {
                    List<SaleOrderResponseDTO> orders = get().stream()
                            .filter(order -> order.getId() != null)
                            .toList();
                    if (orders.isEmpty()) {
                        JOptionPane.showMessageDialog(MainApplication.this,
                                "There are no uncleared Hub orders.",
                                "Open orders", JOptionPane.INFORMATION_MESSAGE);
                        return;
                    }

                    String[] choices = orders.stream().map(order -> "Order #" + order.getId()
                            + "  |  " + (order.getTotalAmount() == null
                                    ? "total unavailable"
                                    : "R" + order.getTotalAmount().setScale(2,
                                            java.math.RoundingMode.HALF_UP))
                            + "  |  " + (order.getTimestamp() == null
                                    ? "time unavailable" : order.getTimestamp()))
                            .toArray(String[]::new);
                    String selected = (String) JOptionPane.showInputDialog(
                            MainApplication.this, "Select the completed sale to clear:",
                            "Open Hub orders", JOptionPane.QUESTION_MESSAGE, null,
                            choices, choices[0]);
                    if (selected == null) {
                        return;
                    }
                    int index = java.util.Arrays.asList(choices).indexOf(selected);
                    if (index >= 0 && JOptionPane.showConfirmDialog(MainApplication.this,
                            "Clear order #" + orders.get(index).getId()
                                    + " from the active till list? The sale stays in Hub history.",
                            "Confirm order clear", JOptionPane.YES_NO_OPTION)
                            == JOptionPane.YES_OPTION) {
                        clearOrderFromHub(orders.get(index).getId());
                    }
                } catch (Exception e) {
                    Throwable cause = e.getCause() == null ? e : e.getCause();
                    Log.error("Could not load open Hub orders", cause);
                    Notifications.getInstance().show(Notifications.Type.ERROR,
                            "Could not load open Hub orders: " + cause.getMessage());
                }
            }
        }.execute();
    }

    private void clearOrderFromHub(long saleId) {
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                ApiClient.getInstance().postVoid("/sales/" + saleId + "/clear",
                        java.util.Map.of());
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                    Notifications.getInstance().show(Notifications.Type.SUCCESS,
                            "Hub order #" + saleId + " cleared. The sale remains in history.");
                } catch (Exception e) {
                    Throwable cause = e.getCause() == null ? e : e.getCause();
                    Log.error("Could not clear Hub order " + saleId, cause);
                    Notifications.getInstance().show(Notifications.Type.ERROR,
                            "Hub did not clear order #" + saleId + ": " + cause.getMessage());
                } finally {
                    itemScanner1.getField().requestFocusInWindow();
                }
            }
        }.execute();
    }

    private void displayProductInfo(ModelProduct product) {
        itemScanner1.getTextArea().setText(buildProductReceipt(product));
    }

    /**
     * The detail card for the last scanned item.
     *
     * <p>Previously this drew a boxed ASCII receipt - rules, emoji and labels - which is slow to
     * read and made the panel look like a console dump. Now it is three plain lines: what it is,
     * what it costs, and whether stock needs attention.
     */
    private String buildProductReceipt(ModelProduct product) {
        StringBuilder sb = new StringBuilder();

        sb.append(product.getProductName()).append('\n');

        String price = product.getUnitPrice() == null
                ? "—" : "R" + product.getUnitPrice().setScale(2, java.math.RoundingMode.HALF_UP);
        sb.append(price).append("   ·   ").append(product.getQuantity()).append(" in stock\n");

        StringBuilder meta = new StringBuilder();
        if (product.getBarcode() != null && !product.getBarcode().isBlank()) {
            meta.append(product.getBarcode());
        }
        if (product.getSku() != null && !product.getSku().isBlank()) {
            meta.append(meta.length() > 0 ? "   ·   " : "").append(product.getSku());
        }
        if (product.getBrand() != null && !product.getBrand().isBlank()) {
            meta.append(meta.length() > 0 ? "   ·   " : "").append(product.getBrand());
        }
        if (meta.length() > 0) {
            sb.append(meta).append('\n');
        }

        if (product.needsReorder()) {
            sb.append('\n').append("Low stock — reorder soon.");
        }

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
                itemPanel.setPreferredSize(new Dimension(400, 66));
                itemPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 66));
                itemsContainer.add(itemPanel);
                itemsContainer.add(Box.createVerticalStrut(5));
            }
        }

        itemsContainer.revalidate();
        itemsContainer.repaint();

        cart11.setTotals(cartService.getSubtotal(), cartService.getTax(),
                cartService.getTotal(), cartService.getTotalItems());
    }

    private void clearCart() {
        itemScanner1.addClearActionListner((ActionEvent ae) -> {
            cartService.clearCart();
            updateCartDisplay();
            Notifications.getInstance().show(Notifications.Type.INFO, "Cart cleared!");
            itemScanner1.getTextArea().setText("");
        });
    }
private void printReceipt(String paymentMethod, double change, List<ModelCartItem> items,
                          BigDecimal subtotal, BigDecimal vat, BigDecimal total) {
    printReceipt(paymentMethod, change, items, subtotal, vat, total, null);
}

/**
 * Prints the receipt, with a gateway payment link as a QR code under the total.
 *
 * @param paymentLink the link the customer paid through, or null for cash and manual recordings
 */
private void printReceipt(String paymentMethod, double change, List<ModelCartItem> items,
                          BigDecimal subtotal, BigDecimal vat, BigDecimal total,
                          String paymentLink) {
    try {
        if (items == null || items.isEmpty()) {
            Log.info("No items to print.");
            return;
        }

        // Everything printed here belongs to this shop: name and contact details came from the
        // server at activation and are stored per terminal. Nothing is assumed.
        String shopName = ShopProfile.shopName();
        if (shopName == null) {
            String[] licenseData = LicenseManager.getSavedData();
            shopName = licenseData.length > 2 ? licenseData[2] : null;
        }
        String shopAddress = ShopProfile.address();
        String shopPhone = ShopProfile.phone();
        // The server's own order number, so paper and books reconcile. An offline sale shows the
        // reference it was queued under until it syncs.
        String receiptNumber = cartService.getLastSaleReference();
        if (receiptNumber == null) {
            receiptNumber = "UNRECORDED";
        }

        ReceiptPrinter printer = new ReceiptPrinter(
                shopName, shopAddress, shopPhone,
                receiptNumber, paymentMethod,
                items, subtotal, vat, total, change, paymentLink,
                cartService.getLastSaleId() == null
                        ? null : OrderClearCode.encode(cartService.getLastSaleId())
        );

        // Only claim success when the printer actually took it. The old code showed "Receipt printed!"
        // unconditionally, so a missing printer produced a happy cashier and no receipt.
        if (printer.printToThermalPrinter()) {
            Notifications.getInstance().show(Notifications.Type.SUCCESS, "Receipt printed!");
        } else {
            Notifications.getInstance().show(Notifications.Type.WARNING,
                    "The receipt did not print. Check the printer in Settings > Printing.");
        }
    } catch (Exception e) {
        Log.error("Unexpected failure", e);
        Notifications.getInstance().show(Notifications.Type.ERROR,
                "Failed to print receipt: " + e.getMessage());
    }
}
    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        header1 = new com.myspazapos.pos.ui.component.Header();
        itemScanner1 = new com.myspazapos.pos.ui.component.ItemScanner();
        cart11 = new com.myspazapos.pos.ui.cart.Cart1();
        calculatorButtons = new com.myspazapos.pos.ui.payment.CalculatorButtons();
        scroll = new javax.swing.JScrollPane();
        itemsContainer = new javax.swing.JPanel();
        jPanel1 = new javax.swing.JPanel();
        jPanel2 = new javax.swing.JPanel();

        // The decorative avatar that used to sit beside the terminal has been removed. It occupied
        // a fixed 207px column and, once it was carrying the product mark, painted an oversized
        // elephant next to the cart. The shop's identity belongs in the header, not in the work area.

        setBackground(Brand.BG);
        setLayout(new java.awt.BorderLayout());

        itemsContainer.setLayout(new javax.swing.BoxLayout(itemsContainer, javax.swing.BoxLayout.Y_AXIS));
        itemsContainer.setBackground(Brand.SURFACE);
        itemsContainer.setBorder(new javax.swing.border.EmptyBorder(6, 4, 6, 4));

        scroll.setViewportView(itemsContainer);
        scroll.setBorder(null);
        scroll.setOpaque(false);
        scroll.getViewport().setBackground(Brand.SURFACE);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        scroll.setHorizontalScrollBarPolicy(javax.swing.ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);

        calculatorButtons.setVisible(false);

        // ---- left column: scan above cart ----
        javax.swing.JPanel cartCard = new javax.swing.JPanel(new java.awt.BorderLayout(0, 10));
        cartCard.setOpaque(false);
        cartCard.setBorder(new javax.swing.border.EmptyBorder(14, 18, 6, 18));

        javax.swing.JPanel cartHead = new javax.swing.JPanel(new java.awt.BorderLayout());
        cartHead.setOpaque(false);
        cartHead.add(com.myspazapos.pos.util.Ui.eyebrow("Cart"), java.awt.BorderLayout.WEST);
        JButton clearOrders = new JButton("Open orders / clear");
        clearOrders.setFocusable(false);
        clearOrders.addActionListener(e -> showOpenOrders());
        cartHead.add(clearOrders, java.awt.BorderLayout.EAST);
        cartCard.add(cartHead, java.awt.BorderLayout.NORTH);

        com.myspazapos.pos.util.Ui.RoundedCard cartSurface = com.myspazapos.pos.util.Ui.card(new java.awt.BorderLayout());
        cartSurface.setBorder(new javax.swing.border.EmptyBorder(4, 4, 4, 4));
        cartSurface.add(scroll, java.awt.BorderLayout.CENTER);
        cartSurface.add(cartCard, java.awt.BorderLayout.NORTH);

        javax.swing.JPanel left = new javax.swing.JPanel(new java.awt.BorderLayout(0, 14));
        left.setOpaque(false);
        left.add(itemScanner1, java.awt.BorderLayout.NORTH);
        left.add(cartSurface, java.awt.BorderLayout.CENTER);

        // ---- right column: totals, payment, keypad ----
        javax.swing.JPanel right = new javax.swing.JPanel(new java.awt.BorderLayout(0, 12));
        right.setOpaque(false);
        right.setPreferredSize(new java.awt.Dimension(372, 100));
        right.add(cart11, java.awt.BorderLayout.CENTER);

        javax.swing.JPanel keypad = new javax.swing.JPanel(new java.awt.BorderLayout());
        keypad.setOpaque(false);
        keypad.setBorder(new javax.swing.border.EmptyBorder(4, 2, 0, 2));
        keypad.add(calculatorButtons, java.awt.BorderLayout.CENTER);
        right.add(keypad, java.awt.BorderLayout.SOUTH);

        javax.swing.JPanel body = new javax.swing.JPanel(new java.awt.BorderLayout(18, 0));
        body.setOpaque(false);
        body.setBorder(new javax.swing.border.EmptyBorder(16, 16, 16, 16));
        body.add(left, java.awt.BorderLayout.CENTER);
        body.add(right, java.awt.BorderLayout.EAST);

        jPanel1.setBackground(Brand.BG);
        jPanel1.setLayout(new java.awt.BorderLayout());
        jPanel1.add(header1, java.awt.BorderLayout.NORTH);
        jPanel1.add(body, java.awt.BorderLayout.CENTER);

        add(jPanel1, java.awt.BorderLayout.CENTER);
        jPanel2.setOpaque(false);
    }// </editor-fold>//GEN-END:initComponents


    // Variables declaration - do not modify//GEN-BEGIN:variables
    private com.myspazapos.pos.ui.payment.CalculatorButtons calculatorButtons;
    private com.myspazapos.pos.ui.cart.Cart1 cart11;
    private com.myspazapos.pos.ui.component.Header header1;
    private com.myspazapos.pos.ui.widget.ImageAvatar imageAvatar1;
    private com.myspazapos.pos.ui.component.ItemScanner itemScanner1;
    private javax.swing.JPanel itemsContainer;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JPanel jPanel2;
    private javax.swing.JScrollPane scroll;
    // End of variables declaration//GEN-END:variables
}
