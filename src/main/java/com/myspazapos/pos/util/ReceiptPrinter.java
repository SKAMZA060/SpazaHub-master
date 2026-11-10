package com.myspazapos.pos.util;

import com.myspazapos.pos.model.ModelCartItem;

import javax.print.*;
import javax.print.attribute.HashPrintRequestAttributeSet;
import javax.print.attribute.PrintRequestAttributeSet;
import javax.print.attribute.standard.Copies;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;

public class ReceiptPrinter {

    private final String shopName;
    private final String shopAddress;
    private final String shopPhone;
    private final String receiptNumber;
    private final String paymentMethod;
    private final List<ModelCartItem> items;
    private final BigDecimal subtotal;
    private final BigDecimal vat;
    private final BigDecimal total;
    private final double change;
    /**
     * Payment link to print as a QR under the total, or null for a sale with no gateway payment
     * (cash, or a card taken outside the system).
     */
    private final String paymentLink;
    /** Till-only code for clearing this recorded order; never a payment credential. */
    private final String orderCode;

    private static final String BRAND_NAME = "MySpazaPOS";
    private static final String TAGLINE = "Simplify your hustle. Secure your bag.";
    private static final String THANK_YOU = "Thank you for shopping with us!";

    public ReceiptPrinter(String shopName, String shopAddress, String shopPhone,
                          String receiptNumber, String paymentMethod,
                          List<ModelCartItem> items, BigDecimal subtotal,
                          BigDecimal vat, BigDecimal total, double change) {
        this(shopName, shopAddress, shopPhone, receiptNumber, paymentMethod,
                items, subtotal, vat, total, change, null, null);
    }

    public ReceiptPrinter(String shopName, String shopAddress, String shopPhone,
                          String receiptNumber, String paymentMethod,
                          List<ModelCartItem> items, BigDecimal subtotal,
                          BigDecimal vat, BigDecimal total, double change, String paymentLink) {
        this(shopName, shopAddress, shopPhone, receiptNumber, paymentMethod, items,
                subtotal, vat, total, change, paymentLink, null);
    }

    public ReceiptPrinter(String shopName, String shopAddress, String shopPhone,
                          String receiptNumber, String paymentMethod,
                          List<ModelCartItem> items, BigDecimal subtotal,
                          BigDecimal vat, BigDecimal total, double change,
                          String paymentLink, String orderCode) {
        this.shopName = shopName;
        this.shopAddress = shopAddress;
        this.shopPhone = shopPhone;
        this.receiptNumber = receiptNumber;
        this.paymentMethod = paymentMethod;
        this.items = items;
        this.subtotal = subtotal;
        this.vat = vat;
        this.total = total;
        this.change = change;
        this.paymentLink = paymentLink;
        this.orderCode = orderCode;
    }

    /**
     * Print receipt directly to the thermal printer using ESC/POS commands.
     * This will stop infinite paper feed because we send a fixed document with a cut command.
     */
    public boolean printToThermalPrinter() {
        if (items == null || items.isEmpty()) {
            Log.warn("No items to print.");
            return false;
        }

        try {
            // 1. Generate ESC/POS data
            byte[] receiptData = generateEscPosReceipt();

            // 2. Find the printer the shop chose in Settings.
            //
            // This used to guess from the printer's name and then quietly fall back to the system
            // default. In a shop that also has an office printer, that printed the receipt on A4 -
            // or nowhere - while the till still said "Receipt printed!". A chosen printer that is
            // missing is now reported, because printing somewhere unexpected is worse than not
            // printing: the cashier hands the customer the wrong slip and only finds out later.
            PrintService thermalPrinter = resolvePrinter();
            if (thermalPrinter == null) {
                Log.warn("No usable receipt printer. Choose one in Settings > Printing.");
                return false;
            }

            // 3. Send raw data
            DocFlavor flavor = DocFlavor.BYTE_ARRAY.AUTOSENSE;
            Doc doc = new SimpleDoc(receiptData, flavor, null);
            DocPrintJob job = thermalPrinter.createPrintJob();

            // Set print attributes (optional)
            PrintRequestAttributeSet attributes = new HashPrintRequestAttributeSet();
            attributes.add(new Copies(1));

            job.print(doc, attributes);
            Log.info("Receipt sent to " + thermalPrinter.getName());
            return true;

        } catch (Exception e) {
            Log.error("Unexpected failure while printing", e);
            return false;
        }
    }

