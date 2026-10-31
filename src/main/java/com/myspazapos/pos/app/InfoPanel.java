package com.myspazapos.pos.app;

import com.myspazapos.pos.util.Log;

import com.myspazapos.pos.util.Animation;
import com.myspazapos.pos.util.AppIcon;
import com.myspazapos.pos.util.Brand;
import com.myspazapos.pos.util.LicenseManager;
import com.myspazapos.pos.util.ThemeSupport;
import com.myspazapos.pos.util.Ui;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Window;

/**
 * Confirms the shop the licence belongs to before the till opens.
 *
 * <p>This is the one screen where a shopkeeper checks that we have their details right, so it is
 * built as a summary card rather than a label grid: the shop name first, the details in readable
 * pairs, the licence state as a coloured chip, and a single primary action. The previous version
 * scattered labels across the panel, drew an oversized arrow, and printed a strip of other
 * companies' brand names across the bottom - which read as endorsement we do not have.
 */
public class InfoPanel extends javax.swing.JPanel {

    private String currentKeyToSave;
    private int currentOwnerIdToSave = -1;
    private String currentExpiry;
    private boolean currentActive;
    private String currentEmail;
    private String currentToken;

    private JLabel ownerValue;
    private JLabel provinceValue;
    private JLabel cityValue;
    private JLabel salesValue;
    private JLabel planValue;
    private JLabel expiryValue;
    private Ui.Pill statusPill;

    // Kept as fields because the licence-save path and the status update both read them.
    private JLabel cmdShop;
    private JLabel cmdStatus;
    private com.myspazapos.pos.ui.widget.Button cmdYes;

    public InfoPanel() {
        build();
        setPreferredSize(new Dimension(806, 513));
    }

