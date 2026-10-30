package com.myspazapos.pos.util;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.myspazapos.pos.model.ModelProduct;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/**
 * The last catalogue the server showed us, kept on disk.
 *
 * <p>Without this the till could only sell while the network was up: a cold start offline left the
 * product cache empty, so no barcode resolved and the shop was closed for the day. The cache is
 * worth nothing commercially on its own - every sale is priced and stock-checked again by the
 * server when it syncs - it just lets the terminal recognise what is on the shelf.
 */
public class ProductCache {

    private static final Path FILE = Paths.get(System.getProperty("user.home"),
            ".spazahub", "cache", "products.json");
    private static final Gson GSON = new Gson();
    private static final Type LIST_TYPE = new TypeToken<List<ModelProduct>>() { }.getType();

    private ProductCache() {
    }

    public static void save(List<ModelProduct> products) {
        if (products == null) {
            return;
        }
        try {
            Files.createDirectories(FILE.getParent());
            Path temp = FILE.resolveSibling("products.tmp");
            Files.writeString(temp, GSON.toJson(products), StandardCharsets.UTF_8);
            Files.move(temp, FILE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            System.out.println("⚠️ Could not save the offline product cache: " + e.getMessage());
        }
    }

    public static List<ModelProduct> load() {
        if (!Files.isRegularFile(FILE)) {
            return new ArrayList<>();
        }
        try {
            String json = Files.readString(FILE, StandardCharsets.UTF_8);
            List<ModelProduct> products = GSON.fromJson(json, LIST_TYPE);
            return products == null ? new ArrayList<>() : new ArrayList<>(products);
        } catch (Exception e) {
            System.out.println("⚠️ Could not read the offline product cache: " + e.getMessage());
            return new ArrayList<>();
        }
    }
}