    /**
     * The printer to send to, or null when there is none.
     *
     * <p>Order: the printer chosen in Settings, then a name that looks like a receipt printer, then
     * nothing. Deliberately no silent fall back to the system default - in a shop that also has an
     * office printer that is how a receipt ends up on A4.
     */
    static PrintService resolvePrinter() {
        String chosen = AppConfig.get("print.printer", null);
        PrintService[] services = PrintServiceLookup.lookupPrintServices(null, null);

        if (chosen != null && !chosen.isBlank() && !chosen.startsWith("(system default)")) {
            for (PrintService service : services) {
                if (service.getName().equalsIgnoreCase(chosen.trim())) {
                    return service;
                }
            }
            Log.warn("The chosen receipt printer '" + chosen + "' is not installed on this computer.");
            return null;
        }

        // "(system default)" was chosen explicitly, so honouring the default is what was asked for.
        if (chosen != null && chosen.startsWith("(system default)")) {
            return PrintServiceLookup.lookupDefaultPrintService();
        }

        // Nothing chosen yet: a name that says it is a till printer is a better guess than the default.
        for (PrintService service : services) {
            String name = service.getName().toLowerCase();
            if (name.contains("thermal") || name.contains("receipt") || name.contains("pos")) {
                return service;
            }
        }
        return null;
    }

    /**
     * Characters per line for the configured roll.
     *
     * <p>58mm paper fits 32 characters at the printer's default font and 80mm fits 48. The ruled lines
     * were hardcoded to 32, so an 80mm printer used only two thirds of its width and the receipt looked
     * like it had been trimmed.
     */
    static int columns() {
        String width = AppConfig.get("print.width", "80mm");
        return width != null && width.startsWith("58") ? 32 : 48;
    }

    /**
     * Build ESC/POS raw data for the receipt.
     * ESC/POS commands reference:
     *   - 0x1B 0x64 n : feed n lines
     *   - 0x1B 0x61 n : align (0=left, 1=center, 2=right)
     *   - 0x1B 0x45 n : bold (1=on, 0=off)
     *   - 0x1D 0x56 0x42 0x00 : full cut
     *   - 0x0A : line feed
     */
    private byte[] generateEscPosReceipt() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        // --- Initial setup ---
        // Initialize printer
        out.write(0x1B); out.write(0x40);

        // --- Header (Shop name, address, phone) ---
        // Center align
        out.write(0x1B); out.write(0x61); out.write(1);
        // Bold on
        out.write(0x1B); out.write(0x45); out.write(1);
        // Shop name
        String shopTitle = shopName == null || shopName.isBlank() ? "Receipt" : shopName;
        out.write(shopTitle.getBytes("CP437"));
        out.write(0x0A);
        out.write(0x0A);
        // Bold off
        out.write(0x1B); out.write(0x45); out.write(0);

        // Address and phone come from this shop's own record. When the owner has not filled them
        // in yet the lines are left off - the receipt must never carry another shop's details.
        if (shopAddress != null && !shopAddress.isBlank()) {
            out.write(shopAddress.getBytes("CP437"));
            out.write(0x0A);
        }
        if (shopPhone != null && !shopPhone.isBlank()) {
            out.write(("Tel: " + shopPhone).getBytes("CP437"));
            out.write(0x0A);
        }

        // Separator line
        out.write(("=".repeat(columns())).getBytes("CP437"));
        out.write(0x0A);

        // Receipt metadata (left aligned)
        out.write(0x1B); out.write(0x61); out.write(0); // left align
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy HH:mm");
        out.write(("Receipt #: " + receiptNumber).getBytes("CP437"));
        out.write(0x0A);
        out.write(("Date: " + sdf.format(new Date())).getBytes("CP437"));
        out.write(0x0A);
        out.write(("Payment: " + paymentMethod).getBytes("CP437"));
        out.write(0x0A);

        // Separator
        out.write(("-".repeat(columns())).getBytes("CP437"));
        out.write(0x0A);

