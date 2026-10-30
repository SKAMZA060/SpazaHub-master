package com.myspazapos.pos.util;

import java.io.IOException;

/**
 * The server answered, and the answer was a refusal.
 *
 * <p>{@link IOException} alone cannot tell "the network is down" apart from "the server said no".
 * The till has to: a dropped connection means the sale is still valid and must be queued for sync,
 * while a rejection means it must not be retried forever.
 */
public class ApiHttpException extends IOException {

    private final int statusCode;

    public ApiHttpException(int statusCode, String message) {
        super(message);
        this.statusCode = statusCode;
    }

    public int getStatusCode() {
        return statusCode;
    }
}
