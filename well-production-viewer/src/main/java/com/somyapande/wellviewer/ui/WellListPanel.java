package com.somyapande.wellviewer.ui;

import com.somyapande.wellviewer.model.Well;
import com.somyapande.wellviewer.model.WellStatus;

import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.event.ListSelectionListener;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.ActionListener;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Left-hand well browser: search by name, filter by status, select a well.
 * Filtering is delegated to the service via a callback — this panel only collects UI input.
 */
public final class WellListPanel extends JPanel {

    private final WellTableModel tableModel = new WellTableModel();
    private final JTable table = new JTable(tableModel);
    private final JTextField searchField = new JTextField(16);
    private final JComboBox<String> statusFilter = new JComboBox<>();

    private BiConsumer<String, WellStatus> filterHandler = (name, status) -> { };

    public WellListPanel() {
        super(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        DefaultComboBoxModel<String> statusModel = new DefaultComboBoxModel<>();
        statusModel.addElement("All statuses");
        for (WellStatus status : WellStatus.values()) {
            statusModel.addElement(status.name());
        }
        statusFilter.setModel(statusModel);

        JPanel filters = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        filters.add(new JLabel("Search:"));
        filters.add(searchField);
        filters.add(new JLabel("Status:"));
        filters.add(statusFilter);

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoCreateRowSorter(true);
        table.setFillsViewportHeight(true);
        table.getTableHeader().setReorderingAllowed(false);

        add(filters, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);

        DocumentListener searchListener = new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                notifyFilterChanged();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                notifyFilterChanged();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                notifyFilterChanged();
            }
        };
        searchField.getDocument().addDocumentListener(searchListener);

        ActionListener statusListener = e -> notifyFilterChanged();
        statusFilter.addActionListener(statusListener);
    }

    public void setFilterHandler(BiConsumer<String, WellStatus> filterHandler) {
        this.filterHandler = filterHandler == null ? (n, s) -> { } : filterHandler;
    }

    public void addWellSelectionListener(ListSelectionListener listener) {
        table.getSelectionModel().addListSelectionListener(listener);
    }

    public void setWells(List<Well> wells) {
        Well selected = getSelectedWell();
        String selectedId = selected == null ? null : selected.getId();
        tableModel.setWells(wells);
        if (selectedId != null) {
            for (int i = 0; i < tableModel.getRowCount(); i++) {
                Well well = tableModel.getWellAt(i);
                if (well != null && selectedId.equals(well.getId())) {
                    int viewRow = table.convertRowIndexToView(i);
                    if (viewRow >= 0) {
                        table.setRowSelectionInterval(viewRow, viewRow);
                    }
                    return;
                }
            }
        }
        table.clearSelection();
    }

    public Well getSelectedWell() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            return null;
        }
        int modelRow = table.convertRowIndexToModel(viewRow);
        return tableModel.getWellAt(modelRow);
    }

    public String getSearchText() {
        return searchField.getText();
    }

    public WellStatus getSelectedStatusFilter() {
        int index = statusFilter.getSelectedIndex();
        if (index <= 0) {
            return null;
        }
        return WellStatus.valueOf((String) statusFilter.getSelectedItem());
    }

    private void notifyFilterChanged() {
        filterHandler.accept(getSearchText(), getSelectedStatusFilter());
    }
}
