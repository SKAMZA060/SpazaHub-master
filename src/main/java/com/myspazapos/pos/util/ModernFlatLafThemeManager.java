/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.myspazapos.pos.util;

/**
 *
 * @author Kamogelo
 */
import com.formdev.flatlaf.*;
import com.formdev.flatlaf.intellijthemes.*;
import javax.swing.*;
import java.awt.*;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

/**
 * Modern Theme Manager for FlatLaf
 * Supports multiple themes, runtime switching, and custom theme creation
 */
public class ModernFlatLafThemeManager {
    
    // Theme definitions
    public enum ThemeType {
        /**
         * The product look: the web dashboard's dark forest surfaces with its lime accent.
         * This is the default, so the till and the dashboard read as one application.
         */
        /** The product look: light surfaces, one green accent, Roboto. */
        BRAND("MySpazaPOS", "com.formdev.flatlaf.FlatLightLaf", true),
        /** Optional dark variant for shops that prefer it. */
        BRAND_DARK("MySpazaPOS Dark", "com.formdev.flatlaf.FlatDarkLaf", false),
        /** Explicit light alias, kept so older call sites still compile. */
        BRAND_LIGHT("MySpazaPOS Light", "com.formdev.flatlaf.FlatLightLaf", true),

        // Built-in FlatLaf themes
        FLAT_LIGHT("FlatLaf Light", "com.formdev.flatlaf.FlatLightLaf", true),
        FLAT_DARK("FlatLaf Dark", "com.formdev.flatlaf.FlatDarkLaf", false),
        FLAT_INTELLIJ("IntelliJ Light", "com.formdev.flatlaf.FlatIntelliJLaf", true),
        FLAT_DARCULA("Darcula Dark", "com.formdev.flatlaf.FlatDarculaLaf", false),
        
        // IntelliJ Themes Pack - Light themes [citation:9]
        ARC_ORANGE("Arc Orange", "com.formdev.flatlaf.intellijthemes.FlatArcOrangeIJTheme", true),
        ARC("Arc", "com.formdev.flatlaf.intellijthemes.FlatArcIJTheme", true),
        CARBON_LIGHT("Carbon Light", "com.formdev.flatlaf.intellijthemes.FlatCarbonIJTheme", true),
        CHALLENGER_DEEP("Challenger Deep", "com.formdev.flatlaf.intellijthemes.FlatChallengerDeepIJTheme", false),
        CITY_LIGHTS("City Lights", "com.formdev.flatlaf.intellijthemes.FlatCityLightsIJTheme", false),
        CYAN_LIGHT("Cyan Light", "com.formdev.flatlaf.intellijthemes.FlatCyanLightIJTheme", true),
        
        // IntelliJ Themes Pack - Dark themes
        DARCULA_CONTRAST("Darcula Contrast", "com.formdev.flatlaf.intellijthemes.FlatDarculaContrastIJTheme", false),
        DARK_FLAT("Dark Flat", "com.formdev.flatlaf.intellijthemes.FlatDarkFlatIJTheme", false),
        DARK_PURPLE("Dark Purple", "com.formdev.flatlaf.intellijthemes.FlatDarkPurpleIJTheme", false),
        DRACULA("Dracula", "com.formdev.flatlaf.intellijthemes.FlatDraculaIJTheme", false),
        GRADIENTO_DARK("Gradiento Dark", "com.formdev.flatlaf.intellijthemes.FlatGradientoDarkIJTheme", false),
        GRADIENTO_LIGHT("Gradiento Light", "com.formdev.flatlaf.intellijthemes.FlatGradientoLightIJTheme", true),
        
        // Material Design inspired
        MATERIAL_DESIGN_DARK("Material Design Dark", "com.formdev.flatlaf.intellijthemes.FlatMaterialDesignDarkIJTheme", false),
        MATERIAL_OCEANIC("Material Oceanic", "com.formdev.flatlaf.intellijthemes.FlatMaterialOceanicIJTheme", false),
        MONOKAI_PRO("Monokai Pro", "com.formdev.flatlaf.intellijthemes.FlatMonokaiProIJTheme", false),
        NIGHT_OWL("Night Owl", "com.formdev.flatlaf.intellijthemes.FlatNightOwlIJTheme", false),
        
        // Popular IDEs
        ONE_DARK("One Dark", "com.formdev.flatlaf.intellijthemes.FlatOneDarkIJTheme", false),
        SOLARIZED_LIGHT("Solarized Light", "com.formdev.flatlaf.intellijthemes.FlatSolarizedLightIJTheme", true),
        SOLARIZED_DARK("Solarized Dark", "com.formdev.flatlaf.intellijthemes.FlatSolarizedDarkIJTheme", false),
        SPACEMARINE("Spacemarine", "com.formdev.flatlaf.intellijthemes.FlatSpacemarineIJTheme", false),
        
