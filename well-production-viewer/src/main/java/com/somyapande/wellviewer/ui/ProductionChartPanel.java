package com.somyapande.wellviewer.ui;

import com.somyapande.wellviewer.model.ProductionRecord;
import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.labels.StandardXYToolTipGenerator;
import org.jfree.chart.plot.XYPlot;
import org.jfree.chart.renderer.xy.XYLineAndShapeRenderer;
import org.jfree.chart.ui.RectangleInsets;
import org.jfree.data.RangeType;
import org.jfree.data.time.Month;
import org.jfree.data.time.TimeSeries;
import org.jfree.data.time.TimeSeriesCollection;

import javax.swing.JPanel;
import java.awt.*;
import java.util.List;

/** Line chart of monthly oil and water rates for one well. */
public final class ProductionChartPanel extends JPanel {
    private static final Color OIL_COLOR = new Color(0, 130, 60);
    private static final Color WATER_COLOR = new Color(30, 100, 220);
    private static final Color GAS_COLOR = new Color(210, 50, 45);

    public final TimeSeries oil = new TimeSeries("Oil (bbl/d)");
    public final TimeSeries water = new TimeSeries("Water (bbl/d)");
    public final TimeSeries gas = new TimeSeries("Gas (Mscf/d)");

    public ProductionChartPanel() {
        super(new BorderLayout());

        TimeSeriesCollection liquids = new TimeSeriesCollection();
        liquids.addSeries(oil);
        liquids.addSeries(water);

        JFreeChart chart = ChartFactory
                .createTimeSeriesChart(null, "Month", "Oil/Water bbl/d", liquids, true, true, false);
        chart.setPadding(new RectangleInsets(5,5,5,25));

        XYPlot plot = chart.getXYPlot();
        plot.setNoDataMessage("No production data");
        plot.setBackgroundPaint(Color.WHITE);
        plot.setDomainGridlinePaint(Color.LIGHT_GRAY);
        plot.setRangeGridlinePaint(Color.LIGHT_GRAY);
        plot.getRenderer().setSeriesPaint(0, OIL_COLOR);
        plot.getRenderer().setSeriesPaint(1, WATER_COLOR);

        NumberAxis liquidAxis = (NumberAxis) plot.getRangeAxis();
        startAtZero(liquidAxis);
        addGas(plot, liquidAxis);
        
        ChartPanel chartPanel = new ChartPanel(chart);
        chartPanel.setPreferredSize(new Dimension(400, 220));
        add(chartPanel, BorderLayout.CENTER);
    }

    /** Plots gas as a second dataset against its own right-hand axis. */
    private void addGas(XYPlot plot, NumberAxis liquidAxis) {
        NumberAxis gasAxis = new NumberAxis("Gas (Mscf/d)");
        gasAxis.setLabelFont(liquidAxis.getLabelFont());
        gasAxis.setTickLabelFont(liquidAxis.getTickLabelFont());
        startAtZero(gasAxis);

        XYLineAndShapeRenderer gasRenderer = new XYLineAndShapeRenderer(true, false);
        gasRenderer.setSeriesPaint(0, GAS_COLOR);
        gasRenderer.setDefaultToolTipGenerator(StandardXYToolTipGenerator.getTimeSeriesInstance());

        plot.setRangeAxis(1, gasAxis);
        plot.setDataset(1, new TimeSeriesCollection(gas));
        plot.mapDatasetToRangeAxis(1, 1); // dataset 1 uses axis 1
        plot.setRenderer(1, gasRenderer);
    }
    /** Production rates are never negative, so keep the axis at zero or above. */
    private void startAtZero(NumberAxis axis) {
        axis.setRangeType(RangeType.POSITIVE);
        axis.setAutoRangeIncludesZero(true);
        axis.setAutoRangeMinimumSize(10); // sensible scale when every value is 0
    }

    public void setRecords(List<ProductionRecord> records) {
        oil.clear();
        water.clear();
        gas.clear();
        for (ProductionRecord r : records) {
            Month month = new Month(
                    r.getProductionDate().getMonthValue(),
                    r.getProductionDate().getYear());
            oil.addOrUpdate(month, r.getOilBblPerDay());
            water.addOrUpdate(month, r.getWaterBblPerDay());
            gas.addOrUpdate(month, r.getGasMscfPerDay());
        }
    }
}
