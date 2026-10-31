package com.myspazapos.pos.ui.modal;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.myspazapos.pos.service.PaymentGatewayService;
import com.myspazapos.pos.util.Brand;
import com.myspazapos.pos.util.PaymentSlipPrinter;
import com.myspazapos.pos.util.ShopProfile;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JTextField;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Frame;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Shows a payment QR code and waits for the gateway to confirm.
 *
 * <p>Closing this dialog without a payment cancels the intent server-side and reports a failure, so
 * a sale is never left looking paid. Confirmation comes from the server, never from the screen: the
 * dialog polls {@code GET /api/payments/intents/{id}} and stops at the first terminal state.
 */
public class QrPaymentDialog extends JDialog {

    private static final Logger LOG = Logger.getLogger(QrPaymentDialog.class.getName());
    private static final int POLL_INTERVAL_MS = 3000;
    private static final int QR_PIXELS = 260;

    public interface Listener {
        void onPaid(String provider);

        /** No money moved: expired, failed, or dismissed by the operator. */
        void onNotPaid(String reason);

        /**
         * An unsigned code was confirmed by hand, with the reason the cashier typed.
         *
         * <p>Separate from {@link #onPaid} because the two are not the same event: one is the
         * gateway vouching for a payment, the other is a person stating they looked. The sale ends
         * up paid either way, but only one of those is worth trusting twice.
         */
        default void onConfirmedByHand(String provider, String reason) {
            onPaid(provider);
        }

        /**
         * The code expired before it was scanned.
         *
         * <p>Return true when the caller has opened a fresh payment, so this dialog stays closed
         * instead of reporting a failure for a sale that is still in progress.
         */
        default boolean onExpired() {
            return false;
        }
    }

    private final PaymentGatewayService payments = new PaymentGatewayService();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final AtomicBoolean settled = new AtomicBoolean(false);

    private final long intentId;
    private final String provider;
    private final Listener listener;

    /** The live link, kept so the operator can print a pay slip on demand. */
    private volatile String paymentLink;
    private volatile long amountCents;

    private final JLabel qrLabel = new JLabel("", SwingConstants.CENTER);
    private final JLabel statusLabel = new JLabel("Waiting for payment…", SwingConstants.CENTER);
    private JButton printSlipButton;
    private Timer pollTimer;

    /**
     * True when the gateway never signed this code.
     *
     * <p>Everything about the flow changes: nothing will confirm itself, so the dialog must not
     * pretend to wait for a callback, and the sale can only be closed by the cashier saying so.
     */
    private volatile boolean unsigned;
    /** Set once the expiry timer has fired, so a late tap cannot confirm a dead code. */
    private volatile boolean expired;
    private JLabel unsignedBanner;
    private JButton confirmButton;
    private Timer expiryTimer;

    /**
     * @param intentId the intent the server is holding open
     * @param provider gateway id, used for the heading and the result callback
     */
    public QrPaymentDialog(Frame parent, long intentId, String provider, Listener listener) {
        super(parent, "Take payment", true);
        this.intentId = intentId;
        this.provider = provider;
        this.listener = listener;

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setResizable(false);
        buildUi();
        pack();
        setLocationRelativeTo(parent);

        loadAndStartPolling();
    }

