package com.myspazapos.pos.util;

import com.google.gson.JsonObject;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;
import java.util.Properties;

/**
 * The shop's own details, as the server reported them at activation.
 *
 * <p>Receipts used to print a hardcoded street address and phone number, so every customer of every
 * shop walked away with one shop's contact details on their slip. These values come from the shop's
 * record instead; when the owner has not filled a field in, it stays blank and the receipt leaves
 * the line out rather than inventing one.
 */
public class ShopProfile {

    private static final Path FILE = Paths.get(System.getProperty("user.home"),
            ".spazahub", "shop.properties");

    private ShopProfile() {
    }

    public static void save(Map<String, String> values) {
        if (values == null || values.isEmpty()) {
            return;
        }
        Properties properties = new Properties();
        for (Map.Entry<String, String> entry : values.entrySet()) {
            String value = entry.getValue();
            if (value != null && !value.isBlank() && !"null".equalsIgnoreCase(value.trim())) {
                properties.setProperty(entry.getKey(), value.trim());
            }
        }
        try {
            Files.createDirectories(FILE.getParent());
            try (OutputStream out = Files.newOutputStream(FILE)) {
                properties.store(out, "Shop details used on printed receipts");
            }
        } catch (IOException e) {
            Log.info("⚠️ Could not save shop details: " + e.getMessage());
        }
    }

    public static String get(String key) {
        if (!Files.isRegularFile(FILE)) {
            return null;
        }
        try (InputStream in = Files.newInputStream(FILE)) {
            Properties properties = new Properties();
            properties.load(in);
            String value = properties.getProperty(key);
            return value == null || value.isBlank() ? null : value.trim();
        } catch (IOException e) {
            return null;
        }
    }

    /**
     * Pulls the shop's details from the server and stores them.
     *
     * <p>Terminals installed before the shop record carried an address never re-activate, so this is
     * how they pick up the owner's real details instead of printing nothing forever. Failure is
     * ignored: an offline till keeps the details it already has.
     */
    public static void refreshFromServer() {
        try {
            JsonObject details = ApiClient.getInstance().get("/shop", JsonObject.class);
            if (details == null) {
                return;
            }
            Map<String, String> values = new java.util.HashMap<>();
            values.put("shopName", text(details, "shopName"));
            values.put("city", text(details, "city"));
            values.put("province", text(details, "province"));
            values.put("address", text(details, "address"));
            values.put("phone", text(details, "phone"));
            values.put("owner", text(details, "ownerName"));
            save(values);
        } catch (Exception e) {
            Log.info("⚠️ Could not refresh shop details: " + e.getMessage());
        }
    }

    private static String text(JsonObject object, String key) {
        if (object == null || !object.has(key) || object.get(key).isJsonNull()) {
            return null;
        }
        return object.get(key).getAsString();
    }

    public static String shopName() {
        return get("shopName");
    }

    public static String address() {
        return get("address");
    }

    public static String phone() {
        return get("phone");
    }

    /** The owner's name as the server last reported it, for screens that identify the till. */
    public static String ownerName() {
        return get("owner");
    }
}
