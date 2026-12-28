package com.somyapande.wellviewer.ecmc;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EcmcValuesTest {

    @Test
    void literalNullAndBlankVolumesAreZero() {
        assertEquals(0.0, EcmcValues.volume(null), 0.0);
        assertEquals(0.0, EcmcValues.volume(""), 0.0);
        assertEquals(0.0, EcmcValues.volume("   "), 0.0);
        assertEquals(0.0, EcmcValues.volume("NULL"), 0.0);
        assertEquals(0.0, EcmcValues.volume(" null "), 0.0);
        assertEquals(51.0, EcmcValues.volume("51"), 0.0);
        assertEquals(40.5, EcmcValues.volume(" 40.5 "), 0.0);
    }

    @Test
    void daysTreatNullBlankAndNonPositiveAsZero() {
        assertEquals(0, EcmcValues.daysProduced(null));
        assertEquals(0, EcmcValues.daysProduced(""));
        assertEquals(0, EcmcValues.daysProduced("NULL"));
        assertEquals(0, EcmcValues.daysProduced("0"));
        assertEquals(0, EcmcValues.daysProduced("-4"));
        assertEquals(23, EcmcValues.daysProduced("23"));
        assertEquals(23, EcmcValues.daysProduced("23.0"));
    }

    @Test
    void dailyRateIsZeroWhenDaysAreNotPositive() {
        assertEquals(0.0, EcmcValues.dailyRate(80.0, 0), 0.0);
        assertEquals(0.0, EcmcValues.dailyRate(80.0, -5), 0.0);
        assertFalse(Double.isNaN(EcmcValues.dailyRate(80.0, 0)));
        assertFalse(Double.isInfinite(EcmcValues.dailyRate(80.0, 0)));
        assertEquals(51.0 / 23.0, EcmcValues.dailyRate(51.0, 23), 1e-9);
    }

    @Test
    void rejectsTextThatIsNotANumber() {
        assertThrows(IllegalArgumentException.class, () -> EcmcValues.volume("abc"));
        assertThrows(IllegalArgumentException.class, () -> EcmcValues.daysProduced("n/a"));
    }
}
