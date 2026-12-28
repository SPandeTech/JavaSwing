package com.somyapande.wellviewer.ecmc;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EcmcWellIdTest {

    @Test
    void formatsColoradoApiAndKeepsLeadingZeros() {
        assertEquals("05-001-05242-00", EcmcWellId.format("001", "05242", "00"));
        assertEquals("05-043-06216-00", EcmcWellId.format("043", "06216", "00"));
        assertEquals("05-063-06353-00", EcmcWellId.format("063", "06353", "00"));
    }

    @Test
    void trimsEachApiPiece() {
        assertEquals("05-001-05242-00", EcmcWellId.format(" 001 ", "05242  ", " 00"));
    }

    @Test
    void rejectsBlankOrLiteralNullPieces() {
        assertThrows(IllegalArgumentException.class, () -> EcmcWellId.format(" ", "05242", "00"));
        assertThrows(IllegalArgumentException.class, () -> EcmcWellId.format("001", "NULL", "00"));
        assertThrows(IllegalArgumentException.class, () -> EcmcWellId.format("001", "05242", null));
    }
}
