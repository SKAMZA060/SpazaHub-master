/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/GUIForms/JPanel.java to edit this template
 */
package com.myspazapos.pos.app;

import com.myspazapos.pos.util.Log;

import com.myspazapos.pos.util.Brand;

import com.myspazapos.pos.util.ThemeSupport;

import com.myspazapos.pos.util.Animation;
import com.myspazapos.pos.util.ApiClient;
import com.myspazapos.pos.util.ShopProfile;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.stream.JsonReader;
import java.awt.Dimension;
import java.awt.Window;
import java.io.IOException;
import java.io.StringReader;
import java.util.Map;
import javax.swing.JFrame;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import okhttp3.Response;
import raven.toast.Notifications;

/**
 *
 * @author kamogelo-sekati
 */
public class Onboarding extends javax.swing.JPanel {

    /**
     * Creates new form Onboarding
     */
    
    private final InfoPanel information;
    private ApiClient apiClient;
    /** Non-null while a verification is in flight; also restores the button's label. */
    private String verifyButtonText;
    /** Animated brand graphic on the activation screen. */
    private com.myspazapos.pos.ui.component.LicenseIllustration licenseIllustration;

    public Onboarding() {
        initComponents();
        setPreferredSize(new java.awt.Dimension(868, 479));
        
        apiClient = ApiClient.getInstance();
        information = new InfoPanel();
    }

    /** Opens the deployment's own help page; the button was previously inert. */
    private void openSupportPage() {
        String origin = ApiClient.getInstance().getServerOrigin();
        if (origin == null) {
            Notifications.getInstance().show(Notifications.Type.WARNING,
                    "Support is unavailable: no server configured.");
            return;
        }
        String url = origin + "/help/support-call";
        try {
            if (java.awt.Desktop.isDesktopSupported()
                    && java.awt.Desktop.getDesktop().isSupported(java.awt.Desktop.Action.BROWSE)) {
                java.awt.Desktop.getDesktop().browse(java.net.URI.create(url));
            } else {
                Notifications.getInstance().show(Notifications.Type.INFO, "Open " + url);
            }
        } catch (Exception e) {
            Notifications.getInstance().show(Notifications.Type.ERROR,
                    "Could not open the support page: " + e.getMessage());
        }
    }

    private String CollectLicense(JTextField field) {
        return field.getText().trim().toUpperCase();
    }

    private void PerfomSwitch() {
        Window cmdWindow = SwingUtilities.getWindowAncestor(this);
        if (cmdWindow instanceof JFrame frame) {
            frame.getContentPane().removeAll();
            frame.setSize(new Dimension(806, 518));
            frame.getContentPane().add(information);
            ThemeSupport.apply(information);
            frame.revalidate();
            frame.repaint();
            frame.setLocationRelativeTo(null);
            frame.pack();
            // Reveal once the new screen is laid out, so the swap reads as a transition and not a cut.
            SwingUtilities.invokeLater(() -> Animation.reveal(frame));
        }
    }

