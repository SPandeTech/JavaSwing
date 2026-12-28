package com.somyapande.wellviewer.ecmc;

import com.somyapande.wellviewer.model.WellStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EcmcStatusMapperTest {

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({
            "PR, ACTIVE",
            "AC, ACTIVE",
            "SI, SHUT_IN",
            "SO, SHUT_IN",
            "WO, SHUT_IN",
            "PA, ABANDONED",
            "TA, ABANDONED",
            "AB, ABANDONED",
            "DG, DRILLING"
    })
    void mapsEachOfficialCode(String code, WellStatus expected) {
        assertEquals(expected, EcmcStatusMapper.toWellStatus(code));
        assertTrue(EcmcStatusMapper.isKnownCode(code));
    }

    @Test
    void trimsAndIgnoresCase() {
        assertEquals(WellStatus.ACTIVE, EcmcStatusMapper.toWellStatus(" pr "));
        assertEquals(WellStatus.DRILLING, EcmcStatusMapper.toWellStatus("dg"));
        assertTrue(EcmcStatusMapper.isKnownCode(" ac "));
    }

    @Test
    void blankLiteralNullAndUnknownCodesFallBackToShutIn() {
        assertEquals(WellStatus.SHUT_IN, EcmcStatusMapper.toWellStatus(null));
        assertEquals(WellStatus.SHUT_IN, EcmcStatusMapper.toWellStatus(""));
        assertEquals(WellStatus.SHUT_IN, EcmcStatusMapper.toWellStatus("   "));
        assertEquals(WellStatus.SHUT_IN, EcmcStatusMapper.toWellStatus("NULL"));
        assertEquals(WellStatus.SHUT_IN, EcmcStatusMapper.toWellStatus("null"));
        assertEquals(WellStatus.SHUT_IN, EcmcStatusMapper.toWellStatus("ZZ"));

        assertFalse(EcmcStatusMapper.isKnownCode(null));
        assertFalse(EcmcStatusMapper.isKnownCode(""));
        assertFalse(EcmcStatusMapper.isKnownCode("NULL"));
        assertFalse(EcmcStatusMapper.isKnownCode("ZZ"));
    }
}