    private void build() {
        setBackground(Brand.BG);
        setLayout(new java.awt.GridBagLayout());

        Ui.RoundedCard card = Ui.card(null);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(new EmptyBorder(26, 30, 26, 30));
        card.setPreferredSize(new Dimension(600, 430));

        // ---- header ----
        JPanel header = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        header.setOpaque(false);
        header.setAlignmentX(LEFT_ALIGNMENT);

        JLabel mark = new JLabel(AppIcon.icon(42));
        JPanel headText = new JPanel();
        headText.setOpaque(false);
        headText.setLayout(new BoxLayout(headText, BoxLayout.Y_AXIS));

        JLabel question = new JLabel("Is this your shop?");
        question.setFont(Brand.h1());
        question.setForeground(Brand.TEXT);

        JLabel hint = new JLabel("Check these details match your licence before you continue.");
        hint.setFont(Brand.small());
        hint.setForeground(Brand.TEXT_MUTED);

        headText.add(question);
        headText.add(Box.createVerticalStrut(3));
        headText.add(hint);

        header.add(mark);
        header.add(headText);
        card.add(header);

        card.add(Box.createVerticalStrut(20));

        JLabel shopName = new JLabel(" ");
        shopName.setFont(Brand.font(Font.BOLD, 26));
        shopName.setForeground(Brand.TEXT);
        shopName.setAlignmentX(LEFT_ALIGNMENT);
        cmdShop = shopName;
        card.add(cmdShop);

        card.add(Box.createVerticalStrut(16));
        card.add(Ui.divider());
        card.add(Box.createVerticalStrut(18));

        // ---- details: two columns of caption/value pairs ----
        JPanel grid = new JPanel(new GridLayout(3, 2, 28, 14));
        grid.setOpaque(false);
        grid.setAlignmentX(LEFT_ALIGNMENT);

        ownerValue = valueLabel();
        provinceValue = valueLabel();
        cityValue = valueLabel();
        salesValue = valueLabel();
        planValue = valueLabel();
        expiryValue = valueLabel();

        grid.add(field("Owner", ownerValue));
        grid.add(field("Province", provinceValue));
        grid.add(field("City", cityValue));
        grid.add(field("Monthly sales", salesValue));
        grid.add(field("Licence", planValue));
        grid.add(field("Expires", expiryValue));

        card.add(grid);
        card.add(Box.createVerticalStrut(18));

        // ---- licence state ----
        JPanel statusRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        statusRow.setOpaque(false);
        statusRow.setAlignmentX(LEFT_ALIGNMENT);
        statusPill = new Ui.Pill("Checking…", Brand.SURFACE_ALT, Brand.TEXT_MUTED);
        cmdStatus = statusPill;
        statusRow.add(statusPill);
        card.add(statusRow);

        card.add(Box.createVerticalGlue());

        // ---- actions ----
        cmdYes = new com.myspazapos.pos.ui.widget.Button();
        cmdYes.setText("Yes, continue");
        cmdYes.setFont(Brand.font(Font.BOLD, 14));
        cmdYes.setBackground(Brand.PRIMARY);
        cmdYes.setForeground(Brand.ON_PRIMARY);
        cmdYes.setAlignmentX(LEFT_ALIGNMENT);
        cmdYes.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
        cmdYes.setPreferredSize(new Dimension(200, 46));
        cmdYes.addActionListener(this::cmdYesActionPerformed);
        card.add(cmdYes);

        card.add(Box.createVerticalStrut(10));

        JLabel useOtherKey = new JLabel("Use a different licence key");
        useOtherKey.setFont(Brand.smallMedium());
        useOtherKey.setForeground(Brand.TEXT_MUTED);
        useOtherKey.setAlignmentX(LEFT_ALIGNMENT);
        useOtherKey.setHorizontalAlignment(SwingConstants.CENTER);
        useOtherKey.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        useOtherKey.setBorder(new EmptyBorder(6, 0, 0, 0));
        useOtherKey.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                useDifferentKey();
            }
        });
        card.add(useOtherKey);

        add(card);
    }

    private JLabel valueLabel() {
        JLabel label = new JLabel("—");
        label.setFont(Brand.bodyMedium());
        label.setForeground(Brand.TEXT);
        return label;
    }

    /** A caption stacked above its value, so long values have room to breathe. */
    private JPanel field(String caption, JLabel value) {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));

        JLabel name = Ui.eyebrow(caption);
        name.setAlignmentX(LEFT_ALIGNMENT);
        value.setAlignmentX(LEFT_ALIGNMENT);

        panel.add(name);
        panel.add(Box.createVerticalStrut(4));
        panel.add(value);
        return panel;
    }

    // ---- data -----------------------------------------------------------------

    public void setLicenseKeyAndOwnerId(String key, int ownerId) {
        this.currentKeyToSave = key;
        this.currentOwnerIdToSave = ownerId;
    }

    public void setLicenseFullData(String key, int ownerId, String expiry,
                                   boolean active, String email, String token) {
        this.currentKeyToSave = key;
        this.currentOwnerIdToSave = ownerId;
        this.currentExpiry = expiry;
        this.currentActive = active;
        this.currentEmail = email;
        this.currentToken = token;
    }

    public void setShopDetails(String owner, String shop, String city, String province,
                               String plan, String status, String sales, String expiry) {
        cmdShop.setText(orDash(shop));
        ownerValue.setText(orDash(owner));
        cityValue.setText(orDash(city));
        provinceValue.setText(orDash(province));
        salesValue.setText(orDash(sales));
        planValue.setText(planLabel(plan));
        expiryValue.setText(orDash(expiry));

        boolean active = status != null && ("active".equalsIgnoreCase(status) || "lifetime".equalsIgnoreCase(status));
        statusPill.setText(active ? "Licence active" : "Licence inactive");
        statusPill.setFill(active ? Brand.SUCCESS_DIM : Brand.DANGER_DIM);
        statusPill.setForeground(active ? Brand.SUCCESS : Brand.DANGER);

        revalidate();
        repaint();
    }

    private static String orDash(String value) {
        return value == null || value.isBlank() ? "—" : value;
    }

    /** "business" reads as a tier, not a word, to a shopkeeper. */
    private static String planLabel(String plan) {
        if (plan == null || plan.isBlank()) {
            return "—";
        }
        return switch (plan.trim().toLowerCase()) {
            case "business" -> "Business";
            case "premium" -> "Premium";
            case "enterprise" -> "Enterprise";
            case "free" -> "Free";
            case "lifetime" -> "Lifetime";
            default -> Character.toUpperCase(plan.charAt(0)) + plan.substring(1);
        };
    }

    // ---- navigation -----------------------------------------------------------

    public void Dasboard() {
        MainApplication app = new MainApplication();
        Window cmdWindow = SwingUtilities.getWindowAncestor(this);
        if (cmdWindow instanceof JFrame frame) {
            frame.getContentPane().removeAll();
            frame.getContentPane().add(app);
            ThemeSupport.apply(app);
            frame.setExtendedState(JFrame.MAXIMIZED_BOTH);
            frame.revalidate();
            frame.repaint();
            SwingUtilities.invokeLater(() -> Animation.reveal(app));
        }
    }

    /** Drops the saved licence and returns to the activation screen. */
    private void useDifferentKey() {
        try {
            LicenseManager.clearLicense();
        } catch (Exception e) {
            Log.info("⚠️ Could not clear the licence file: " + e.getMessage());
        }
        Window window = SwingUtilities.getWindowAncestor(this);
        if (window instanceof JFrame frame) {
            Onboarding onboarding = new Onboarding();
            frame.getContentPane().removeAll();
            frame.getContentPane().add(onboarding);
            ThemeSupport.apply(onboarding);
            frame.revalidate();
            frame.repaint();
            SwingUtilities.invokeLater(() -> Animation.reveal(onboarding));
        }
    }

    private void cmdYesActionPerformed(java.awt.event.ActionEvent evt) {
        try {
            String owner = ownerValue.getText();
            String shop = cmdShop.getText();
            if (currentKeyToSave != null && currentOwnerIdToSave != -1) {
                LicenseManager.saveLicenseData(currentKeyToSave, owner, shop,
                        currentOwnerIdToSave, currentEmail,
                        currentExpiry, currentActive, currentToken);
            }
            Dasboard();
        } catch (Exception e) {
            e.printStackTrace(System.err);
            raven.toast.Notifications.getInstance().show(raven.toast.Notifications.Type.ERROR,
                    "Could not save session: " + e.getMessage());
        }
    }
}
