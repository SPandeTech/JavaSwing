package com.somyapande.wellviewer.ui;

import com.somyapande.wellviewer.model.ProductionRecord;

import javax.swing.table.AbstractTableModel;
import java.util.ArrayList;
import java.util.List;

/**
 * Read-only table model for monthly production history.
 */
final class ProductionTableModel extends AbstractTableModel {

    private static final String[] COLUMNS = {
            "Month", "Oil (bbl/d)", "Gas (Mscf/d)", "Water (bbl/d)"
    };

    private final List<ProductionRecord> records = new ArrayList<>();

    void setRecords(List<ProductionRecord> newRecords) {
        records.clear();
        if (newRecords != null) {
            records.addAll(newRecords);
        }
        fireTableDataChanged();
    }

    @Override
    public int getRowCount() {
        return records.size();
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
        ProductionRecord record = records.get(rowIndex);
        return switch (columnIndex) {
            case 0 -> record.getProductionDate().toString();
            case 1 -> formatRate(record.getOilBblPerDay());
            case 2 -> formatRate(record.getGasMscfPerDay());
            case 3 -> formatRate(record.getWaterBblPerDay());
            default -> "";
        };
    }

    private static String formatRate(double value) {
        return String.format("%.1f", value);
    }
}
