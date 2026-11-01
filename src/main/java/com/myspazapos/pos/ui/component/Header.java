package com.myspazapos.pos.ui.component;

import com.myspazapos.pos.ui.widget.DotLabel;
import com.myspazapos.pos.util.Animation;
import com.myspazapos.pos.util.AppIcon;
import com.myspazapos.pos.util.Brand;
import com.myspazapos.pos.util.Ui;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * The terminal's top bar: who is signed in, which shop, and whether anything is waiting to sync.
 *
 * <p>A flat white strip with a hairline under it, rather than the previous coloured block, so the
 * eye lands on the cart and the total instead of the chrome.
 */
public class Header extends javax.swing.JPanel {

    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm · EEE dd MMM");

    private Timer timer;
    private JLabel shopTitle;
    private JLabel ownerName;
    private JLabel dateLabel;
    private JLabel shopLetter;
    private Ui.Pill syncPill;
    private String syncStatus;

    /** What to do when the till is asked to close. Set by the application, which knows how. */
    private Runnable onCloseTill;
    private JButton closeTillButton;
    /** Opens the settings screen. Hidden until the app wires it up. */
    private JButton settingsButton;
    /** Shown only when a verified update is waiting for the till to close. */
    private JButton updateButton;
    private Runnable onOpenSettings;
    private Runnable onInstallUpdate;

    public Header() {
        build();
        updateDateTime();
        startClock();
    }

