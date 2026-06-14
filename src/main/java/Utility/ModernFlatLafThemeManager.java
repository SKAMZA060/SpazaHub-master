/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package Utility;

/**
 *
 * @author Kamogelo
 */
import com.formdev.flatlaf.*;
import com.formdev.flatlaf.intellijthemes.*;
import javax.swing.*;
import java.awt.*;
import java.util.HashMap;
import java.util.Map;

/**
 * Modern Theme Manager for FlatLaf
 * Supports multiple themes, runtime switching, and custom theme creation
 */
public class ModernFlatLafThemeManager {
    
    // Theme definitions
    public enum ThemeType {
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
    
    private void loadDefaultOverrides() {
        // Common UI customizations for all themes
        customOverrides.put("Button.arc", 10);
        customOverrides.put("Component.arc", 8);
        customOverrides.put("ProgressBar.arc", 10);
        customOverrides.put("TextComponent.arc", 6);
        
        // Font settings
        customOverrides.put("defaultFont", new Font("Roboto", Font.PLAIN, 13));
        customOverrides.put("Button.font", new Font("Roboto", Font.PLAIN, 13));
        customOverrides.put("Label.font", new Font("Roboto", Font.PLAIN, 13));
        customOverrides.put("TextField.font", new Font("Roboto", Font.PLAIN, 13));
        customOverrides.put("Table.font", new Font("Roboto", Font.PLAIN, 13));
        
        // Table specific
        customOverrides.put("Table.showVerticalLines", true);
        customOverrides.put("Table.showHorizontalLines", true);
        customOverrides.put("Table.rowHeight", 30);
        
        // Scroll pane
        customOverrides.put("ScrollBar.thumbArc", 10);
        customOverrides.put("ScrollBar.thumbInsets", new Insets(2, 2, 2, 2));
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
    
    /**
     * Create a custom color theme by extending FlatLightLaf or FlatDarkLaf [citation:3]
     */
    public static class CustomBrandTheme extends FlatLightLaf {
        private final Color primaryColor;
        private final Color accentColor;
        private final String themeName;
        
        public CustomBrandTheme(String name, Color primary, Color accent) {
            this.themeName = name;
            this.primaryColor = primary;
            this.accentColor = accent;
        }
        
        @Override
        public void initialize() {
            super.initialize();
            
            // Brand color overrides
            UIManager.put("Button.background", primaryColor);
            UIManager.put("Button.foreground", Color.WHITE);
            UIManager.put("Button.selectedBackground", accentColor);
            UIManager.put("Button.focusedBackground", primaryColor);
            
            UIManager.put("Component.focusColor", accentColor);
            UIManager.put("Component.borderColor", primaryColor);
            
            UIManager.put("Table.selectionBackground", accentColor);
            UIManager.put("Table.selectionForeground", Color.WHITE);
            
            UIManager.put("Menu.selectionBackground", primaryColor);
            UIManager.put("MenuItem.selectionBackground", primaryColor);
            
            // Add custom color for POS-specific components
            UIManager.put("POS.buttonSale", new Color(46, 125, 50));    // Green for sale
            UIManager.put("POS.buttonCancel", new Color(198, 40, 40));   // Red for cancel
            UIManager.put("POS.buttonWarning", new Color(255, 143, 0));   // Orange for warning
        }
        
        @Override
        public String getName() {
            return themeName;
        }
    }
    
    /**
     * POS Custom Theme - Modern Dashboard Style
     */
    public static class ZARPoSDarkTheme extends FlatDarkLaf {
        @Override
        public void initialize() {
            super.initialize();
            
            // Dashboard-specific colors
            UIManager.put("Panel.background", new Color(26, 27, 38));
            UIManager.put("TabbedPane.background", new Color(31, 32, 45));
            UIManager.put("TabbedPane.selectedBackground", new Color(43, 44, 75));
            
            // Accent colors for POS
            UIManager.put("Button.green", new Color(46, 125, 50));
            UIManager.put("Button.red", new Color(198, 40, 40));
            UIManager.put("Button.orange", new Color(245, 124, 0));
            UIManager.put("Button.blue", new Color(25, 118, 210));
            
            // Card panel style
            UIManager.put("Card.background", new Color(31, 32, 45));
            UIManager.put("Card.borderColor", new Color(43, 44, 75));
        }
        
        @Override
        public String getName() {
            return "ZARPoS Dark Theme";
        }
    }
}