        // Vibrant themes
        TANGO("Tango", "com.formdev.flatlaf.intellijthemes.FlatTangoIJTheme", true),
        VC_DARK("vcDark", "com.formdev.flatlaf.intellijthemes.FlatVcDarkIJTheme", false),
        XCODE_DARK("Xcode Dark", "com.formdev.flatlaf.intellijthemes.FlatXcodeDarkIJTheme", false);
        
        private final String displayName;
        private final String className;
        private final boolean isLight;
        
        ThemeType(String displayName, String className, boolean isLight) {
            this.displayName = displayName;
            this.className = className;
            this.isLight = isLight;
        }
        
        public String getDisplayName() { return displayName; }
        public String getClassName() { return className; }
        public boolean isLight() { return isLight; }
    }
    
    private static ModernFlatLafThemeManager instance;
    private ThemeType currentTheme;
    private JFrame mainFrame;
    private Map<String, Object> customOverrides;
    
    public ModernFlatLafThemeManager() {
        customOverrides = new HashMap<>();
        loadDefaultOverrides();
    }
    
    public static ModernFlatLafThemeManager getInstance() {
        if (instance == null) {
            instance = new ModernFlatLafThemeManager();
        }
        return instance;
    }
    
    /**
     * Reads {@code Themes/FlatLaf.properties} and hands it to FlatLaf.
     *
     * <p>FlatLaf only auto-loads that name from the classpath root, so a copy inside {@code Themes/}
     * was silently ignored - which is why the palette in it never appeared anywhere in the app.
     */
    private void loadGlobalDefaults(ThemeType theme) {
        // Each variant needs a complete palette: mixing one variant's surfaces with another's native
        // controls is what makes half-themed screens obvious.
        String resource = theme.isLight()
                ? "/Themes/FlatLaf.properties"
                : "/Themes/FlatDark.properties";
        try (InputStream in = ModernFlatLafThemeManager.class.getResourceAsStream(resource)) {
            if (in == null) {
                System.out.println("⚠️ " + resource + " not found; using FlatLaf defaults.");
                return;
            }
            Properties properties = new Properties();
            properties.load(in);
            Map<String, String> defaults = new HashMap<>();
            for (String key : properties.stringPropertyNames()) {
                defaults.put(key, properties.getProperty(key));
            }
            FlatLaf.setGlobalExtraDefaults(defaults);
            System.out.println("🎨 Loaded " + defaults.size() + " FlatLaf defaults from " + resource + ".");
        } catch (IOException e) {
            System.out.println("⚠️ Could not read " + resource + ": " + e.getMessage());
        }
    }

    private void loadDefaultOverrides() {
        // Arcs, colours and the base font come from the palette file now; overriding them here is
        // what made the two disagree. Roboto is bundled with the client, so no fallback is needed.

        // Tables: horizontal alignment only. Vertical grid lines are what made data look boxed in.
        customOverrides.put("Table.showVerticalLines", false);
        customOverrides.put("Table.showHorizontalLines", true);
        customOverrides.put("Table.intercellSpacing", new java.awt.Dimension(0, 1));
        customOverrides.put("Table.rowHeight", 34);
    }
    
    /**
     * Initialize theme before creating UI
     */
    public void initializeTheme(ThemeType initialTheme) {
        try {
            setTheme(initialTheme, null);
        } catch (Exception e) {
            System.err.println("Failed to initialize theme: " + e.getMessage());
            FlatLightLaf.setup();
        }
    }
    
    /**
     * Set theme dynamically at runtime [citation:6]
     */
    public void setTheme(ThemeType theme, JFrame frame) throws Exception {
        this.mainFrame = frame;
        this.currentTheme = theme;

        // Must happen before the look and feel is installed, otherwise FlatLaf has already
        // resolved its defaults and these values are ignored.
        loadGlobalDefaults(theme);

        // Apply the selected theme
        Class<?> lafClass = Class.forName(theme.getClassName());
        LookAndFeel lookAndFeel = (LookAndFeel) lafClass.getDeclaredConstructor().newInstance();
        UIManager.setLookAndFeel(lookAndFeel);
        
        // Apply custom overrides
        applyCustomOverrides();
        
        // Update all components if frame is provided
        if (frame != null) {
            SwingUtilities.updateComponentTreeUI(frame);
            frame.repaint();
        }
        
        System.out.println("Theme changed to: " + theme.getDisplayName());
    }
    
    /**
     * Apply custom UI overrides
     */
    private void applyCustomOverrides() {
        for (Map.Entry<String, Object> entry : customOverrides.entrySet()) {
            UIManager.put(entry.getKey(), entry.getValue());
        }
    }
}