    /**
     * Applies a verified licence to the session and the UI.
     *
     * <p>Split out of the network path so the caller can run the lookups off the event thread and
     * come back here with the result.
     */
    private void applyVerifiedLicense(String licenseKey, Map<String, String> info, String apiToken) {
        // Remember the key so an expired token can be re-issued without asking for it again.
        ApiClient.getInstance().setLicenseKey(licenseKey);

        // The shop's own contact details, for the receipt. Printers used to carry a hardcoded
        // address and phone number, so every shop's customers got one shop's details.
        Map<String, String> shopDetails = new java.util.HashMap<>();
        shopDetails.put("shopName", info.get("shop"));
        shopDetails.put("owner", info.get("owner"));
        shopDetails.put("city", info.get("city"));
        shopDetails.put("province", info.get("province"));
        shopDetails.put("address", info.get("shopAddress"));
        shopDetails.put("phone", info.get("shopPhone"));
        ShopProfile.save(shopDetails);

        int ownerId = -1;
        try {
            ownerId = Integer.parseInt(info.get("owner_id"));
        } catch (NumberFormatException ignored) {
        }

        String expiry = info.get("expiry_date");
        boolean active = "Active".equalsIgnoreCase(info.get("status"));
        String email = info.get("email");

        if (apiToken != null) {
            ApiClient.getInstance().setToken(apiToken);
        }

        information.setShopDetails(
            info.get("owner"), info.get("shop"), info.get("city"),
            info.get("province"), info.get("plan"), info.get("status"),
            info.get("sales"), expiry
        );

        information.setLicenseFullData(licenseKey, ownerId, expiry, active, email, apiToken);

        Notifications.getInstance().show(Notifications.Type.SUCCESS,
                                         Notifications.Location.TOP_CENTER, "Key Verified!");
    }

private String getApiTokenFromLicense(String licenseKey) {
    try {
        JsonObject json = new JsonObject();
        json.addProperty("licenseKey", licenseKey);
        // Use public method – no token needed
        String response = apiClient.postRawPublic("/auth/token", json.toString());
        JsonObject result = JsonParser.parseString(response).getAsJsonObject();
        if (result.has("token")) {
            return result.get("token").getAsString();
        }
        return null;
    } catch (Exception e) {
        Log.error("Unexpected failure", e);
        return null;
    }
}

    /** Reads a field the server may omit or send as null. */
    private static String optionalString(JsonObject object, String key) {
        if (object == null || !object.has(key) || object.get(key).isJsonNull()) {
            return null;
        }
        return object.get(key).getAsString();
    }

    /**
     * Calls the backend API to verify the license key.
     * Returns a Map with license details, or null if invalid.
     */
   private Map<String, String> verifyLicenseWithApi(String licenseKey) throws IOException {    try {
        JsonObject json = new JsonObject();
        json.addProperty("licenseKey", licenseKey);
        String response = apiClient.postRawPublic("/license/verify", json.toString());

        Log.info("Raw response: " + response);
        if (response == null || response.trim().isEmpty()) {
            Log.warn("Empty response from server");
            return null;
        }

        JsonReader reader = new JsonReader(new StringReader(response));
        reader.setLenient(true);
        JsonObject result = JsonParser.parseReader(reader).getAsJsonObject();

        if (result.has("valid") && result.get("valid").getAsBoolean()) {
            JsonObject data = result.getAsJsonObject("data");
            Map<String, String> info = new java.util.HashMap<>();
            info.put("owner_id", data.get("ownerId").getAsString());
            info.put("owner", data.get("ownerName").getAsString());
            info.put("shop", data.get("shopName").getAsString());
            info.put("city", data.get("city").getAsString());
            info.put("province", data.get("province").getAsString());
            info.put("plan", data.get("plan").getAsString());
            info.put("status", data.get("status").getAsString());
            info.put("sales", data.get("salesVolume").getAsString());
            info.put("expiry_date", data.get("expiryDate").getAsString());
            info.put("email", data.get("email").getAsString());
            // Optional: older servers do not send these, and the owner may not have filled them in.
            info.put("shopAddress", optionalString(data, "shopAddress"));
            info.put("shopPhone", optionalString(data, "shopPhone"));
            return info;
        } else {
            if (result.has("error")) {
                Log.warn("Server error: " + result.get("error").getAsString());
            }
            return null;
        }
    } catch (Exception e) {
        Log.error("Unexpected failure", e);
        Log.warn("Error parsing response: " + e.getMessage());
        return null;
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

        jProgressBar1 = new javax.swing.JProgressBar();
        jPanel1 = new javax.swing.JPanel();
        jPanel2 = new javax.swing.JPanel();
        jLabel1 = new javax.swing.JLabel();
        jTextPane1 = new javax.swing.JTextPane();
        imageAvatar1 = new com.myspazapos.pos.ui.widget.ImageAvatar();
        jLabel2 = new javax.swing.JLabel();
        jLabel3 = new javax.swing.JLabel();
        jPanel3 = new javax.swing.JPanel();
        jLabel4 = new javax.swing.JLabel();
        jTextPane2 = new javax.swing.JTextPane();
        jLabel5 = new javax.swing.JLabel();
        cmdKeyField = new com.myspazapos.pos.ui.widget.MyTextField();
        cmdVerify = new com.myspazapos.pos.ui.widget.Button();
        jLabel6 = new javax.swing.JLabel();
        buttonMenu1 = new com.myspazapos.pos.ui.widget.ButtonMenu();
        jLabel7 = new javax.swing.JLabel();

        jPanel1.setBackground(Brand.BG2);

        jPanel2.setBackground(Brand.BG3);

        jLabel1.setFont(com.myspazapos.pos.util.Brand.small());
        jLabel1.setForeground(Brand.TEXT_MUTED);
        jLabel1.setText(" Activate your PoS - Access Resources - Improve your shop");

        jTextPane1.setEditable(false);
        jTextPane1.setBackground(Brand.BG3);
        jTextPane1.setFont(com.myspazapos.pos.util.Brand.font(java.awt.Font.BOLD, 26));
        jTextPane1.setForeground(Brand.TEXT);
        jTextPane1.setAlignmentX(javax.swing.JComponent.CENTER_ALIGNMENT);
        jTextPane1.setText("Keep your key safe.\nDo not share it.");
        jTextPane1.setFocusable(false);
        jTextPane1.setOpaque(false);

        imageAvatar1.setIcon(com.myspazapos.pos.util.AppIcon.icon(56)); // brand mark

        jLabel2.setFont(com.myspazapos.pos.util.Brand.display());
        jLabel2.setForeground(com.myspazapos.pos.util.Brand.TEXT);
        jLabel2.setText("MySpazaPOS");

        jLabel3.setFont(com.myspazapos.pos.util.Brand.small());
        jLabel3.setForeground(Brand.TEXT_MUTED);
        jLabel3.setText("Simplify your hustle. Secure your bag.");

        // ---- right panel: brand header, illustration, caption ----
        // The old GroupLayout pushed the caption to the bottom and left a large void in between.
        // The illustration now occupies that space and the caption sits under it as a footer note.
        licenseIllustration = new com.myspazapos.pos.ui.component.LicenseIllustration();

        javax.swing.JPanel brandRow = new javax.swing.JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 10, 0));
        brandRow.setOpaque(false);

