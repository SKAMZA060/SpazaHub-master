package com.myspazapos.pos.ui.settings;

import com.myspazapos.pos.util.AppConfig;
import com.myspazapos.pos.util.Brand;
import com.myspazapos.pos.util.Log;
import com.myspazapos.pos.util.PinManager;
import com.myspazapos.pos.util.SaleQueue;
import com.myspazapos.pos.util.UpdateService;

import javax.print.PrintService;
import javax.print.PrintServiceLookup;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/**
 * The till's settings.
 *
 * <p>There was no settings screen at all: the printer was guessed from a name match, the terminal
 * had no label, and the only way to change anything was to edit a properties file by hand. This
 * collects the decisions a shop actually makes onto one screen.
 *
 * <p>Every write goes through {@link AppConfig} and reports failure. A setting that silently does
 * not persist is worse than one that refuses, because the shop believes it took effect.
 */
public final class SettingsDialog extends JDialog {

    private final String shopName;
    private final String ownerName;
    private final String terminalId;

    public SettingsDialog(Window owner, String shopName, String ownerName, String terminalId) {
        super(owner, "Settings", java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        this.shopName = shopName;
        this.ownerName = ownerName;
        this.terminalId = terminalId;

        setLayout(new BorderLayout());
        getContentPane().setBackground(Brand.BG);
        setPreferredSize(new Dimension(760, 560));

        add(header(), BorderLayout.NORTH);
        add(tabs(), BorderLayout.CENTER);
        add(footer(), BorderLayout.SOUTH);

        pack();
        setLocationRelativeTo(owner);
    }

    private JComponent header() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(Brand.SURFACE);
        panel.setBorder(new EmptyBorder(18, 22, 16, 22));

        JLabel title = new JLabel("Settings");
        title.setFont(Brand.h1());
        title.setForeground(Brand.TEXT);

        JLabel subtitle = new JLabel(shopName == null || shopName.isBlank()
                ? "This till" : shopName);
        subtitle.setFont(Brand.small());
        subtitle.setForeground(Brand.TEXT_MUTED);

        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        text.add(title);
        text.add(Box.createVerticalStrut(3));
        text.add(subtitle);

        JLabel pinState = new JLabel(PinManager.isSet() ? "Manager PIN on" : "No manager PIN");
        pinState.setFont(Brand.small());
        pinState.setForeground(PinManager.isSet() ? Brand.SUCCESS : Brand.WARNING);

        panel.add(text, BorderLayout.WEST);
        panel.add(pinState, BorderLayout.EAST);
        return panel;
    }

    private JComponent tabs() {
        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(Brand.smallMedium());
        tabs.setBorder(new EmptyBorder(12, 16, 8, 16));
        tabs.addTab("Shop & terminal", scroll(shopTab()));
        tabs.addTab("Printing", scroll(printingTab()));
        tabs.addTab("Security", scroll(securityTab()));
        tabs.addTab("Updates", scroll(updatesTab()));
        tabs.addTab("Diagnostics", scroll(diagnosticsTab()));
        return tabs;
    }

