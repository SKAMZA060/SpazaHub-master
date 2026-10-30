/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 */
package com.myspazapos.pos;

import com.myspazapos.pos.util.Animation;
import com.myspazapos.pos.util.AppIcon;
import com.myspazapos.pos.util.ThemeSupport;

import com.myspazapos.pos.app.MainApplication;
import com.myspazapos.pos.app.Onboarding;
import com.myspazapos.pos.setup.SplashScreen;
import com.myspazapos.pos.util.ModernFlatLafThemeManager;
import com.myspazapos.pos.util.ModernFlatLafThemeManager.ThemeType;
import com.myspazapos.pos.util.LicenseManager;
import com.myspazapos.pos.util.ApiClient;
import java.awt.Image;
import java.io.IOException;
import java.net.URL;
import javax.imageio.ImageIO;

public class MySpazaPos {

    public static void main(String args[]) {
        // The look and feel is installed by the theme manager below. Setting Nimbus first only
        // meant every screen was built twice and the FlatLaf palette never had a clean start.
        java.awt.EventQueue.invokeLater(() -> {
            ModernFlatLafThemeManager themeManager = ModernFlatLafThemeManager.getInstance();
            themeManager.initializeTheme(ThemeType.BRAND);

            // ==========================================
            // LICENSE VALIDATION (WITH DEBUG)
            // ==========================================
            boolean licenseValid = false;
            boolean needsOnboarding = true;

            try {
                System.out.println("🔍 Checking license file...");
                System.out.println("  - File exists: " + LicenseManager.isLicenseSaved());
                
                if (LicenseManager.isLicenseSaved()) {
                    // Print file contents for debugging
                    String[] data = LicenseManager.getSavedData();
                    System.out.println("  - License data lines: " + data.length);
                    System.out.println("  - OwnerId: " + LicenseManager.getOwnerId());
                    System.out.println("  - Expiry: " + LicenseManager.getExpiryDate());
                    System.out.println("  - Active: " + LicenseManager.isActive());
                    
                    // Check if license is valid
                    if (LicenseManager.isLicenseValid()) {
                        // The licence key lets the client replace a token the server has expired.
                        ApiClient.getInstance().setLicenseKey(LicenseManager.getSavedLicenseKey());

                        // Check if we have an API token
                        String apiToken = LicenseManager.getApiToken();
                        System.out.println("  - API Token exists: " + (apiToken != null && !apiToken.isEmpty()));
                        
                        if (apiToken != null && !apiToken.isEmpty()) {
                            ApiClient.getInstance().setToken(apiToken);
                            licenseValid = true;
                            needsOnboarding = false;
                            System.out.println("✅ License is valid! Skipping onboarding.");
                        } else if (ApiClient.getInstance().renewToken()) {
                            // Licence is still good and only the token was missing: there is no
                            // reason to make the shop retype its activation key.
                            licenseValid = true;
                            needsOnboarding = false;
                            System.out.println("✅ Token re-issued from the saved license key.");
                        } else {
                            System.out.println("⚠️ No API token found in license file.");
                            // Don't clear the license, just re-onboard to get a new token
                            needsOnboarding = true;
                        }
                    } else {
                        System.out.println("❌ License validation failed.");
                        // Only clear if truly invalid (expired or inactive)
                        if (!LicenseManager.isActive()) {
                            System.out.println("  - License is inactive. Clearing...");
                            LicenseManager.clearLicense();
                        } else if (LicenseManager.getExpiryDate() != null) {
                            System.out.println("  - License may be expired. Clearing...");
                            LicenseManager.clearLicense();
                        }
                        needsOnboarding = true;
                    }
                } else {
                    System.out.println("❌ No license file found.");
                    needsOnboarding = true;
                }
            } catch (Exception e) {
                e.printStackTrace();
                needsOnboarding = true;
            }
            
           
            javax.swing.JFrame mainFrame = new javax.swing.JFrame("MySpazaPOS");
            mainFrame.setDefaultCloseOperation(javax.swing.JFrame.EXIT_ON_CLOSE);
            // Must be decided before the frame is displayable - a peer cannot drop its decorations
            // afterwards - so this cannot move any lower in this method.
            mainFrame.setUndecorated(true);
            
            // The product mark: the same elephant the web application serves, so the taskbar,
            // the title bar and the dashboard all show one identity.
            java.awt.Image brandIcon = AppIcon.image(64);
            if (brandIcon != null) {
                mainFrame.setIconImage(brandIcon);
                System.out.println("✅ Brand icon set.");
            }

            if (!needsOnboarding) {
                System.out.println("🚀 Launching Main Application...");
                mainFrame.getContentPane().add(new MainApplication());
                mainFrame.setExtendedState(javax.swing.JFrame.MAXIMIZED_BOTH);
            } else {
                System.out.println("📋 Launching Onboarding...");
                mainFrame.getContentPane().add(new Onboarding());
                mainFrame.setSize(868, 479);
                mainFrame.setLocationRelativeTo(null);
            }

            // Translate the legacy literals in the generated forms into the brand palette.
            ThemeSupport.apply(mainFrame.getContentPane());

            // Created with no owner on purpose: an owned dialog makes the main frame displayable
            // immediately, and it would then inherit the maximized bounds behind the splash.
            SplashScreen splash = null;
            try {
                splash = new SplashScreen((java.awt.Frame) null, false);
                splash.setVisible(true);
            } catch (Exception splashFailure) {
                System.out.println("⚠️ Splash unavailable: " + splashFailure.getMessage());
                splash = null;
            }

            final SplashScreen splashToClose = splash;
            Runnable showWindow = () -> {
                mainFrame.setVisible(true);
                Animation.reveal(mainFrame);
            };
            if (splashToClose != null) {
                splashToClose.finish(showWindow);
            } else {
                showWindow.run();
            }
        });
    }
}