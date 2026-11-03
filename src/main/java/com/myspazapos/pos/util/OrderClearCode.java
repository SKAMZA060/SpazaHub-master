package com.myspazapos.pos.util;

/** QR payload for clearing an already recorded Retail sale at this till. */
public final class OrderClearCode {

    private static final String PREFIX = "SPAZA-ORDER:";

    private OrderClearCode() {
    }

    public static String encode(long saleId) {
        if (saleId <= 0) {
            throw new IllegalArgumentException("An order code needs a recorded sale ID");
        }
        return PREFIX + saleId;
    }

    public static boolean isOrderCode(String scanned) {
        return scanned != null
                && scanned.trim().regionMatches(true, 0, PREFIX, 0, PREFIX.length());
    }

    public static Long decode(String scanned) {
        if (!isOrderCode(scanned)) {
            return null;
        }
        try {
            long saleId = Long.parseLong(scanned.trim().substring(PREFIX.length()).trim());
            return saleId > 0 ? saleId : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