    private void buildUi() {
        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(Brand.SURFACE);
        root.setBorder(BorderFactory.createEmptyBorder(24, 28, 20, 28));

        JLabel title = new JLabel("Scan to pay with "
                + PaymentGatewayService.displayName(provider));
        title.setFont(title.getFont().deriveFont(java.awt.Font.BOLD, 18f));
        title.setForeground(Brand.TEXT);
        title.setHorizontalAlignment(SwingConstants.CENTER);

        JLabel hint = new JLabel("Ask the customer to scan this with their phone");
        hint.setFont(hint.getFont().deriveFont(12f));
        hint.setForeground(Brand.TEXT_MUTED);
        hint.setHorizontalAlignment(SwingConstants.CENTER);

        JPanel header = new JPanel();
        header.setOpaque(false);
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        title.setAlignmentX(CENTER_ALIGNMENT);
        hint.setAlignmentX(CENTER_ALIGNMENT);
        header.add(title);
        header.add(Box.createVerticalStrut(4));
        header.add(hint);

        // A white plate keeps the code scannable regardless of the till theme.
        qrLabel.setOpaque(true);
        qrLabel.setBackground(Color.WHITE);
        qrLabel.setPreferredSize(new Dimension(QR_PIXELS + 24, QR_PIXELS + 24));
        qrLabel.setBorder(BorderFactory.createLineBorder(Brand.BORDER, 1));

        statusLabel.setForeground(Brand.PRIMARY);
        statusLabel.setFont(statusLabel.getFont().deriveFont(java.awt.Font.BOLD, 13f));

        JButton printSlip = new JButton("Print pay slip");
        printSlip.setFocusPainted(false);
        printSlip.setEnabled(false);
        printSlip.addActionListener(e -> printPaySlip());

        JButton cancel = new JButton("Cancel payment");
        cancel.setFocusPainted(false);
        cancel.addActionListener(e -> finishNotPaid("cancelled by the operator"));
        this.printSlipButton = printSlip;

        // Shown only for an unsigned code. It states the limitation rather than hiding it, because
        // the cashier is the verification step and cannot perform it without knowing that.
        unsignedBanner = new JLabel(
                "<html><div style='width:290px;text-align:center;'>"
                        + "<b>Unsigned QR mode</b><br/>"
                        + "This code was not signed by the gateway. The amount is not locked and "
                        + "nothing will confirm it automatically.<br/>"
                        + "Check that the customer's SnapScan screen shows the exact amount, "
                        + "then confirm below."
                        + "</div></html>", SwingConstants.CENTER);
        unsignedBanner.setForeground(new Color(0xC0, 0x7A, 0x0A));
        unsignedBanner.setVisible(false);

        confirmButton = new JButton("Confirm receipt matches");
        confirmButton.setFocusPainted(false);
        confirmButton.setVisible(false);
        confirmButton.addActionListener(e -> confirmByHand());

        JPanel centre = new JPanel();
        centre.setOpaque(false);
        centre.setLayout(new BoxLayout(centre, BoxLayout.Y_AXIS));
        qrLabel.setAlignmentX(CENTER_ALIGNMENT);
        statusLabel.setAlignmentX(CENTER_ALIGNMENT);
        unsignedBanner.setAlignmentX(CENTER_ALIGNMENT);
        confirmButton.setAlignmentX(CENTER_ALIGNMENT);
        printSlip.setAlignmentX(CENTER_ALIGNMENT);
        cancel.setAlignmentX(CENTER_ALIGNMENT);
        centre.add(qrLabel);
        centre.add(Box.createVerticalStrut(12));
        centre.add(statusLabel);
        centre.add(Box.createVerticalStrut(10));
        centre.add(unsignedBanner);
        centre.add(Box.createVerticalStrut(8));
        centre.add(confirmButton);
        centre.add(Box.createVerticalStrut(16));
        centre.add(printSlip);
        centre.add(Box.createVerticalStrut(8));
        centre.add(cancel);

        root.add(header, BorderLayout.NORTH);
        root.add(centre, BorderLayout.CENTER);
        setContentPane(root);
    }

    private void loadAndStartPolling() {
        executor.execute(() -> {
            try {
                PaymentGatewayService.Intent intent = payments.status(intentId);
                SwingUtilities.invokeLater(() -> {
                    if (intent == null || intent.qrPayload == null) {
                        finishNotPaid("the gateway returned no payment code");
                        return;
                    }
                    qrLabel.setIcon(new ImageIcon(renderQr(intent.qrPayload)));
                    paymentLink = intent.qrPayload;
                    amountCents = intent.amountCents;
                    if (printSlipButton != null) {
                        printSlipButton.setEnabled(true);
                    }
                    applyMode(intent);
                    startExpiryWatch(intent);
                });
            } catch (Exception e) {
                LOG.log(Level.WARNING, "Could not load payment intent " + intentId, e);
                SwingUtilities.invokeLater(
                        () -> finishNotPaid("could not reach the payment server"));
            }
        });
    }

