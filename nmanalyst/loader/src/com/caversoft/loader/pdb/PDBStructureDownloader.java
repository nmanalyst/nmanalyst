package com.caversoft.loader.pdb;

import com.caversoft.loader.AbstractStructureDownloader;
import com.caversoft.loader.exception.StructureDownloadException;
import com.caversoft.loader.exception.StructureIdException;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.zip.GZIPInputStream;

/**
 * Downloads PDB-format structure files from the RCSB PDB database over HTTPS
 * (<code>https://files.rcsb.org/download/{id}.pdb.gz</code>). The legacy
 * anonymous FTP endpoint (ftp.wwpdb.org) it used previously has been
 * discontinued. When the entry has no legacy PDB file (large / mmCIF-only
 * structures), the server returns 404; this is mapped to a
 * {@link StructureIdException} so the caller can fall back to the mmCIF download.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 */
public class PDBStructureDownloader extends AbstractStructureDownloader {

    private static final String SERVICE_URL = "https://files.rcsb.org/download/";
    private static final String PDB_EXT = ".pdb.gz";

    private final boolean includeObsoleteFiles;

    public PDBStructureDownloader() {
        this(false);
    }

    public PDBStructureDownloader(boolean includeObsoleteFiles) {
        // Retained for API compatibility. The RCSB HTTPS endpoint does not serve
        // obsolete entries on this path; they 404 and fall back to mmCIF.
        this.includeObsoleteFiles = includeObsoleteFiles;
    }

    /**
     * Performs the PDB file download from the RCSB PDB database.
     *
     * @param structureCode structure 4-character code
     * @param file destination file path
     *
     * @return downloaded file
     *
     * @throws StructureDownloadException when the connection could not be
     * established or the file could not be downloaded or decompressed
     * @throws StructureIdException when the structure could not be found (HTTP 404)
     */
    @Override
    protected File downloadStructureImpl(String structureCode, File file)
            throws StructureDownloadException, StructureIdException, InterruptedException {

        String url = buildDownloadUrl(structureCode);

        try {
            HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
            int status = connection.getResponseCode();
            if (isStructureNotFound(status)) {
                throw new StructureIdException(structureCode);
            }
            if (status != HttpURLConnection.HTTP_OK) {
                throw new StructureDownloadException("HTTP " + status + " for " + url);
            }

            try (InputStream in = connection.getInputStream();
                    InputStream unzipped = new GZIPInputStream(in);
                    OutputStream out = new FileOutputStream(file)) {

                // copy interruptibly
                byte[] buf = new byte[4096];
                int read;
                while ((read = unzipped.read(buf)) > -1) {
                    if (Thread.interrupted()) {
                        throw new InterruptedException();
                    }
                    out.write(buf, 0, read);
                }
            }

            return file;
        } catch (IOException ex) {
            throw new StructureDownloadException(ex);
        }
    }

    /**
     * Builds the RCSB HTTPS download URL for a PDB-format file.
     */
    static String buildDownloadUrl(String structureCode) {
        return SERVICE_URL + structureCode.toLowerCase() + PDB_EXT;
    }

    /**
     * Whether an HTTP status means the requested structure has no PDB file
     * (and the caller should fall back to mmCIF).
     */
    static boolean isStructureNotFound(int httpStatus) {
        return httpStatus == HttpURLConnection.HTTP_NOT_FOUND;
    }

}