        javax.swing.JPanel brandText = new javax.swing.JPanel();
        brandText.setOpaque(false);
        brandText.setLayout(new javax.swing.BoxLayout(brandText, javax.swing.BoxLayout.Y_AXIS));
        brandText.add(jLabel2);
        brandText.add(javax.swing.Box.createVerticalStrut(3));
        brandText.add(jLabel3);

        imageAvatar1.setPreferredSize(new java.awt.Dimension(44, 44));
        brandRow.add(imageAvatar1);
        brandRow.add(brandText);

        javax.swing.JPanel footer = new javax.swing.JPanel();
        footer.setOpaque(false);
        footer.setLayout(new javax.swing.BoxLayout(footer, javax.swing.BoxLayout.Y_AXIS));

        jTextPane1.setAlignmentX(javax.swing.JComponent.CENTER_ALIGNMENT);
        jLabel1.setAlignmentX(javax.swing.JComponent.CENTER_ALIGNMENT);
        jTextPane1.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, 64));
        jLabel1.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        jLabel1.setAlignmentX(javax.swing.JComponent.CENTER_ALIGNMENT);

        footer.add(jTextPane1);
        footer.add(javax.swing.Box.createVerticalStrut(10));
        footer.add(jLabel1);

        // BorderLayout hands the illustration all the space between the header and the footer;
        // GridBagLayout sized it to 1x1 and it never drew.
        javax.swing.JPanel centre = new javax.swing.JPanel(new java.awt.BorderLayout());
        centre.setOpaque(false);
        centre.add(licenseIllustration, java.awt.BorderLayout.CENTER);

        javax.swing.JPanel brandWrap = new javax.swing.JPanel(new java.awt.BorderLayout());
        brandWrap.setOpaque(false);
        brandWrap.setBorder(new javax.swing.border.EmptyBorder(22, 22, 0, 22));
        brandWrap.add(brandRow, java.awt.BorderLayout.CENTER);

        javax.swing.JPanel footerWrap = new javax.swing.JPanel(new java.awt.BorderLayout());
        footerWrap.setOpaque(false);
        footerWrap.setBorder(new javax.swing.border.EmptyBorder(0, 30, 22, 30));
        footerWrap.add(footer, java.awt.BorderLayout.CENTER);

        jPanel2.setLayout(new java.awt.BorderLayout());
        jPanel2.setBorder(null);
        jPanel2.add(brandWrap, java.awt.BorderLayout.NORTH);
        jPanel2.add(centre, java.awt.BorderLayout.CENTER);
        jPanel2.add(footerWrap, java.awt.BorderLayout.SOUTH);

        jPanel3.setBackground(Brand.BG2);

        jLabel4.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        jLabel4.setIcon(new javax.swing.ImageIcon(getClass().getResource("/images/key_24dp_000000_FILL0_wght400_GRAD0_opsz24.png"))); // NOI18N

        jTextPane2.setEditable(false);
        jTextPane2.setFont(com.myspazapos.pos.util.Brand.body());
        jTextPane2.setForeground(com.myspazapos.pos.util.Brand.TEXT_MUTED);
        jTextPane2.setText("Use the key from your inbox.");
        jTextPane2.setFocusable(false);
        jTextPane2.setOpaque(false);

        jLabel5.setFont(com.myspazapos.pos.util.Brand.smallMedium());
        jLabel5.setForeground(Brand.TEXT_MUTED);
        jLabel5.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        jLabel5.setText("Enter licence key *");

        cmdKeyField.setBackground(Brand.BG3);
        cmdKeyField.setHint("Licence key");

        cmdVerify.setBackground(Brand.LIME);
        cmdVerify.setForeground(Brand.ON_ACCENT);
        cmdVerify.setText("Verify");
        cmdVerify.setFont(com.myspazapos.pos.util.Brand.font(java.awt.Font.BOLD, 14));
        cmdVerify.addActionListener(this::cmdVerifyActionPerformed);
        // Pressing Enter in the key field is the obvious gesture; it did nothing before.
        cmdKeyField.addActionListener(this::cmdVerifyActionPerformed);

        jLabel6.setFont(com.myspazapos.pos.util.Brand.small());
        jLabel6.setForeground(Brand.TEXT_MUTED);
        jLabel6.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        jLabel6.setText("Lost your licence key?");

        buttonMenu1.setForeground(Brand.TEXT_MUTED);
        buttonMenu1.setText("Contact Support");
        buttonMenu1.setFont(com.myspazapos.pos.util.Brand.smallMedium());
        buttonMenu1.addActionListener(e -> openSupportPage());

        jLabel7.setFont(com.myspazapos.pos.util.Brand.small());
        jLabel7.setForeground(Brand.TEXT_MUTED);
        jLabel7.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        jLabel7.setText("for help.");

        javax.swing.GroupLayout jPanel3Layout = new javax.swing.GroupLayout(jPanel3);
        jPanel3.setLayout(jPanel3Layout);
        jPanel3Layout.setHorizontalGroup(
            jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel3Layout.createSequentialGroup()
                .addGap(51, 51, 51)
                .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addGroup(jPanel3Layout.createSequentialGroup()
                        .addComponent(jLabel6)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(buttonMenu1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(jLabel7))
                    .addComponent(cmdVerify, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(cmdKeyField, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jLabel5, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jTextPane2, javax.swing.GroupLayout.PREFERRED_SIZE, 0, Short.MAX_VALUE)
                    .addComponent(jLabel4, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addContainerGap(81, Short.MAX_VALUE))
        );
        jPanel3Layout.setVerticalGroup(
            jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel3Layout.createSequentialGroup()
                .addGap(126, 126, 126)
                .addComponent(jLabel4)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jTextPane2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(jLabel5)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(cmdKeyField, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 102, Short.MAX_VALUE)
                .addComponent(cmdVerify, javax.swing.GroupLayout.PREFERRED_SIZE, 38, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(18, 18, 18)
                .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel6)
                    .addComponent(buttonMenu1, javax.swing.GroupLayout.PREFERRED_SIZE, 22, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel7))
                .addGap(14, 14, 14))
        );

        javax.swing.GroupLayout jPanel1Layout = new javax.swing.GroupLayout(jPanel1);
        jPanel1.setLayout(jPanel1Layout);
        jPanel1Layout.setHorizontalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel1Layout.createSequentialGroup()
                .addComponent(jPanel3, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jPanel2, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        jPanel1Layout.setVerticalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jPanel2, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(jPanel3, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );
    }// </editor-fold>//GEN-END:initComponents

    private void cmdVerifyActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_cmdVerifyActionPerformed
        // The lookup is two network calls with a 30s timeout. Running it on the event thread froze
        // the window - no spinner, no repaint, and the OS marked the app "not responding" - so it
        // moves to a worker and the button shows that something is happening.
        if (verifyButtonText != null) {
            return; // already verifying
        }
        final String licenseKey = CollectLicense(cmdKeyField);
        if (licenseKey.isEmpty()) {
            Notifications.getInstance().show(Notifications.Type.WARNING,
                    Notifications.Location.TOP_CENTER, "Please provide an activation Key!");
            return;
        }

        verifyButtonText = cmdVerify.getText();
        cmdVerify.setEnabled(false);
        cmdVerify.setText("Verifying…");

        Thread worker = new Thread(() -> {
            Map<String, String> info = null;
            String token = null;
            try {
                info = verifyLicenseWithApi(licenseKey);
                if (info != null) {
                    token = getApiTokenFromLicense(licenseKey);
                }
            } catch (Exception exception) {
                System.getLogger(Onboarding.class.getName())
                        .log(System.Logger.Level.ERROR, (String) null, exception);
            }
            final Map<String, String> result = info;
            final String apiToken = token;

            SwingUtilities.invokeLater(() -> {
                String restore = verifyButtonText;
                verifyButtonText = null;
                cmdVerify.setEnabled(true);
                cmdVerify.setText(restore == null ? "Verify" : restore);

                if (result == null) {
                    Notifications.getInstance().show(Notifications.Type.ERROR,
                            Notifications.Location.TOP_CENTER, "Invalid Key Provided.");
                    cmdKeyField.setText("");
                    cmdKeyField.requestFocusInWindow();
                    return;
                }

                applyVerifiedLicense(licenseKey, result, apiToken);
                PerfomSwitch();
            });
        }, "license-verify");
        worker.setDaemon(true);
        worker.start();
        
    }//GEN-LAST:event_cmdVerifyActionPerformed


    // Variables declaration - do not modify//GEN-BEGIN:variables
    private com.myspazapos.pos.ui.widget.ButtonMenu buttonMenu1;
    private com.myspazapos.pos.ui.widget.MyTextField cmdKeyField;
    private com.myspazapos.pos.ui.widget.Button cmdVerify;
    private com.myspazapos.pos.ui.widget.ImageAvatar imageAvatar1;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JLabel jLabel2;
    private javax.swing.JLabel jLabel3;
    private javax.swing.JLabel jLabel4;
    private javax.swing.JLabel jLabel5;
    private javax.swing.JLabel jLabel6;
    private javax.swing.JLabel jLabel7;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JPanel jPanel2;
    private javax.swing.JPanel jPanel3;
    private javax.swing.JProgressBar jProgressBar1;
    private javax.swing.JTextPane jTextPane1;
    private javax.swing.JTextPane jTextPane2;
    // End of variables declaration//GEN-END:variables
}
