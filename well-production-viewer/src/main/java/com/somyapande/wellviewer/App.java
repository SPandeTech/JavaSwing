package com.somyapande.wellviewer;

import com.somyapande.wellviewer.repository.CsvProductionRepository;
import com.somyapande.wellviewer.repository.DataAccessException;
import com.somyapande.wellviewer.repository.ProductionRepository;
import com.somyapande.wellviewer.service.WellService;
import com.somyapande.wellviewer.ui.MainFrame;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;

/**
 * Application entry point.
 * <p>
 * Wires the CSV repository into {@link WellService} and launches the Swing UI
 * on the Event Dispatch Thread (EDT). To switch to JDBC later, replace the
 * repository construction in {@link #createService()} with a
 * {@code JdbcProductionRepository} implementing {@link ProductionRepository}.
 */
public final class App {

    private static final Logger log = LoggerFactory.getLogger(App.class);

    private App() {
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> { //UI creation runs on the EDT (Event Dispatch Thread)
            setLookAndFeel();
            try {
                WellService service = createService();
                MainFrame frame = new MainFrame(service, App::createService);
                frame.setVisible(true);
                log.info("Well Production Viewer started");
            } catch (DataAccessException e) {
                log.error("Failed to start application", e);
                JOptionPane.showMessageDialog(
                        null,
                        "Could not load well data:\n" + e.getMessage(),
                        "Startup Error",
                        JOptionPane.ERROR_MESSAGE);
            }
        });
    }

    /**
     * Builds a fresh service backed by the bundled 2025 ECMC production report.
     * Used at startup and when the user chooses Refresh.
     */
    static WellService createService() {
        ProductionRepository repository = new CsvProductionRepository();
        return new WellService(repository);
    }

    private static void setLookAndFeel() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (ClassNotFoundException
                 | InstantiationException
                 | IllegalAccessException
                 | UnsupportedLookAndFeelException e) {
            log.warn("Could not set system look and feel; using default", e);
        }
    }
}
