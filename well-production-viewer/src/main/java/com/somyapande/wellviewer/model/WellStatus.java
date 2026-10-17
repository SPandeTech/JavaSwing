package com.somyapande.wellviewer.model;

/**
 * Operational status of a well.
 * <p>
 * Kept as an enum so the UI can filter by a closed set of values and CSV parsing
 * can reject unknown status strings instead of silently accepting typos.
 */
public enum WellStatus {
    ACTIVE,
    SHUT_IN,
    ABANDONED,
    DRILLING;

    /**
     * Parses a CSV status token (case-insensitive, allows spaces or hyphens).
     *
     * @param raw status text from CSV
     * @return matching status
     * @throws IllegalArgumentException if the value is null/blank/unknown
     */
    public static WellStatus fromCsv(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Well status is blank");
        }
        String normalized = raw.trim().toUpperCase().replace(' ', '_').replace('-', '_');
        return WellStatus.valueOf(normalized);
    }
}
