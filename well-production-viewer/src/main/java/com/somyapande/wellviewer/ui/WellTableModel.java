package com.somyapande.wellviewer.ui;

import com.somyapande.wellviewer.model.Well;

import javax.swing.table.AbstractTableModel;
import java.util.ArrayList;
import java.util.List;

/**
 * Read-only table model for the well list. Presentation only — no filtering logic.
 */
final class WellTableModel extends AbstractTableModel {

    private static final String[] COLUMNS = {"Name", "Field", "Status", "Location"};

    private final List<Well> wells = new ArrayList<>();

    void setWells(List<Well> newWells) {
        wells.clear();
        if (newWells != null) {
            wells.addAll(newWells);
        }
        fireTableDataChanged();
    }

    Well getWellAt(int row) {
        if (row < 0 || row >= wells.size()) {
            return null;
        }
        return wells.get(row);
    }

    @Override
    public int getRowCount() {
        return wells.size();
    }

    @Override
    public int getColumnCount() {
        return COLUMNS.length;
    }

    @Override
    public String getColumnName(int column) {
        return COLUMNS[column];
    }

    @Override
    public Object getValueAt(int rowIndex, int columnIndex) {
        Well well = wells.get(rowIndex);
        return switch (columnIndex) {
            case 0 -> well.getName();
            case 1 -> well.getField();
            case 2 -> well.getStatus().name();
            case 3 -> well.getLocation();
            default -> "";
        };
    }
}
