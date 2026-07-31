/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/GUIForms/JPanel.java to edit this template
 */
package MainApplication;

import Utility.ApiClient;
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

    public Onboarding() {
        initComponents();
        setPreferredSize(new java.awt.Dimension(868, 479));
        
        apiClient = ApiClient.getInstance();
        information = new InfoPanel();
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
            frame.revalidate();
            frame.repaint();
            frame.setLocationRelativeTo(null);
            frame.pack();
        }
    }

    private void VefifyKey() throws Exception {
    String hashKey = CollectLicense(cmdKeyField);
    if (hashKey.isEmpty()) {
        Notifications.getInstance().show(Notifications.Type.WARNING, 
            Notifications.Location.TOP_CENTER, "Please provide an activation Key!");
        return;
    }

    Map<String, String> info = verifyLicenseWithApi(hashKey);
    if (info != null) {
        String ownerIdStr = info.get("owner_id");
        int ownerId = -1;
        try {
            ownerId = Integer.parseInt(ownerIdStr);
        } catch (NumberFormatException e) { /* handle */ }

        String expiry = info.get("expiry_date");
        boolean active = "Active".equalsIgnoreCase(info.get("status"));
        String email = info.get("email");

        // ✅ Get API token using the license key
        String apiToken = getApiTokenFromLicense(hashKey);
        if (apiToken != null) {
            ApiClient.getInstance().setToken(apiToken);
        }

        // Populate UI
        information.setShopDetails(
            info.get("owner"), info.get("shop"), info.get("city"),
            info.get("province"), info.get("plan"), info.get("status"),
            info.get("sales"), expiry
        );

        // Pass full license data (key, ownerId, expiry, active, email, token)
        information.setLicenseFullData(hashKey, ownerId, expiry, active, email, apiToken);

        Notifications.getInstance().show(Notifications.Type.SUCCESS,
                                         Notifications.Location.TOP_CENTER, "Key Verified!");
        PerfomSwitch();
    } else {
        Notifications.getInstance().show(Notifications.Type.ERROR, "Invalid Key Provided.");
        cmdKeyField.setText("");
    }
}

