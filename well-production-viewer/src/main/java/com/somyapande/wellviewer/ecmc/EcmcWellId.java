package com.somyapande.wellviewer.ecmc;

/**
 * Builds the API well id Colorado production rows do not store as one column.
 * <p>
 * ECMC splits the API into {@code ApiCountyCode}, {@code ApiSequenceNumber}, and
 * {@code ApiSidetrack}. The state code is not a column. Colorado is {@code 05},
 * so a row with county {@code 001}, sequence {@code 05242}, and sidetrack {@code 00}
 * becomes {@code 05-001-05242-00}.
 * <p>
 * Each piece is trimmed. Leading zeros that the file already contains are kept
 * ({@code 001} stays {@code 001}).
 */
public final class EcmcWellId {

    /** Colorado's API state prefix. */
    public static final String COLORADO_STATE_CODE = "05";

    private EcmcWellId() {
    }

    /**
     * @return {@code 05-county-sequence-sidetrack}
     * @throws IllegalArgumentException when any piece is blank or the literal {@code NULL}
     */
    public static String format(String apiCountyCode, String apiSequenceNumber, String apiSidetrack) {
        return COLORADO_STATE_CODE
                + "-" + required(apiCountyCode, "ApiCountyCode")
                + "-" + required(apiSequenceNumber, "ApiSequenceNumber")
                + "-" + required(apiSidetrack, "ApiSidetrack");
    }

    private static String required(String raw, String column) {
        if (raw == null || raw.isBlank() || "NULL".equalsIgnoreCase(raw.trim())) {
            throw new IllegalArgumentException(column + " is blank");
        }
        return raw.trim();
    }
}
