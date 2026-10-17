package com.somyapande.wellviewer.repository;

/**
 * Checked-style runtime failure when reading or parsing the data store.
 * Callers (service/UI) catch this for recoverable user-facing errors.
 */
public class DataAccessException extends RuntimeException {

    public DataAccessException(String message) {
        super(message);
    }

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}