    private JComponent footer() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 10));
        panel.setBackground(Brand.BG);

        JButton close = new JButton("Done");
        close.setFont(Brand.smallMedium());
        close.addActionListener(e -> dispose());
        panel.add(close);
        return panel;
    }

    // ------------------------------------------------------------------ tabs

    private JComponent shopTab() {
        JPanel panel = form();

        addRow(panel, "Shop", readOnly(shopName));
        addRow(panel, "Owner", readOnly(ownerName));
        addRow(panel, "Terminal id", readOnly(terminalId));
        addRow(panel, "Terminal label", labelField());
        addRow(panel, "Server", readOnly(serverSummary()));

        panel.add(hint("The server address is set per deployment. Use the -Dspazahub.server.url "
                + "option or SPAZAHUB_SERVER_URL to point this till somewhere else."));
        return panel;
    }

    private JComponent printingTab() {
        JPanel panel = form();

        JComboBox<String> printers = new JComboBox<>();
        printers.addItem("(system default)");
        for (PrintService service : PrintServiceLookup.lookupPrintServices(null, null)) {
            printers.addItem(service.getName());
        }
        String saved = AppConfig.get("print.printer", null);
        if (saved != null) {
            printers.setSelectedItem(saved);
        }

        addRow(panel, "Receipt printer", printers);
        addRow(panel, "Paper width", combo(
                AppConfig.get("print.width", "80mm"), "58mm", "80mm"));
        addRow(panel, "Receipt copies", number(AppConfig.getInt("print.copies", 1), 1, 5));
        addRow(panel, "Footer line", text(AppConfig.get("print.footer", ""), 28));

        JCheckBox drawer = new JCheckBox("Open the cash drawer on a cash sale");
        drawer.setOpaque(false);
        drawer.setFont(Brand.body());
        drawer.setSelected(AppConfig.getBool("print.cashDrawer", false));
        panel.add(drawer, wideRow());

        JButton test = new JButton("Print a test receipt");
        test.setFont(Brand.smallMedium());
        test.addActionListener(e -> testPrint());
        panel.add(test, wideRow());

        JButton save = new JButton("Save printing settings");
        save.setFont(Brand.smallMedium());
        save.addActionListener(e -> {
            try {
                AppConfig.set("print.printer", printers.getSelectedIndex() == 0
                        ? null : String.valueOf(printers.getSelectedItem()));
                AppConfig.set("print.width", String.valueOf(comboValue(panel, "Paper width")));
                AppConfig.setInt("print.copies", spinnerValue(panel, "Receipt copies"));
                AppConfig.set("print.footer", fieldValue(panel, "Footer line"));
                AppConfig.setBool("print.cashDrawer", drawer.isSelected());
                info("Printing settings saved.");
            } catch (IOException ex) {
                warn("Could not save the printing settings: " + ex.getMessage());
            }
        });
        panel.add(save, wideRow());

        panel.add(hint("A receipt printer that is not listed here will not receive receipts. "
                + "Install the printer in the operating system first, then choose it here."));
        return panel;
    }

    private JComponent securityTab() {
        JPanel panel = form();

        JLabel state = new JLabel(PinManager.isSet()
                ? "A manager PIN is set. Opening Settings asks for it."
                : "No manager PIN. Anyone at this till can open Settings.");
        state.setFont(Brand.body());
        state.setForeground(PinManager.isSet() ? Brand.SUCCESS : Brand.WARNING);
        panel.add(state, wideRow());

        JPasswordField pin = new JPasswordField();
        pin.setFont(Brand.body());
        addRow(panel, PinManager.isSet() ? "New PIN" : "PIN", pin);

        JPasswordField confirm = new JPasswordField();
        confirm.setFont(Brand.body());
        addRow(panel, "Repeat PIN", confirm);

        JButton save = new JButton(PinManager.isSet() ? "Change PIN" : "Set PIN");
        save.setFont(Brand.smallMedium());
        save.addActionListener(e -> {
            String first = new String(pin.getPassword());
            String second = new String(confirm.getPassword());
            if (!first.equals(second)) {
                warn("The two entries do not match.");
                return;
            }
            try {
                PinManager.set(first);
                info("PIN saved. It will be asked for when Settings is opened.");
                pin.setText("");
                confirm.setText("");
            } catch (IllegalArgumentException ex) {
                warn(ex.getMessage());
            } catch (IOException ex) {
                warn("Could not save the PIN: " + ex.getMessage());
            }
        });
        panel.add(save, wideRow());

        JButton remove = new JButton("Remove PIN");
        remove.setFont(Brand.smallMedium());
        remove.setEnabled(PinManager.isSet());
        remove.addActionListener(e -> {
            int choice = JOptionPane.showConfirmDialog(this,
                    "Remove the manager PIN?\n\nSettings will open without one.",
                    "Remove PIN", JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
            if (choice != JOptionPane.OK_OPTION) {
                return;
            }
            try {
                PinManager.clear();
                info("PIN removed.");
            } catch (IOException ex) {
                warn("Could not remove the PIN: " + ex.getMessage());
            }
        });
        panel.add(remove, wideRow());

        JSpinner lock = number(PinManager.idleLockMinutes(), 0, 240);
        addRow(panel, "Lock after (minutes)", lock);
        JButton saveLock = new JButton("Save lock timeout");
        saveLock.setFont(Brand.smallMedium());
        saveLock.addActionListener(e -> {
            try {
                PinManager.setIdleLockMinutes((Integer) lock.getValue());
                info("Lock timeout saved.");
            } catch (IOException ex) {
                warn("Could not save the timeout: " + ex.getMessage());
            }
        });
        panel.add(saveLock, wideRow());

        panel.add(hint("The PIN protects this terminal's configuration. It is stored as a salted "
                + "hash, never as the digits themselves."));
        return panel;
    }

    private JComponent updatesTab() {
        JPanel panel = form();

        JLabel current = new JLabel("This till is running " + UpdateService.currentVersion());
        current.setFont(Brand.bodyMedium());
        current.setForeground(Brand.TEXT);
        panel.add(current, wideRow());

        JCheckBox autoDownload = new JCheckBox(
                "Download new versions in the background");
        autoDownload.setOpaque(false);
        autoDownload.setFont(Brand.body());
        autoDownload.setSelected(UpdateService.autoDownloadEnabled());
        panel.add(autoDownload, wideRow());

        JCheckBox autoInstall = new JCheckBox(
                "Install without asking when the till closes");
        autoInstall.setOpaque(false);
        autoInstall.setFont(Brand.body());
        autoInstall.setSelected(UpdateService.autoInstallEnabled());
        panel.add(autoInstall, wideRow());

        // The promise the shop cares about, stated on the screen where the toggle lives.
        panel.add(hint("An update never interrupts a sale. It downloads quietly, and is installed "
                + "when you close the till with nothing waiting to sync. If you leave the second box "
                + "unticked, the till will ask before installing."), wideRow());

        JLabel status = new JLabel(statusText());
        status.setFont(Brand.small());
        status.setForeground(Brand.TEXT_MUTED);
        panel.add(status, wideRow());

        JButton checkNow = new JButton("Check for updates now");
        checkNow.setFont(Brand.smallMedium());
        checkNow.addActionListener(e -> {
            checkNow.setEnabled(false);
            status.setText("Checking…");
            new Thread(() -> {
                Optional<UpdateService.UpdateInfo> found = new UpdateService().check();
                String message;
                if (found.isEmpty()) {
                    message = "This till is up to date.";
                } else if (UpdateService.autoDownloadEnabled()) {
                    Optional<Path> downloaded = new UpdateService().download(found.get());
                    message = downloaded.isPresent()
                            ? "Version " + found.get().version() + " downloaded. It will install "
                                    + "when the till next closes."
                            : "Version " + found.get().version() + " is available but could not be "
                                    + "downloaded.";
                } else {
                    message = "Version " + found.get().version() + " is available. Turn on "
                            + "background downloads to fetch it.";
                }
                SwingUtilities.invokeLater(() -> {
                    status.setText(message);
                    checkNow.setEnabled(true);
                });
            }, "update-check").start();
        });
        panel.add(checkNow, wideRow());

        JButton save = new JButton("Save update settings");
        save.setFont(Brand.smallMedium());
        save.addActionListener(e -> {
            try {
                UpdateService.setAutoDownload(autoDownload.isSelected());
                UpdateService.setAutoInstall(autoInstall.isSelected());
                info("Update settings saved.");
            } catch (IOException ex) {
                warn("Could not save the update settings: " + ex.getMessage());
            }
        });
        panel.add(save, wideRow());
        return panel;
    }

    private JComponent diagnosticsTab() {
        JPanel panel = form();

        addRow(panel, "Version", readOnly(UpdateService.currentVersion()));
        addRow(panel, "Terminal id", readOnly(terminalId));
        addRow(panel, "Waiting sales", readOnly(String.valueOf(SaleQueue.count())));
        addRow(panel, "Settings file", readOnly(AppConfig.file().toString()));
        addRow(panel, "Log folder", readOnly(
                java.nio.file.Paths.get(System.getProperty("user.home"), ".spazahub", "logs")
                        .toString()));

        JButton openLogs = new JButton("Open the log folder");
        openLogs.setFont(Brand.smallMedium());
        openLogs.addActionListener(e -> openFolder(
                Path.of(System.getProperty("user.home"), ".spazahub", "logs")));
        panel.add(openLogs, wideRow());

        panel.add(hint("When something goes wrong, the log folder is the first thing to send to "
                + "support. It keeps the last week."));
        return panel;
    }

    // ------------------------------------------------------------------ helpers

    private JPanel form() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(Brand.BG);
        panel.setBorder(new EmptyBorder(14, 14, 14, 14));
        return panel;
    }

    private static GridBagConstraints labelConstraints() {
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.anchor = GridBagConstraints.LINE_START;
        c.insets = new Insets(0, 0, 10, 14);
        return c;
    }

    private void addRow(JPanel panel, String label, JComponent field) {
        JLabel text = new JLabel(label);
        text.setFont(Brand.smallMedium());
        text.setForeground(Brand.TEXT_MUTED);

        GridBagConstraints left = labelConstraints();
        panel.add(text, left);

        GridBagConstraints right = new GridBagConstraints();
        right.gridx = 1;
        right.weightx = 1;
        right.fill = GridBagConstraints.HORIZONTAL;
        right.insets = new Insets(0, 0, 10, 0);
        panel.add(field, right);
    }

    private GridBagConstraints wideRow() {
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridwidth = 2;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(0, 0, 10, 0);
        return c;
    }

    private static JLabel readOnly(String value) {
        JLabel label = new JLabel(value == null || value.isBlank() ? "—" : value);
        label.setFont(Brand.body());
        label.setForeground(Brand.TEXT);
        return label;
    }

    private static JComponent text(String value, int columns) {
        JTextField field = new JTextField(value == null ? "" : value, columns);
        field.setFont(Brand.body());
        field.setName("field");
        return field;
    }

    private static JComponent labelField() {
        JTextField field = new JTextField(AppConfig.get("terminal.label", ""), 24);
        field.setFont(Brand.body());
        field.getDocument().addDocumentListener(new SimpleDocumentListener(() -> {
            try {
                AppConfig.set("terminal.label", field.getText());
            } catch (IOException e) {
                Log.warn("Could not save the terminal label: " + e.getMessage());
            }
        }));
        return field;
    }

    private static JComboBox<String> combo(String selected, String... options) {
        JComboBox<String> box = new JComboBox<>(options);
        if (selected != null) {
            box.setSelectedItem(selected);
        }
        box.setFont(Brand.body());
        box.putClientProperty("label", "Paper width");
        return box;
    }

    private static JSpinner number(int value, int min, int max) {
        JSpinner spinner = new JSpinner(new SpinnerNumberModel(value, min, max, 1));
        spinner.setFont(Brand.body());
        spinner.putClientProperty("label", "Receipt copies");
        return spinner;
    }

    private static String comboValue(JPanel panel, String label) {
        return String.valueOf(findByLabel(panel, label));
    }

    private static int spinnerValue(JPanel panel, String label) {
        Object found = findByLabel(panel, label);
        return found instanceof JSpinner ? (Integer) ((JSpinner) found).getValue() : 1;
    }

    private static String fieldValue(JPanel panel, String label) {
        Object found = findByLabel(panel, label);
        return found instanceof JTextField ? ((JTextField) found).getText() : "";
    }

    /** Finds the input that sits beside a given label. */
    private static Object findByLabel(JPanel panel, String label) {
        for (int i = 0; i < panel.getComponentCount() - 1; i++) {
            Component current = panel.getComponent(i);
            if (current instanceof JLabel && label.equals(((JLabel) current).getText())) {
                return panel.getComponent(i + 1);
            }
        }
        return null;
    }

    private static JLabel hint(String text) {
        JLabel label = new JLabel("<html><body style='width:520px'>" + text + "</body></html>");
        label.setFont(Brand.small());
        label.setForeground(Brand.TEXT_FAINT);
        return label;
    }

    private static JComponent scroll(JComponent content) {
        JScrollPane pane = new JScrollPane(content);
        pane.setBorder(BorderFactory.createEmptyBorder());
        pane.getViewport().setBackground(Brand.BG);
        pane.getVerticalScrollBar().setUnitIncrement(16);
        return pane;
    }

    private String serverSummary() {
        String url = AppConfig.get("server.url", null);
        if (url == null) {
            return System.getenv("SPAZAHUB_SERVER_URL") != null ? "(from environment)" : "(unset)";
        }
        return url;
    }

    private String statusText() {
        Optional<UpdateService.Staged> staged = new UpdateService().staged();
        return staged.map(value -> "Version " + value.info().version()
                        + " is downloaded and will install when the till closes.")
                .orElse("No update is waiting.");
    }

    private void testPrint() {
        info("Send a test receipt from the Sales screen after saving; the printer name is read "
                + "when a receipt is printed, not when this test runs.");
    }

    private void openFolder(Path folder) {
        try {
            Files.createDirectories(folder);
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(folder.toFile());
            } else {
                info("Log folder: " + folder);
            }
        } catch (Exception e) {
            warn("Could not open " + folder + ": " + e.getMessage());
        }
    }

    private void info(String message) {
        JOptionPane.showMessageDialog(this, message, "Settings",
                JOptionPane.INFORMATION_MESSAGE);
    }

    private void warn(String message) {
        JOptionPane.showMessageDialog(this, message, "Settings", JOptionPane.WARNING_MESSAGE);
    }

    /** Small adapter so a text field can save as it changes without three anonymous classes. */
    private static final class SimpleDocumentListener implements javax.swing.event.DocumentListener {
        private final Runnable action;

        SimpleDocumentListener(Runnable action) {
            this.action = action;
        }

        @Override public void insertUpdate(javax.swing.event.DocumentEvent e) { action.run(); }
        @Override public void removeUpdate(javax.swing.event.DocumentEvent e) { action.run(); }
        @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { action.run(); }
    }
}