    private void build() {
        setOpaque(true);
        setBackground(Brand.SURFACE);
        setLayout(new BorderLayout());
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Brand.BORDER),
                new EmptyBorderish()));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        left.setOpaque(false);

        JLabel mark = new JLabel();
        mark.setIcon(AppIcon.icon(30));
        left.add(mark);

        JPanel names = new JPanel();
        names.setOpaque(false);
        names.setLayout(new BoxLayout(names, BoxLayout.Y_AXIS));

        shopTitle = new JLabel("MySpazaPOS");
        shopTitle.setFont(Brand.font(Font.BOLD, 15));
        shopTitle.setForeground(Brand.TEXT);

        ownerName = new JLabel(" ");
        ownerName.setFont(Brand.small());
        ownerName.setForeground(Brand.TEXT_MUTED);

        names.add(shopTitle);
        names.add(Box.createVerticalStrut(2));
        names.add(ownerName);
        left.add(names);

        // Kept for form compatibility; no longer painted as a coloured badge.
        shopLetter = new JLabel("");
        shopLetter.setVisible(false);
        left.add(shopLetter);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        right.setOpaque(false);

        syncPill = new Ui.Pill("", Brand.WARNING_DIM, Brand.WARNING);
        syncPill.setVisible(false);
        right.add(syncPill);

        dateLabel = new JLabel();
        dateLabel.setFont(Brand.small());
        dateLabel.setForeground(Brand.TEXT_MUTED);
        right.add(dateLabel);

        // The window is undecorated, so there is no title bar and no close button. Without this
        // there was no visible way to shut the till down at all - staff had to know about Alt+F4,
        // and nothing flushed the pending-sales queue on the way out.
        closeTillButton = new JButton("Close till");
        closeTillButton.setFocusable(false);
        closeTillButton.setToolTipText("Send any waiting sales, then close MySpazaPOS");
        closeTillButton.setFont(Brand.font(Font.PLAIN, 12));
        closeTillButton.setForeground(Brand.TEXT_MUTED);
        closeTillButton.setBackground(Brand.SURFACE);
        closeTillButton.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Brand.BORDER, 1),
                new EmptyBorderish()));
        closeTillButton.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        closeTillButton.addActionListener(e -> {
            if (onCloseTill != null) {
                onCloseTill.run();
            }
        });
        right.add(closeTillButton);

        settingsButton = new JButton("Settings");
        settingsButton.setFocusable(false);
        settingsButton.setToolTipText("Printing, security, updates and diagnostics");
        styleSecondary(settingsButton);
        settingsButton.setVisible(false);
        settingsButton.addActionListener(e -> {
            if (onOpenSettings != null) {
                onOpenSettings.run();
            }
        });
        right.add(settingsButton);

        updateButton = new JButton("Update ready");
        updateButton.setFocusable(false);
        updateButton.setToolTipText("A verified update will install when the till closes");
        updateButton.setFont(Brand.font(Font.BOLD, 11));
        updateButton.setForeground(Brand.ON_ACCENT);
        updateButton.setBackground(Brand.LIME);
        updateButton.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Brand.PRIMARY, 1),
                new javax.swing.border.EmptyBorder(7, 11, 7, 11)));
        updateButton.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        updateButton.setVisible(false);
        updateButton.addActionListener(e -> {
            if (onInstallUpdate != null) {
                onInstallUpdate.run();
            }
        });
        right.add(updateButton);

        add(left, BorderLayout.WEST);
        add(right, BorderLayout.EAST);
    }

    private static void styleSecondary(JButton button) {
        button.setFont(Brand.font(Font.PLAIN, 12));
        button.setForeground(Brand.TEXT_MUTED);
        button.setBackground(Brand.SURFACE);
        button.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Brand.BORDER, 1), new EmptyBorderish()));
        button.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
    }

    /** Wires the Settings button. Passing null hides it. */
    public void setOnOpenSettings(Runnable action) {
        this.onOpenSettings = action;
        if (settingsButton != null) {
            settingsButton.setVisible(action != null);
            revalidate();
        }
    }

    /**
     * Shows the update chip and wires what pressing it does.
     *
     * @param label e.g. "Update 1.1.0 ready", or null to hide the chip
     */
    public void setUpdateReady(String label, Runnable onInstall) {
        this.onInstallUpdate = onInstall;
        if (updateButton == null) {
            return;
        }
        if (label == null || label.isBlank()) {
            updateButton.setVisible(false);
        } else {
            updateButton.setText(label);
            updateButton.setToolTipText("Installs when the till closes, after any waiting sales "
                    + "have been sent. Click for details.");
            updateButton.setVisible(true);
        }
        revalidate();
    }

    /** Padding kept in a named type so the border compound stays readable. */
    private static final class EmptyBorderish extends javax.swing.border.EmptyBorder {
        EmptyBorderish() {
            super(12, 18, 12, 18);
        }
    }

    private void updateDateTime() {
        dateLabel.setText(LocalDateTime.now().format(CLOCK));
    }

    private void startClock() {
        timer = new Timer(30_000, e -> updateDateTime());
        timer.start();
    }

    /**
     * Shows or clears the "waiting to sync" chip.
     *
     * @param status e.g. "3 pending sync", or null to hide it
     */
    public void setSyncStatus(String status) {
        this.syncStatus = status;
        if (status == null || status.isBlank()) {
            syncPill.setVisible(false);
            return;
        }
        syncPill.setText(status);
        syncPill.setFill(Brand.WARNING_DIM);
        syncPill.setForeground(Brand.WARNING);
        syncPill.setVisible(true);
        revalidate();
    }

    /** Wires the "Close till" button. Passing null hides it. */
    public void setOnCloseTill(Runnable action) {
        this.onCloseTill = action;
        if (closeTillButton != null) {
            closeTillButton.setVisible(action != null);
            revalidate();
        }
    }

    public void setShopDetails(String shopName, String ownerName) {
        shopTitle.setText(shopName == null || shopName.isBlank() ? "MySpazaPOS" : shopName);
        this.ownerName.setText(ownerName == null || ownerName.isBlank() ? " " : ownerName);
    }

    @Override
    public void removeNotify() {
        super.removeNotify();
        if (timer != null) {
            timer.stop();
        }
    }

    // ---- form-generated setters, retained so older call sites still compile ----------
    public void setLbOwnerName(DotLabel label) {
        if (label != null && label.getText() != null) {
            ownerName.setText(label.getText());
        }
    }

    public void setLbShopLetter(JLabel label) {
        if (label != null) {
            shopLetter.setText(label.getText());
        }
    }

    public void setLbShopTitle(JLabel label) {
        if (label != null) {
            shopTitle.setText(label.getText());
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setColor(Brand.SURFACE);
            g2.fillRect(0, 0, getWidth(), getHeight());
        } finally {
            g2.dispose();
        }
        super.paintComponent(g);
    }

    /** Renders at a fixed, comfortable height regardless of the form's preferred size. */
    @Override
    public Dimension getPreferredSize() {
        Dimension size = super.getPreferredSize();
        return new Dimension(size.width, Math.max(64, size.height));
    }
}
