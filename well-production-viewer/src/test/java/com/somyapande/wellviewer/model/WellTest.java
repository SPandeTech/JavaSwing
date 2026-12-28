package com.somyapande.wellviewer.model;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class WellTest {

    @Test
    void legacyConstructorKeepsEmptyOperatorAndCompletionDate() {
        Well well = new Well(
                "42-501-41201",
                "Eagle Ford A-1",
                "Eagle Ford",
                "Karnes County TX",
                WellStatus.ACTIVE,
                LocalDate.of(2019, 3, 15));

        assertEquals("", well.getOperator());
        assertEquals(LocalDate.of(2019, 3, 15), well.getCompletionDate());
    }

    @Test
    void nullOperatorIsStoredAsEmptyAndCompletionDateMayBeNull() {
        Well well = new Well(
                "05-001-05242-00",
                "Clifford Causey 10",
                null,
                "DSND",
                "Colorado (County 001)",
                WellStatus.ACTIVE,
                null);

        assertEquals("", well.getOperator());
        assertNull(well.getCompletionDate());
    }

    @Test
    void idIsStillRequired() {
        NullPointerException ex = assertThrows(NullPointerException.class, () -> new Well(
                null, "Name", "Field", "Location", WellStatus.ACTIVE, LocalDate.of(2020, 1, 1)));
        assertEquals("id", ex.getMessage());
    }
}