    /**
     * Sets the dialog up for a signed or an unsigned code.
     *
     * <p>The difference is not cosmetic. A signed code confirms itself, so the dialog waits for the
     * gateway. An unsigned one never will, so waiting would leave the cashier staring at a dialog
     * that can only ever time out - and the sale would be marked unpaid even though the customer
     * had paid.
     */
    private void applyMode(PaymentGatewayService.Intent intent) {
        unsigned = !intent.qrSigned;
        if (!unsigned) {
            startPolling();
            return;
        }
        unsignedBanner.setVisible(true);
        confirmButton.setVisible(true);
        statusLabel.setText("Waiting for the customer to pay");
        statusLabel.setForeground(new Color(0xC0, 0x7A, 0x0A));
        pack();
    }

    /**
     * Watches for the code going stale, because nothing else will.
     *
     * <p>Polling a signed intent stops when it expires and the operator is told. An unsigned intent
     * is not polled, so without this the customer could pay a code that had already lapsed and the
     * cashier would have no idea the two no longer belonged together.
     */
    private void startExpiryWatch(PaymentGatewayService.Intent intent) {
        java.time.LocalDateTime deadline = parseExpiry(intent.expiresAt);
        if (deadline == null) {
            return;
        }
        long delayMs = java.time.Duration.between(java.time.LocalDateTime.now(), deadline).toMillis();
        if (delayMs <= 0) {
            markExpired();
            return;
        }
        expiryTimer = new Timer((int) Math.min(Integer.MAX_VALUE, delayMs), e -> markExpired());
        expiryTimer.setRepeats(false);
        expiryTimer.start();
    }

