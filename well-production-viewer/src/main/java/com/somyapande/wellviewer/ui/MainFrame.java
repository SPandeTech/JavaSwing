package com.somyapande.wellviewer.ui;

import com.somyapande.wellviewer.model.ProductionRecord;
import com.somyapande.wellviewer.model.Well;
import com.somyapande.wellviewer.model.WellStatus;
import com.somyapande.wellviewer.repository.DataAccessException;
import com.somyapande.wellviewer.service.ProductionSummary;
import com.somyapande.wellviewer.service.WellService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JSplitPane;
import javax.swing.KeyStroke;
import javax.swing.WindowConstants;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.List;
import java.util.function.Supplier;

/**
 * Main application window. Orchestrates panels and delegates all business work to {@link WellService}.
 */
public final class MainFrame extends JFrame {

    private static final Logger log = LoggerFactory.getLogger(MainFrame.class);

    private WellService wellService;
    private final Supplier<WellService> serviceFactory;
    private final WellListPanel listPanel = new WellListPanel();
    private final WellDetailPanel detailPanel = new WellDetailPanel();

    /**
     * @param wellService    initial service instance
     * @param serviceFactory creates a fresh service for Refresh (reload CSV)
     */
    public MainFrame(WellService wellService, Supplier<WellService> serviceFactory) {
        super("Well Production Viewer");
        this.wellService = wellService;
        this.serviceFactory = serviceFactory;

        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(960, 600));
        setPreferredSize(new Dimension(1100, 700));

        listPanel.setFilterHandler(this::applyFilters);
        listPanel.addWellSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                showSelectedWell();
            }
        });

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, listPanel, detailPanel);
        split.setResizeWeight(0.42);
        split.setContinuousLayout(true);

        setJMenuBar(buildMenuBar());
        add(split, BorderLayout.CENTER);

        pack();
        setLocationRelativeTo(null);
        applyFilters(listPanel.getSearchText(), listPanel.getSelectedStatusFilter());
    }

    private JMenuBar buildMenuBar() {
        JMenuBar bar = new JMenuBar();

        JMenu fileMenu = new JMenu("File");
        fileMenu.setMnemonic(KeyEvent.VK_F);

        JMenuItem refreshItem = new JMenuItem("Refresh");
        refreshItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_R, InputEvent.CTRL_DOWN_MASK));
        refreshItem.addActionListener(e -> refreshData());

        JMenuItem exitItem = new JMenuItem("Exit");
        exitItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_Q, InputEvent.CTRL_DOWN_MASK));
        exitItem.addActionListener(e -> dispose());

        fileMenu.add(refreshItem);
        fileMenu.addSeparator();
        fileMenu.add(exitItem);

        JMenu helpMenu = new JMenu("Help");
        helpMenu.setMnemonic(KeyEvent.VK_H);
        JMenuItem aboutItem = new JMenuItem("About");
        aboutItem.addActionListener(e -> AboutDialog.show(this));
        helpMenu.add(aboutItem);

        bar.add(fileMenu);
        bar.add(helpMenu);
        return bar;
    }

    private void applyFilters(String nameQuery, WellStatus status) {
        try {
            List<Well> wells = wellService.filterWells(nameQuery, status);
            listPanel.setWells(wells);
            if (listPanel.getSelectedWell() == null) {
                detailPanel.clear();
            } else {
                showSelectedWell();
            }
        } catch (DataAccessException ex) {
            handleDataError("Could not filter wells", ex);
        }
    }

    private void showSelectedWell() {
        Well well = listPanel.getSelectedWell();
        if (well == null) {
            detailPanel.clear();
            return;
        }
        try {
            List<ProductionRecord> history = wellService.getProductionHistory(well.getId());
            ProductionSummary summary = wellService.summarizeProduction(well.getId());
            detailPanel.showWell(well, history, summary);
        } catch (DataAccessException ex) {
            handleDataError("Could not load production for " + well.getName(), ex);
        }
    }

    private void refreshData() {
        try {
            wellService = serviceFactory.get();
            applyFilters(listPanel.getSearchText(), listPanel.getSelectedStatusFilter());
            log.info("Data refreshed from CSV resources");
        } catch (DataAccessException ex) {
            handleDataError("Could not refresh data", ex);
        }
    }

    private void handleDataError(String userMessage, DataAccessException ex) {
        log.error(userMessage, ex);
        JOptionPane.showMessageDialog(
                this,
                userMessage + ":\n" + ex.getMessage(),
                "Data Error",
                JOptionPane.ERROR_MESSAGE);
    }
}
