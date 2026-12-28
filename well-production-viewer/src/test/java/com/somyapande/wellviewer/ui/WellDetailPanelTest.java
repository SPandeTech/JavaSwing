package com.somyapande.wellviewer.ui;

import com.somyapande.wellviewer.model.Well;
import com.somyapande.wellviewer.model.WellStatus;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WellDetailPanelTest {

    @Test
    void showsOperatorAndNaWhenCompletionDateIsMissing() {
        Well well = new Well(
                "05-001-05242-00",
                "Clifford Causey 10",
                "INVESTMENT EQUIPMENT LLC",
                "DSND",
                "Colorado (County 001)",
                WellStatus.ACTIVE,
                null);

        assertEquals(String.join("\n",
                "API / ID: 05-001-05242-00",
                "Operator: INVESTMENT EQUIPMENT LLC",
                "Field: DSND",
                "Location: Colorado (County 001)",
                "Status: ACTIVE",
                "Completion date: N/A"), WellDetailPanel.formatDetails(well));
    }

    @Test
    void bundledWellOmitsOperatorAndShowsCompletionDate() {
        Well well = new Well(
                "42-501-41201",
                "Eagle Ford A-1",
                "Eagle Ford",
                "Karnes County TX",
                WellStatus.ACTIVE,
                LocalDate.of(2019, 3, 15));

        assertEquals(String.join("\n",
                "API / ID: 42-501-41201",
                "Field: Eagle Ford",
                "Location: Karnes County TX",
                "Status: ACTIVE",
                "Completion date: 2019-03-15"), WellDetailPanel.formatDetails(well));
    }
}
