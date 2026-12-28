package com.somyapande.wellviewer.ecmc;

import com.somyapande.wellviewer.model.WellStatus;

import java.util.Locale;
import java.util.Map;

/**
 * Maps an ECMC Form 7 {@code WellStatus} code onto {@link WellStatus}.
 * <p>
 * Official codes, and the bucket this project uses:
 * <ul>
 *   <li>{@code PR} producing, {@code AC} active &rarr; {@link WellStatus#ACTIVE}</li>
 *   <li>{@code SI} shut-in, {@code SO} suspended operations, {@code WO} waiting on completion
 *       &rarr; {@link WellStatus#SHUT_IN}</li>
 *   <li>{@code PA} plugged and abandoned, {@code TA} temporarily abandoned, {@code AB} abandoned
 *       &rarr; {@link WellStatus#ABANDONED}</li>
 *   <li>{@code DG} drilling &rarr; {@link WellStatus#DRILLING}</li>
 * </ul>
 * {@code TA} is {@link WellStatus#ABANDONED} in this project. ECMC's public dashboard sometimes
 * counts temporarily abandoned wells beside shut-in; keep this mapping unless the tests change.
 * <p>
 * A blank cell, the literal {@code NULL}, or a code that is not in the list becomes
 * {@link #UNKNOWN_FALLBACK}. The row is kept. One new code must not abort a year-long file,
 * and shut-in does not claim the well is producing, drilling, or abandoned.
 */
public final class EcmcStatusMapper {

    /** Status used when the ECMC code is blank or not one of the nine known codes. */
    public static final WellStatus UNKNOWN_FALLBACK = WellStatus.SHUT_IN;

    private static final Map<String, WellStatus> CODES = Map.of(
            "PR", WellStatus.ACTIVE,
            "AC", WellStatus.ACTIVE,
            "SI", WellStatus.SHUT_IN,
            "SO", WellStatus.SHUT_IN,
            "WO", WellStatus.SHUT_IN,
            "PA", WellStatus.ABANDONED,
            "TA", WellStatus.ABANDONED,
            "AB", WellStatus.ABANDONED,
            "DG", WellStatus.DRILLING);

    private EcmcStatusMapper() {
    }

    /**
     * @param ecmcCode raw {@code WellStatus} cell; may be null, blank, or {@code NULL}
     * @return the mapped status, or {@link #UNKNOWN_FALLBACK} when the code is not recognized
     */
    public static WellStatus toWellStatus(String ecmcCode) {
        String key = normalize(ecmcCode);
        if (key == null) {
            return UNKNOWN_FALLBACK;
        }
        WellStatus mapped = CODES.get(key);
        return mapped == null ? UNKNOWN_FALLBACK : mapped;
    }

    /**
     * @return {@code true} when {@code ecmcCode} is one of the nine known codes
     */
    public static boolean isKnownCode(String ecmcCode) {
        String key = normalize(ecmcCode);
        return key != null && CODES.containsKey(key);
    }

    /**
     * @return the trimmed upper-case code, or {@code null} when the cell is blank or literal NULL
     */
    private static String normalize(String ecmcCode) {
        if (ecmcCode == null || ecmcCode.isBlank()) {
            return null;
        }
        String trimmed = ecmcCode.trim();
        if ("NULL".equalsIgnoreCase(trimmed)) {
            return null;
        }
        return trimmed.toUpperCase(Locale.ROOT);
    }
}
