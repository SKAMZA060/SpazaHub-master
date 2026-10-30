package com.myspazapos.pos.service;

import com.myspazapos.pos.util.ApiClient;
import com.myspazapos.pos.util.ProductCache;
import com.myspazapos.pos.model.ModelProduct;
import com.myspazapos.pos.dto.ProductDTO;
import com.myspazapos.pos.dto.SaleItemDTO;

import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import raven.toast.Notifications;

public class ProductService {

  
private final ApiClient apiClient;
    private List<ModelProduct> cachedProducts;
    private final int ownerId;
    private boolean useApi = true; // Fallback flag

    public ProductService(int ownerId) {
        this.apiClient = ApiClient.getInstance();
        this.ownerId = ownerId;
        // Start from the catalogue saved on the last successful load. A cold start with no network
        // must still recognise the stock on the shelf, otherwise the till cannot sell at all.
        this.cachedProducts = ProductCache.load();

        loadProducts();
    }

    /**
     * Takes an offline sale out of the cached stock.
     *
     * <p>The server deducts again when the sale syncs, and it is the authority - this only stops the
     * till from selling the same unit twice while the queue is still waiting.
     */
    public void applyOfflineSale(List<SaleItemDTO> items) {
        if (items == null || items.isEmpty()) {
            return;
        }
        boolean changed = false;
        for (SaleItemDTO item : items) {
            if (item.getProductId() == null || item.getQuantity() == null) {
                continue;
            }
            ModelProduct product = getProductById(item.getProductId().intValue());
            if (product == null) {
                continue;
            }
            product.setQuantity(Math.max(product.getQuantity() - item.getQuantity(), 0));
            changed = true;
        }
        if (changed) {
            ProductCache.save(cachedProducts);
        }
    }
private void loadProducts() {
    try {
        // Check if we have a token
        if (apiClient.getToken() == null || apiClient.getToken().isEmpty()) {
            System.out.println("No API token available. Using empty product cache.");
            useApi = false;
            return;
        }

        List<ProductDTO> productDTOs = apiClient.getList("/products", ProductDTO.class);
        
        if (productDTOs == null || productDTOs.isEmpty()) {
            System.out.println("No products returned from API.");
            cachedProducts = new ArrayList<>();
            // The server is authoritative; an empty shop is genuinely empty.
            ProductCache.save(cachedProducts);
            return;
        }
        
        cachedProducts = new ArrayList<>();
        for (ProductDTO dto : productDTOs) {
            cachedProducts.add(convertToModel(dto));
        }
        ProductCache.save(cachedProducts);
        System.out.println("Loaded " + cachedProducts.size() + " products from API.");
        useApi = true;
        
    } catch (IOException e) {
        System.out.println("Could not load products from API: " + e.getMessage());
        useApi = false;
        // Keep the last catalogue we loaded. Emptying it on a dropped connection left the till
        // unable to recognise a single barcode, and the 30s refresh timer meant one blip took the
        // shop offline until the network came back. Only warn when there is nothing to fall back on.
        if (cachedProducts.isEmpty()) {
            Notifications.getInstance().show(Notifications.Type.WARNING,
                "Could not load products. Please check your connection.");
        } else {
            System.out.println("Keeping " + cachedProducts.size() + " cached products.");
        }
    }
}
    // Convert DTO to ModelProduct
    private ModelProduct convertToModel(ProductDTO dto) {
        ModelProduct product = new ModelProduct();
        product.setId(dto.getId().intValue());
        product.setOwnerId(ownerId);
        product.setBarcode(dto.getBarcode());
        product.setSku(dto.getSku());
        product.setProductName(dto.getProductName());
        product.setBrand(dto.getBrand());
        product.setCategory(dto.getCategory());
        product.setUnitPrice(dto.getUnitPrice());
        product.setQuantity(dto.getQuantity());
        product.setReorderLevel(dto.getReorderLevel());
        return product;
    }

        // Get product by barcode (from cache)
  public ModelProduct getProductbyBacrode(String barcode) throws SQLException {
    System.out.println("🔎 Searching for barcode: " + barcode);
    for (ModelProduct product : cachedProducts) {
        System.out.println("   Checking: " + product.getBarcode());
        if (product.getBarcode() != null && product.getBarcode().equals(barcode)) {
            System.out.println("✅ Found match: " + product.getProductName());
            return product;
        }
    }
    System.out.println("❌ No match found in cache.");
    return null;
}

    // Get product by SKU (from cache)
    public ModelProduct getProductBySku(String sku) {
        for (ModelProduct product : cachedProducts) {
            if (product.getSku() != null && product.getSku().equals(sku)) {
                return product;
            }
        }
        return null;
    }

    // Get product by ID (from cache)
    public ModelProduct getProductById(int id) {
        for (ModelProduct product : cachedProducts) {
            if (product.getId() == id) {
                return product;
            }
        }
        return null;
    }

    // Get all products for this owner
    public List<ModelProduct> getProductsByOwner(int ownerId) {
        return new ArrayList<>(cachedProducts);
    }

    // Get products by category
    public List<ModelProduct> getProductsByCategory(int ownerId, String category) {
        List<ModelProduct> result = new ArrayList<>();
        for (ModelProduct product : cachedProducts) {
            if (product.getCategory() != null && product.getCategory().equals(category)) {
                result.add(product);
            }
        }
        return result;
    }

    // Search products
    public List<ModelProduct> searchProducts(int ownerId, String keyword) {
        List<ModelProduct> result = new ArrayList<>();
        String lowerKeyword = keyword.toLowerCase();
        for (ModelProduct product : cachedProducts) {
            if (product.getProductName().toLowerCase().contains(lowerKeyword) ||
                (product.getBarcode() != null && product.getBarcode().toLowerCase().contains(lowerKeyword)) ||
                (product.getSku() != null && product.getSku().toLowerCase().contains(lowerKeyword)) ||
                (product.getBrand() != null && product.getBrand().toLowerCase().contains(lowerKeyword))) {
                result.add(product);
            }
        }
        return result;
    }

    // Get products needing reorder
    public List<ModelProduct> getProductsNeedReorder(int ownerId) {
        List<ModelProduct> result = new ArrayList<>();
        for (ModelProduct product : cachedProducts) {
            if (product.needsReorder()) {
                result.add(product);
            }
        }
        return result;
    }

    // Get low stock products
    public List<ModelProduct> getLowStockProducts(int ownerId) {
        List<ModelProduct> result = new ArrayList<>();
        for (ModelProduct product : cachedProducts) {
            if (product.getQuantity() <= 5) { // adjust threshold as needed
                result.add(product);
            }
        }
        return result;
    }

    // Log barcode scan (optional - can be removed)
    public void logBarcodeScan(String barcode, int userId, String action) {
        // This can be removed or implemented as an API call if needed
        System.out.println("Barcode scan: " + barcode + " by user " + userId + " action: " + action);
    }

    // Refresh products from API
    public void refreshProducts() throws IOException {
        loadProducts();
    }

    // Get cached products count
    public int getProductCount() {
        return cachedProducts.size();
    }
}