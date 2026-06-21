package cz.caver.nma.util;

import com.caversoft.core.utilities.file.ZipUtils;
import java.io.File;
import java.io.IOException;

/**
 * Bundles NMA workspace data into the single nested {@code data} zip of a saved
 * workspace.
 * <p>
 * The workspace stores all computation data as one nested zip entry named
 * {@code data}. {@link ZipUtils} rewrites a zip from scratch (no append), and the
 * tunnel controller already zips its output into that same {@code data} file before
 * NMA runs. To add the NMA mode files without destroying the tunnel content, the
 * existing zip is first unzipped back into the staging directory and then the whole
 * staging directory is re-zipped.
 */
public final class DataZipBundler {

    private DataZipBundler() {
    }

    /**
     * Merges {@code stagingDir} into the nested {@code dataZip}, preserving any
     * content already present in {@code dataZip}.
     *
     * @param dataZip the nested workspace {@code data} zip file (may not yet exist)
     * @param stagingDir directory holding the NMA structure folders to bundle
     *
     * @throws IOException if (un)zipping fails
     */
    public static void bundleStagingIntoDataZip(File dataZip, File stagingDir) throws IOException {
        if (dataZip == null || stagingDir == null) {
            return;
        }

        // Merge already-bundled content (e.g. tunnel output) into the staging dir,
        // since the following zip step rewrites dataZip from scratch.
        if (dataZip.exists() && dataZip.isFile()) {
            ZipUtils.unzip(dataZip, stagingDir);
            dataZip.delete();
        }

        // (Re)create the nested data zip from the combined staging dir.
        ZipUtils.zipFolder(dataZip, stagingDir, false);
    }
}