        // --- Items (header) ---
        out.write(0x1B); out.write(0x45); out.write(1); // bold on
        out.write(String.format("%-18s %4s %8s", "Item", "Qty", "Total").getBytes("CP437"));
        out.write(0x0A);
        out.write(0x1B); out.write(0x45); out.write(0); // bold off

        // Items list
        for (ModelCartItem item : items) {
            String name = item.GetProduct().getProductName();
            int qty = item.getQuantity();
            BigDecimal price = item.GetProduct().getUnitPrice();
            BigDecimal itemTotal = price.multiply(BigDecimal.valueOf(qty));

            if (name.length() > 18) name = name.substring(0, 16) + "..";
            String line = String.format("%-18s %4d R%7.2f", name, qty, itemTotal);
            out.write(line.getBytes("CP437"));
            out.write(0x0A);
        }

        // Separator
        out.write(("-".repeat(columns())).getBytes("CP437"));
        out.write(0x0A);

        // --- Totals ---
        out.write(String.format("Subtotal:     R%10.2f", subtotal).getBytes("CP437"));
        out.write(0x0A);
        // Included in the shelf price, not added to it.
        out.write(String.format("VAT incl. 15%%: R%7.2f", vat).getBytes("CP437"));
        out.write(0x0A);
        // Total bold
        out.write(0x1B); out.write(0x45); out.write(1);
        out.write(String.format("TOTAL:        R%11.2f", total).getBytes("CP437"));
        out.write(0x0A);
        out.write(0x1B); out.write(0x45); out.write(0);

        if (change > 0) {
            out.write(String.format("Change:       R%9.2f", change).getBytes("CP437"));
            out.write(0x0A);
        }

        // --- Payment QR, directly under the total ---
        // Printed after the sale is recorded, so this is the receipt of a settled payment: the code
        // is kept as the paper record of what was charged, and the link is printed in full beneath
        // it so the transaction can still be looked up if a phone cannot read the symbol.
        if (paymentLink != null && !paymentLink.trim().isEmpty()) {
            out.write(0x0A);
            out.write(0x1B); out.write(0x61); out.write(1);
            out.write("Scan to pay / payment link".getBytes("CP437"));
            out.write(0x0A);
            EscPosQr.write(out, paymentLink.trim());
            out.write(0x0A);
            out.write(paymentLink.trim().getBytes("CP437"));
            out.write(0x0A);
            out.write(0x1B); out.write(0x61); out.write(0);
        }

        if (orderCode != null && !orderCode.isBlank()) {
            out.write(0x0A);
            out.write(0x1B); out.write(0x61); out.write(1);
            out.write("Till order code - not a payment QR".getBytes("CP437"));
            out.write(0x0A);
            out.write("Scan at the till to clear this sale".getBytes("CP437"));
            out.write(0x0A);
            EscPosQr.write(out, orderCode.trim());
            out.write(0x0A);
            out.write(orderCode.trim().getBytes("CP437"));
            out.write(0x0A);
            out.write(0x1B); out.write(0x61); out.write(0);
        }

        // Separator
        out.write(("=".repeat(columns())).getBytes("CP437"));
        out.write(0x0A);

        // --- Footer (Brand, tagline, thank you) ---
        // Center align
        out.write(0x1B); out.write(0x61); out.write(1);
        out.write(0x1B); out.write(0x45); out.write(1);
        out.write(BRAND_NAME.getBytes("CP437"));
        out.write(0x0A);
        out.write(0x1B); out.write(0x45); out.write(0);

        out.write(TAGLINE.getBytes("CP437"));
        out.write(0x0A);
        out.write(THANK_YOU.getBytes("CP437"));
        out.write(0x0A);
        out.write(0x0A);

        // --- Feed and cut ---
        // Feed 3 lines
        out.write(0x1B); out.write(0x64); out.write(3);
        // Cut paper (full cut)
        out.write(0x1D); out.write(0x56); out.write(0x42); out.write(0x00);

        return out.toByteArray();
    }

    // ---------- Fallback: graphics-based printing (if you still need it) ----------
    public void printReceiptWithDialog() {
        // Keep for compatibility, but we strongly recommend using printToThermalPrinter()
    }
}