    private static java.time.LocalDateTime parseExpiry(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return java.time.LocalDateTime.parse(value);
        } catch (Exception e) {
            return null;
        }
    }

    private void markExpired() {
        if (settled.get() || expired) {
            return;
        }
        expired = true;
        stopPolling();
        if (confirmButton != null) {
            // A lapsed code must not be confirmable: the customer may have paid a different one.
            confirmButton.setEnabled(false);
        }
        statusLabel.setText("This code expired");
        statusLabel.setForeground(new Color(0xD0, 0x3A, 0x3A));
        if (unsignedBanner != null) {
            unsignedBanner.setText("<html><div style='width:290px;text-align:center;'>"
                    + "The payment code has expired. Check the customer's screen before taking "
                    + "payment again - do not confirm a sale against an expired code."
                    + "</div></html>");
        }
        int choice = JOptionPane.showOptionDialog(this,
                "This payment code has expired.\n\n"
                        + "Check the customer's SnapScan screen. If they have already paid, do not "
                        + "take the payment again - record it as paid instead.",
                "Code expired",
                JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null,
                new Object[]{"Start a new code", "Check the customer"}, "Start a new code");
        if (choice == 0 && listener != null && listener.onExpired()) {
            // The caller has opened a fresh payment for the same sale; this dialog is done.
            settled.set(true);
            dispose();
            return;
        }
        finishNotPaid("expired before it was paid");
    }

    /**
     * The cashier says the customer's screen matched.
     *
     * <p>Requires a typed reason. That is not friction for its own sake: the reason, the person and
     * the time are the only evidence that this sale was checked, and they are what an owner reads
     * when the day's takings do not add up.
     */
    private void confirmByHand() {
        if (expired || settled.get()) {
            return;
        }
        JTextField reasonField = new JTextField();
        JPanel prompt = new JPanel(new BorderLayout(0, 6));
        prompt.add(new JLabel("<html>What did you check? For example "
                + "<i>\"R25.99 on customer phone\"</i></html>"), BorderLayout.NORTH);
        prompt.add(reasonField, BorderLayout.CENTER);

        int choice = JOptionPane.showConfirmDialog(this, prompt,
                "Confirm receipt matches", JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.QUESTION_MESSAGE);
        if (choice != JOptionPane.OK_OPTION) {
            return;
        }
        String reason = reasonField.getText() == null ? "" : reasonField.getText().trim();
        if (reason.length() < 4) {
            JOptionPane.showMessageDialog(this,
                    "Type a short note about what you checked. It is stored with the sale.",
                    "A note is required", JOptionPane.WARNING_MESSAGE);
            return;
        }

        confirmButton.setEnabled(false);
        statusLabel.setText("Recording the payment…");
        executor.execute(() -> {
            try {
                PaymentGatewayService.Intent confirmed = payments.confirmManually(intentId, reason);
                SwingUtilities.invokeLater(() -> {
                    if (confirmed == null || !confirmed.isPaid()) {
                        statusLabel.setText("Could not record the payment");
                        confirmButton.setEnabled(true);
                        return;
                    }
                    settled.set(true);
                    stopPolling();
                    statusLabel.setText("Payment recorded");
                    if (listener != null) {
                        listener.onConfirmedByHand(provider, reason);
                    }
                    dispose();
                });
            } catch (Exception e) {
                LOG.log(Level.WARNING, "Could not confirm intent " + intentId + " by hand", e);
                SwingUtilities.invokeLater(() -> {
                    statusLabel.setText("Could not record the payment");
                    confirmButton.setEnabled(true);
                    JOptionPane.showMessageDialog(this,
                            "The payment was not recorded: " + e.getMessage()
                                    + "\n\nOnly the shop owner can confirm a payment.",
                            "Not recorded", JOptionPane.ERROR_MESSAGE);
                });
            }
        });
    }

    private void startPolling() {
        pollTimer = new Timer(POLL_INTERVAL_MS, e -> executor.execute(() -> {
            try {
                PaymentGatewayService.Intent intent = payments.status(intentId);
                SwingUtilities.invokeLater(() -> onPolled(intent));
            } catch (Exception ex) {
                // Keep waiting: a network blip must not cancel a payment the customer may be making.
                LOG.log(Level.FINE, "Poll failed for intent " + intentId, ex);
            }
        }));
        pollTimer.start();
    }

    private void onPolled(PaymentGatewayService.Intent intent) {
        if (intent == null || settled.get()) {
            return;
        }
        if (intent.isPaid()) {
            settled.set(true);
            stopPolling();
            statusLabel.setText("Payment received");
            if (listener != null) {
                listener.onPaid(intent.provider != null ? intent.provider : provider);
            }
            dispose();
            return;
        }
        if (intent.isTerminal()) {
            finishNotPaid(intent.failureReason != null
                    ? intent.failureReason
                    : "expired before it was paid");
        }
    }

    private void finishNotPaid(String reason) {
        if (settled.getAndSet(true)) {
            return;
        }
        stopPolling();
        executor.execute(() -> {
            try {
                payments.cancel(intentId);
            } catch (Exception ignored) {
                // Best effort: the intent expires on its own regardless.
            }
        });
        if (listener != null) {
            listener.onNotPaid(reason);
        }
        dispose();
    }

    /**
     * Prints an invitation the customer can take to their phone.
     *
     * <p>Separate from the receipt on purpose: this is printed while the money is still owed, so it
     * shows the amount due rather than a settled total.
     */
    private void printPaySlip() {
        String link = paymentLink;
        if (link == null || link.isBlank()) {
            return;
        }
        BigDecimal amount = BigDecimal.valueOf(amountCents, 2);
        new PaymentSlipPrinter(
                ShopProfile.shopName(), ShopProfile.address(), amount, link, provider).print();
    }

    private void stopPolling() {
        if (pollTimer != null) {
            pollTimer.stop();
        }
        if (expiryTimer != null) {
            expiryTimer.stop();
        }
    }

    @Override
    public void dispose() {
        stopPolling();
        executor.shutdownNow();
        super.dispose();
    }

    /** Renders the payload the server returned. The till never composes payment data itself. */
    private static BufferedImage renderQr(String payload) {
        try {
            Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
            hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
            hints.put(EncodeHintType.MARGIN, 1);
            var matrix = new QRCodeWriter()
                    .encode(payload, BarcodeFormat.QR_CODE, QR_PIXELS, QR_PIXELS, hints);

            BufferedImage image = new BufferedImage(
                    matrix.getWidth(), matrix.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D g = image.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
            for (int x = 0; x < matrix.getWidth(); x++) {
                for (int y = 0; y < matrix.getHeight(); y++) {
                    image.setRGB(x, y, matrix.get(x, y) ? Color.BLACK.getRGB() : Color.WHITE.getRGB());
                }
            }
            g.dispose();
            return image;
        } catch (WriterException e) {
            LOG.log(Level.WARNING, "Could not encode the payment QR", e);
            return new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
        }
    }
}
