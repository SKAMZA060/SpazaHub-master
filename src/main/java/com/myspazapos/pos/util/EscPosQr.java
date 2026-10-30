package com.myspazapos.pos.util;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;

/**
 * Emits an ESC/POS QR code using the native {@code GS ( k} command set.
 *
 * <p>Done by the printer rather than by drawing pixels here: the scan quality stays crisp on 58mm
 * paper, and a 45-character payment link fits well inside one symbol.
 *
 * <p>The command is model 2, which is what a POS-80 expects. A clone that does not implement it
 * prints nothing at all rather than garbage - the code on screen remains the fallback.
 */
final class EscPosQr {

    private static final Charset CP437 = Charset.forName("CP437");

    /** Module size in dots. 6 is readable on 58mm paper without overflowing the width. */
    private static final byte MODULE_SIZE = 6;
    /** Error correction level M (48..51 are L, M, Q, H). Tolerates a smudge without bloat. */
    private static final byte ERROR_CORRECTION_M = 49;

    private EscPosQr() {
    }

    /**
     * Appends {@code payload} as a printed QR code.
     *
     * @param payload the text to encode, e.g. the gateway's payment link
     */
    static void write(ByteArrayOutputStream out, String payload) throws IOException {
        if (payload == null || payload.isEmpty()) {
            return;
        }
        byte[] data = payload.getBytes(CP437);

        // Model 2.
        writeCommand(out, new byte[] {0x31, 0x41, 0x32, 0x00});
        // Module size.
        writeCommand(out, new byte[] {0x31, 0x43, MODULE_SIZE});
        // Error correction.
        writeCommand(out, new byte[] {0x31, 0x45, ERROR_CORRECTION_M});
        // Store the data: 31 50 30 then the bytes.
        byte[] store = new byte[data.length + 3];
        store[0] = 0x31;
        store[1] = 0x50;
        store[2] = 0x30;
        System.arraycopy(data, 0, store, 3, data.length);
        writeCommand(out, store);
        // Print the stored symbol.
        writeCommand(out, new byte[] {0x31, 0x51, 0x30});
    }

    /**
     * Wraps a body in {@code GS ( k} with the little-endian length the printer expects.
     *
     * <p>{@code body} already begins with the {@code cn} and {@code fn} bytes, and the declared length
     * counts exactly what follows pH - so it is the body length, not the body length plus two.
     * Overstating it by two made the printer read past the command and print nothing.
     */
    private static void writeCommand(ByteArrayOutputStream out, byte[] body) throws IOException {
        int length = body.length;
        out.write(0x1D);
        out.write(0x28);
        out.write(0x6B);
        out.write(length & 0xFF);
        out.write((length >> 8) & 0xFF);
        out.write(body);
    }
}
