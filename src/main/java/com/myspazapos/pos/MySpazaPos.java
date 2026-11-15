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
import com.myspazapos.pos.util.AppHome;
import com.myspazapos.pos.util.LicenseManager;
import com.myspazapos.pos.util.Log;
import com.myspazapos.pos.util.ApiClient;
import java.awt.Image;
import java.io.IOException;
import java.net.URL;
import javax.imageio.ImageIO;

public class MySpazaPos {

    public static void main(String args[]) {
        // The look and feel is installed by the theme manager below. Setting Nimbus first only
        // meant every screen was built twice and the FlatLaf palette never had a clean start.
        // A misconfigured server address used to reach the shop as a Java stack trace, because the
        // security guard threw during construction and nothing caught it. A stack trace tells a
        // cashier nothing; the same information, phrased as an instruction, tells them what to fix.
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            Log.error("Unhandled failure on " + thread.getName(), error);
            javax.swing.SwingUtilities.invokeLater(() -> showStartupFailure(error));
        });

        java.awt.EventQueue.invokeLater(() -> {
            try {
            ModernFlatLafThemeManager themeManager = ModernFlatLafThemeManager.getInstance();
            themeManager.initializeTheme(ThemeType.BRAND);

            // ==========================================
            // LICENSE VALIDATION (WITH DEBUG)
            // ==========================================
            boolean licenseValid = false;
            boolean needsOnboarding = true;

            try {
                Log.info("Starting MySpazaPOS desktop till");
                Log.info("Licence file present: " + LicenseManager.isLicenseSaved());

                if (LicenseManager.isLicenseSaved()) {
                    String[] data = LicenseManager.getSavedData();
                    Log.info("Licence owner " + LicenseManager.getOwnerId()
                            + ", expiry " + LicenseManager.getExpiryDate()
                            + ", active " + LicenseManager.isActive()
                            + ", lines " + (data == null ? 0 : data.length));

                    if (LicenseManager.isLicenseValid()) {
                        // The licence key lets the client replace a token the server has expired.
                        ApiClient.getInstance().setLicenseKey(LicenseManager.getSavedLicenseKey());

                        String apiToken = LicenseManager.getApiToken();
                        boolean hasToken = apiToken != null && !apiToken.isEmpty();

                        if (hasToken) {
                            ApiClient.getInstance().setToken(apiToken);
                            licenseValid = true;
                            needsOnboarding = false;
                            Log.info("Saved session found; opening the till");
                        } else if (ApiClient.getInstance().renewToken()) {
                            // The licence is good and only the token was missing: there is no reason
                            // to make the shop retype its activation key.
                            licenseValid = true;
                            needsOnboarding = false;
                            Log.info("Token re-issued from the saved licence key");
                        } else {
                            // A valid licence with no token and no way to mint one. That is almost
                            // always the network, not the licence, so the licence is KEPT and the
                            // shop is asked to activate again rather than being told it expired.
                            Log.warn("Valid licence but no session and the server was unreachable; "
                                    + "asking the shop to activate again");
                            needsOnboarding = true;
                        }
                    } else {
                        // Only a licence that is genuinely unusable clears the stored file. A read
                        // error or a transient problem must not destroy an activation key the shop
                        // would have to obtain again.
                        boolean genuinelyInvalid = LicenseManager.isLicenseReallyInvalid();
                        Log.warn("Licence is not usable. Genuinely invalid: " + genuinelyInvalid);
                        if (genuinelyInvalid) {
                            LicenseManager.clearLicense();
                            Log.warn("Stored licence cleared; the shop will need to activate again");
                        }
                        needsOnboarding = true;
                    }
                } else {
                    Log.info("No licence file yet; showing activation");
                    needsOnboarding = true;
                }
            } catch (Exception failure) {
                // A crash while reading the licence used to force a full re-onboarding, which meant
                // a disk hiccup looked identical to an expired licence. Keep whatever is stored and
                // let activation decide, rather than destroying a working key over an unknown error.
                Log.error("Licence check failed; keeping the stored licence and showing activation",
                        failure);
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
                Log.info("Brand icon applied");
            }

            if (!needsOnboarding) {
                Log.info("Opening the till");
                mainFrame.getContentPane().add(new MainApplication());
                mainFrame.setExtendedState(javax.swing.JFrame.MAXIMIZED_BOTH);
            } else {
                Log.info("Opening activation");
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
                Log.warn("Splash unavailable: " + splashFailure.getMessage());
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
            } catch (RuntimeException startupFailure) {
                Log.error("The till could not start", startupFailure);
                showStartupFailure(startupFailure);
            }
        });
    }

    /**
     * Explains a failed start in words the shop can act on.
     *
     * <p>Called for an exception during startup and for any uncaught failure afterwards. The details
     * still go to the log, because support needs them; the person at the counter needs to know
     * whether to call someone or change a setting.
     */
    public static void showStartupFailure(Throwable error) {
        String message = error == null ? "" : String.valueOf(error.getMessage());
        String advice;

        if (message.contains("unencrypted connection")) {
            advice = "This till is pointed at a server address it is not allowed to use.\n\n"
                    + "Ask whoever set the till up to check the server address in "
                    + AppHome.resolve("config.properties") + "\n\n"
                    + "(Development only: allow.insecure=true permits plain HTTP on a local "
                    + "network address.)";
        } else if (message.contains("No server URL")) {
            advice = "This till has not been told where its server is.\n\n"
                    + "Set server.url in " + System.getProperty("user.home")
                    + AppHome.DIR_NAME + "/config.properties, or the MYSPAZAPOS_SERVER_URL environment "
                    + "variable, then open MySpazaPOS again.";
        } else {
            advice = "MySpazaPOS could not start.\n\n"
                    + "The details have been written to the log folder at "
                    + AppHome.resolve("logs") + " - send the newest file to "
                    + "support@myspazapos.co.za.";
        }

        try {
            javax.swing.JOptionPane.showMessageDialog(null, advice,
                    "MySpazaPOS cannot start", javax.swing.JOptionPane.ERROR_MESSAGE);
        } catch (Exception dialogFailed) {
            // A headless or broken display is not worth a second crash on the way out.
            Log.error("Could not show the startup failure dialog", dialogFailed);
        }
    }
}