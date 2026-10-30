package com.myspazapos.pos.util;

import javax.print.Doc;
import javax.print.DocFlavor;
import javax.print.DocPrintJob;
import javax.print.PrintService;
import javax.print.PrintServiceLookup;
import javax.print.SimpleDoc;
import javax.print.attribute.HashPrintRequestAttributeSet;
import javax.print.attribute.PrintRequestAttributeSet;
import javax.print.attribute.standard.Copies;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.Charset;
import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * Prints a payment invitation the customer can take to their phone.
 *
 * <p>Deliberately not a {@link ReceiptPrinter} with a flag: a receipt closes a settled sale, and this
 * is printed while the money is still owed. Sharing one document would either print a dead code next
 * to a paid total, or print "TOTAL" over an amount nobody has paid yet.
 */
public class PaymentSlipPrinter {

    private static final Charset CP437 = Charset.forName("CP437");
    private static final String RULE = "--------------------------------\n";

    private final String shopName;
    private final String shopAddress;
    private final BigDecimal amount;
    private final String paymentLink;
    private final String reference;

    /**
     * @param amount what is still to be paid
     * @param paymentLink the gateway's payment link, rendered as a QR code
     * @param reference the till's reference for the sale, or null to omit it
     */
    public PaymentSlipPrinter(String shopName, String shopAddress, BigDecimal amount,
                              String paymentLink, String reference) {
        this.shopName = shopName;
        this.shopAddress = shopAddress;
        this.amount = amount;
        this.paymentLink = paymentLink;
        this.reference = reference;
    }

    /** Sends the slip to the thermal printer. */
    public void print() {
        if (paymentLink == null || paymentLink.trim().isEmpty()) {
            System.err.println("No payment link to print.");
            return;
        }
        try {
            byte[] data = generate();
            PrintService printer = findThermalPrinter();
            if (printer == null) {
                System.err.println("No printer available.");
                return;
            }
            DocFlavor flavor = DocFlavor.BYTE_ARRAY.AUTOSENSE;
            Doc doc = new SimpleDoc(data, flavor, null);
            DocPrintJob job = printer.createPrintJob();
            PrintRequestAttributeSet attributes = new HashPrintRequestAttributeSet();
            attributes.add(new Copies(1));
            job.print(doc, attributes);
            System.out.println("Pay slip sent to " + printer.getName());
        } catch (Exception e) {
            // A printer problem must never abort a payment that is already in progress.
            System.err.println("Pay slip print failed (non-fatal): " + e.getMessage());
        }
    }

    private PrintService findThermalPrinter() {
        PrintService[] services = PrintServiceLookup.lookupPrintServices(null, null);
        for (PrintService service : services) {
            String name = service.getName().toLowerCase();
            if (name.contains("thermal") || name.contains("receipt") || name.contains("pos")) {
                return service;
            }
        }
        return PrintServiceLookup.lookupDefaultPrintService();
    }

    private byte[] generate() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        // Reset the printer, then centre everything.
        out.write(0x1B); out.write(0x40);
        out.write(0x1B); out.write(0x61); out.write(1);

        out.write(BOLD_ON);
        out.write(((shopName == null ? "" : shopName) + "\n").getBytes(CP437));
        out.write(BOLD_OFF);
        if (shopAddress != null && !shopAddress.isEmpty()) {
            out.write((shopAddress + "\n").getBytes(CP437));
        }
        out.write(new SimpleDateFormat("yyyy-MM-dd HH:mm").format(new Date()).getBytes(CP437));
        out.write(RULE.getBytes(CP437));

        out.write(BOLD_ON);
        out.write("PAYMENT INVITATION\n".getBytes(CP437));
        out.write(BOLD_OFF);
        out.write(RULE.getBytes(CP437));

        out.write("Amount to pay\n".getBytes(CP437));
        // Double height and width, so the figure is readable across a counter.
        out.write(0x1D); out.write(0x21); out.write(0x11);
        out.write(String.format("R %.2f\n", amount == null ? 0d : amount.doubleValue())
                .getBytes(CP437));
        out.write(0x1D); out.write(0x21); out.write(0x00);
        if (reference != null && !reference.trim().isEmpty()) {
            out.write(("Ref: " + reference.trim() + "\n").getBytes(CP437));
        }
        out.write(RULE.getBytes(CP437));

        out.write(BOLD_ON);
        out.write("SCAN TO PAY\n".getBytes(CP437));
        out.write(BOLD_OFF);
        EscPosQr.write(out, paymentLink.trim());
        out.write(RULE.getBytes(CP437));

        out.write("If the code does not scan, open\n".getBytes(CP437));
        out.write("or type this link:\n".getBytes(CP437));
        out.write((paymentLink.trim() + "\n").getBytes(CP437));
        out.write(RULE.getBytes(CP437));

        out.write("Keep this slip. Hand it to the\n".getBytes(CP437));
        out.write("cashier once you have paid.\n".getBytes(CP437));
        out.write("\n\n".getBytes(CP437));
        out.write(0x1B); out.write(0x64); out.write(3);
        out.write(0x1D); out.write(0x56); out.write(0x42); out.write(0x00);
        return out.toByteArray();
    }

    private static final byte[] BOLD_ON = {0x1B, 0x45, 0x01};
    private static final byte[] BOLD_OFF = {0x1B, 0x45, 0x00};
}
