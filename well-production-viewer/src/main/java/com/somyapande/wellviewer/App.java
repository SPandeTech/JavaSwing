package com.somyapande.wellviewer;

import com.somyapande.wellviewer.repository.EcmcSqliteImporter;
import com.somyapande.wellviewer.repository.JdbcProductionRepository;
import com.somyapande.wellviewer.repository.ProductionRepository;
import com.somyapande.wellviewer.repository.SqliteDatabase;
import com.somyapande.wellviewer.service.WellService;
import com.somyapande.wellviewer.ui.MainFrame;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.BorderFactory;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;
import javax.swing.WindowConstants;
import java.awt.BorderLayout;
import java.awt.Frame;
import java.util.concurrent.ExecutionException;

/**
 * Application entry point.
 * <p>
 * Opens (or creates) the SQLite file, imports the bundled ECMC CSV once, and
 * serves wells through {@link JdbcProductionRepository}. Later launches skip
 * the 150 MB CSV. Startup load runs off the Event Dispatch Thread so the
 * first import does not freeze the UI.
 */
public final class App {

    private static final Logger log = LoggerFactory.getLogger(App.class);

    private static SqliteDatabase database;

    private App() {
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            setLookAndFeel();
            JDialog loading = showLoadingDialog();
            new SwingWorker<WellService, Void>() {
                @Override
                protected WellService doInBackground() {
                    return createService();
                }

                @Override
                protected void done() {
                    loading.dispose();
                    try {
                        WellService service = get();
                        MainFrame frame = new MainFrame(service, App::createService);
                        frame.setVisible(true);
                        log.info("Well Production Viewer started");
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        showStartupError(e);
                    } catch (ExecutionException e) {
                        Throwable cause = e.getCause() == null ? e : e.getCause();
                        showStartupError(cause);
                    }
                }
            }.execute();
        });
    }

    /**
     * Builds a service backed by SQLite. The first call imports the bundled
     * ECMC report when the database has not stored it yet. Refresh reuses the
     * same file and does not re-read the CSV.
     */
    static synchronized WellService createService() {
        if (database == null) {
            database = SqliteDatabase.openDefault();
            new EcmcSqliteImporter().importBundledReportIfNeeded(database);
            Runtime.getRuntime().addShutdownHook(new Thread(database::close, "sqlite-close"));
        }
        ProductionRepository repository = new JdbcProductionRepository(database);
        return new WellService(repository);
    }

    private static JDialog showLoadingDialog() {
        JDialog dialog = new JDialog((Frame) null, "Well Production Viewer", false);
        dialog.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(16, 24, 16, 24));
        panel.add(new JLabel("Loading well data…"), BorderLayout.CENTER);
        dialog.setContentPane(panel);
        dialog.pack();
        dialog.setLocationRelativeTo(null);
        dialog.setVisible(true);
        return dialog;
    }

    private static void showStartupError(Throwable error) {
        log.error("Failed to start application", error);
        String message = error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage();
        JOptionPane.showMessageDialog(
                null,
                "Could not load well data:\n" + message,
                "Startup Error",
                JOptionPane.ERROR_MESSAGE);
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
