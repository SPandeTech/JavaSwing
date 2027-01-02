package com.somyapande.wellviewer.repository;

import java.io.IOException;
import java.io.InputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Locates the bundled 2025 ECMC production report.
 * <p>
 * The published CSV is about 150 MB, so the classpath ships
 * {@code 2025_prod_reports_v2.zip}. Callers stream the CSV entry.
 */
final class BundledEcmcReport {

    static final String ZIP_RESOURCE = "/2025_prod_reports_v2.zip";
    static final String CSV_ENTRY = "2025_prod_reports_v2.csv";
    /** Stable id stored in {@code import_meta} after a successful SQLite import. */
    static final String SOURCE_ID = "2025_prod_reports_v2";

    private BundledEcmcReport() {
    }

    /**
     * Opens the CSV entry inside the bundled zip. The returned stream is positioned
     * on that entry; closing it closes the zip.
     */
    static InputStream openCsv() {
        InputStream zipBytes = BundledEcmcReport.class.getResourceAsStream(ZIP_RESOURCE);
        if (zipBytes == null) {
            throw new DataAccessException("Classpath resource not found: " + ZIP_RESOURCE);
        }
        ZipInputStream zip = new ZipInputStream(zipBytes);
        try {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (CSV_ENTRY.equals(entry.getName())) {
                    return zip;
                }
            }
            zip.close();
            throw new DataAccessException(ZIP_RESOURCE + " does not contain " + CSV_ENTRY);
        } catch (IOException e) {
            try {
                zip.close();
            } catch (IOException closeError) {
                e.addSuppressed(closeError);
            }
            throw new DataAccessException("Failed to read " + ZIP_RESOURCE, e);
        }
    }
}
