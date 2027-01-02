package com.somyapande.wellviewer.ui;

import com.somyapande.wellviewer.model.ProductionRecord;
import com.somyapande.wellviewer.model.Well;
import com.somyapande.wellviewer.service.ProductionSummary;

import javax.swing.*;
import java.awt.BorderLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.List;

/**
 * Right-hand detail view: well metadata, production table, and summary metrics.
 * Displays values provided by the service; does not compute averages itself.
 */
public final class WellDetailPanel extends JPanel {

    private final JLabel titleLabel = new JLabel("Select a well");
    private final JTextArea infoArea = new JTextArea(6, 40);
    private final ProductionTableModel productionModel = new ProductionTableModel();
    private final JTable productionTable = new JTable(productionModel);
    private final JLabel summaryLabel = new JLabel(" ");
    private final ProductionChartPanel chartPanel = new ProductionChartPanel();

    public WellDetailPanel() {
        super(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        titleLabel.setFont(titleLabel.getFont().deriveFont(Font.BOLD, 16f));

        infoArea.setEditable(false);
        infoArea.setOpaque(false);
        infoArea.setLineWrap(true);
        infoArea.setWrapStyleWord(true);

        productionTable.setFillsViewportHeight(true);
        productionTable.setAutoCreateRowSorter(true);
        productionTable.getTableHeader().setReorderingAllowed(false);

        summaryLabel.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));

        JPanel header = new JPanel(new BorderLayout(4, 4));
        header.add(titleLabel, BorderLayout.NORTH);
        header.add(infoArea, BorderLayout.CENTER);

        JPanel center = new JPanel(new BorderLayout(4, 4));
        center.add(new JLabel("Monthly production history"), BorderLayout.NORTH);
        JSplitPane split = new JSplitPane(
                JSplitPane.VERTICAL_SPLIT, new JScrollPane(productionTable), chartPanel);
        split.setResizeWeight(0.5);
        center.add(split, BorderLayout.CENTER);

        JPanel summaryPanel = new JPanel(new GridLayout(1, 1));
        summaryPanel.setBorder(BorderFactory.createTitledBorder("Summary"));
        summaryPanel.add(summaryLabel);

        add(header, BorderLayout.NORTH);
        add(center, BorderLayout.CENTER);
        add(summaryPanel, BorderLayout.SOUTH);

        clear();
    }

    public void showWell(Well well, List<ProductionRecord> history, ProductionSummary summary) {
        if (well == null) {
            clear();
            return;
        }

        titleLabel.setText(well.getName());
        infoArea.setText(formatDetails(well));
        infoArea.setCaretPosition(0);
        productionModel.setRecords(history);
        chartPanel.setRecords(history);

        if (summary == null || summary.isEmpty()) {
            summaryLabel.setText("No production history for this well.");
        } else {
            ProductionRecord latest = summary.getLatestRecord().orElseThrow();
            summaryLabel.setText(String.format(
                    "<html>Months: %d<br/>"
                            + "Avg oil: <b>%.1f</b> bbl/d &nbsp; Avg gas: <b>%.1f</b> Mscf/d &nbsp; "
                            + "Avg water: <b>%.1f</b> bbl/d<br/>"
                            + "Latest (%s): oil %.1f &nbsp; gas %.1f &nbsp; water %.1f</html>",
                    summary.getMonthCount(),
                    summary.getAverageOilBblPerDay(),
                    summary.getAverageGasMscfPerDay(),
                    summary.getAverageWaterBblPerDay(),
                    latest.getProductionDate(),
                    latest.getOilBblPerDay(),
                    latest.getGasMscfPerDay(),
                    latest.getWaterBblPerDay()));
        }
    }

    /**
     * Detail text for one well. Operator is omitted when the source has none.
     * A missing completion date is shown as {@code N/A} (ECMC production files
     * do not include that date).
     */
    static String formatDetails(Well well) {
        String completion = well.getCompletionDate() == null
                ? "N/A"
                : well.getCompletionDate().toString();
        StringBuilder text = new StringBuilder();
        text.append("API / ID: ").append(well.getId()).append('\n');
        if (!well.getOperator().isBlank()) {
            text.append("Operator: ").append(well.getOperator()).append('\n');
        }
        text.append("Field: ").append(well.getField()).append('\n');
        text.append("Location: ").append(well.getLocation()).append('\n');
        text.append("Status: ").append(well.getStatus()).append('\n');
        text.append("Completion date: ").append(completion);
        return text.toString();
    }

    public void clear() {
        titleLabel.setText("Select a well");
        infoArea.setText("Choose a well from the list to view details and production history.");
        productionModel.setRecords(List.of());
        chartPanel.setRecords(List.of());
        summaryLabel.setText(" ");
    }
}