// New method to get API token from license key
private String getApiTokenFromLicense(String licenseKey) {
    try {
        JsonObject json = new JsonObject();
        json.addProperty("licenseKey", licenseKey);
        String response = apiClient.postRaw("/auth/token", json.toString());
        JsonObject result = JsonParser.parseString(response).getAsJsonObject();
        if (result.has("token")) {
            return result.get("token").getAsString();
        }
        return null;
    } catch (Exception e) {
        e.printStackTrace();
        return null;
    }
}

    /**
     * Calls the backend API to verify the license key.
     * Returns a Map with license details, or null if invalid.
     */
   private Map<String, String> verifyLicenseWithApi(String licenseKey) throws IOException {
    try {
        // Build request
        JsonObject json = new JsonObject();
        json.addProperty("licenseKey", licenseKey);

        // Use ApiClient to make the POST request
        String response = apiClient.postRaw("/license/verify", json.toString());
        
        // Debug: print the raw response
        System.out.println("Raw response: " + response);
        
        // Check if response is empty
        if (response == null || response.trim().isEmpty()) {
            System.err.println("Empty response from server");
            return null;
        }
        
        // Parse JSON with lenient mode
        JsonReader reader = new JsonReader(new StringReader(response));
        reader.setLenient(true);
        JsonObject result = JsonParser.parseReader(reader).getAsJsonObject();
        
        if (result.has("valid") && result.get("valid").getAsBoolean()) {
            // Success - extract data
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
            return info;
        } else {
            // Check for error message
            if (result.has("error")) {
                System.err.println("Server error: " + result.get("error").getAsString());
            }
            return null;
        }
    } catch (Exception e) {
        e.printStackTrace();
        System.err.println("Error parsing response: " + e.getMessage());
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
        imageAvatar1 = new Swing.ImageAvatar();
        jLabel2 = new javax.swing.JLabel();
        jLabel3 = new javax.swing.JLabel();
        jPanel3 = new javax.swing.JPanel();
        jLabel4 = new javax.swing.JLabel();
        jTextPane2 = new javax.swing.JTextPane();
        jLabel5 = new javax.swing.JLabel();
        cmdKeyField = new Swing.MyTextField();
        cmdVerify = new Swing.Button();
        jLabel6 = new javax.swing.JLabel();
        buttonMenu1 = new Swing.ButtonMenu();
        jLabel7 = new javax.swing.JLabel();

        jPanel1.setBackground(new java.awt.Color(255, 255, 255));

        jPanel2.setBackground(new java.awt.Color(17, 29, 20));

        jLabel1.setFont(new java.awt.Font("Nimbus Sans", 1, 12)); // NOI18N
        jLabel1.setForeground(new java.awt.Color(122, 140, 141));
        jLabel1.setText(" Activate your PoS - Access Resources - Improve your shop");

        jTextPane1.setEditable(false);
        jTextPane1.setBackground(new java.awt.Color(240, 245, 236));
        jTextPane1.setFont(new java.awt.Font("Monospaced", 1, 36)); // NOI18N
        jTextPane1.setForeground(new java.awt.Color(255, 255, 255));
        jTextPane1.setText("Your License Key is unique-keep it safe do not share");
        jTextPane1.setFocusable(false);
        jTextPane1.setOpaque(false);

        imageAvatar1.setIcon(new javax.swing.ImageIcon(getClass().getResource("/images/Gemini_Generated_Image_6c6ywp6c6ywp6c6y-removebg-preview.png"))); // NOI18N

        jLabel2.setFont(new java.awt.Font("Noto Sans", 1, 18)); // NOI18N
        jLabel2.setForeground(new java.awt.Color(183, 255, 100));
        jLabel2.setText("SpazaHub 2026");

        jLabel3.setFont(new java.awt.Font("Liberation Sans", 1, 10)); // NOI18N
        jLabel3.setForeground(new java.awt.Color(255, 255, 255));
        jLabel3.setText("Simplify your hustle. Secure your bag.");

        javax.swing.GroupLayout jPanel2Layout = new javax.swing.GroupLayout(jPanel2);
        jPanel2.setLayout(jPanel2Layout);
        jPanel2Layout.setHorizontalGroup(
            jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jLabel1, javax.swing.GroupLayout.DEFAULT_SIZE, 480, Short.MAX_VALUE)
            .addComponent(jTextPane1, javax.swing.GroupLayout.PREFERRED_SIZE, 0, Short.MAX_VALUE)
            .addGroup(jPanel2Layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(imageAvatar1, javax.swing.GroupLayout.PREFERRED_SIZE, 60, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jLabel2, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jLabel3, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addContainerGap())
        );
        jPanel2Layout.setVerticalGroup(
            jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel2Layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(imageAvatar1, javax.swing.GroupLayout.PREFERRED_SIZE, 55, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addGroup(jPanel2Layout.createSequentialGroup()
                        .addComponent(jLabel2, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(jLabel3)))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addComponent(jTextPane1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(51, 51, 51)
                .addComponent(jLabel1, javax.swing.GroupLayout.PREFERRED_SIZE, 27, javax.swing.GroupLayout.PREFERRED_SIZE))
        );

        jPanel3.setBackground(new java.awt.Color(255, 255, 255));

        jLabel4.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        jLabel4.setIcon(new javax.swing.ImageIcon(getClass().getResource("/images/key_24dp_000000_FILL0_wght400_GRAD0_opsz24.png"))); // NOI18N

        jTextPane2.setEditable(false);
        jTextPane2.setFont(new java.awt.Font("Liberation Sans", 1, 15)); // NOI18N
        jTextPane2.setForeground(new java.awt.Color(17, 29, 20));
        jTextPane2.setText("Activate your SpazaHub PoS using the secure license key in your inbox.");
        jTextPane2.setFocusable(false);
        jTextPane2.setOpaque(false);

        jLabel5.setFont(new java.awt.Font("Nimbus Sans", 0, 12)); // NOI18N
        jLabel5.setForeground(new java.awt.Color(17, 29, 20));
        jLabel5.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        jLabel5.setText("Enter License Key*");

        cmdKeyField.setBackground(new java.awt.Color(17, 29, 20));
        cmdKeyField.setHint("License Key");

        cmdVerify.setBackground(new java.awt.Color(17, 29, 20));
        cmdVerify.setForeground(new java.awt.Color(122, 140, 141));
        cmdVerify.setText("Verify");
        cmdVerify.setFont(new java.awt.Font("Liberation Sans", 1, 12)); // NOI18N
        cmdVerify.addActionListener(this::cmdVerifyActionPerformed);

        jLabel6.setFont(new java.awt.Font("Nimbus Sans", 0, 10)); // NOI18N
        jLabel6.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        jLabel6.setText("Lost your license key?");

        buttonMenu1.setForeground(new java.awt.Color(17, 29, 20));
        buttonMenu1.setText("Contact Support");
        buttonMenu1.setFont(new java.awt.Font("Liberation Sans", 0, 10)); // NOI18N

        jLabel7.setFont(new java.awt.Font("Nimbus Sans", 0, 10)); // NOI18N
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
 try {
            VefifyKey();
        } catch (Exception ex) {
            System.getLogger(Onboarding.class.getName()).log(System.Logger.Level.ERROR, (String) null, ex);
        }
        
    }//GEN-LAST:event_cmdVerifyActionPerformed


    // Variables declaration - do not modify//GEN-BEGIN:variables
    private Swing.ButtonMenu buttonMenu1;
    private Swing.MyTextField cmdKeyField;
    private Swing.Button cmdVerify;
    private Swing.ImageAvatar imageAvatar1;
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
