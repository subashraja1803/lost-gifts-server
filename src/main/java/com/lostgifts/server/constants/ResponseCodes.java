package com.lostgifts.server.constants;

/**
 * Response codes shared across authentication and registration endpoints.
 */
public final class ResponseCodes {

    private ResponseCodes() {
    }

    public static final int INTERNAL_SERVER_ERROR = 0;
    public static final int SUCCESS = 1;
    public static final int INVALID_PASSWORD_OR_OTP_MISMATCH = 2;
    public static final int INVALID_USER_OR_DB_ERROR = 3;
}
