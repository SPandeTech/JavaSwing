package com.somyapande.wellviewer.ui;

import javax.swing.JOptionPane;
import java.awt.Component;

/**
 * Simple About dialog for the portfolio app.
 */
public final class AboutDialog {

    private AboutDialog() {
    }

    public static void show(Component parent) {
        JOptionPane.showMessageDialog(
                parent,
                """
                        Well Production Viewer

                        Browse oil & gas wells and monthly production history.
                        Built with Java Swing, Maven, and layered architecture
                        (model → repository → service → UI).

                        The 2025 ECMC report is imported once into SQLite.
                        Later launches read that database.
                        Package: com.somyapande.wellviewer""",
                "About Well Production Viewer",
                JOptionPane.INFORMATION_MESSAGE);
    }
}
