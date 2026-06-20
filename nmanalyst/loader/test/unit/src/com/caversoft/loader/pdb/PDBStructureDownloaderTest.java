package com.caversoft.loader.pdb;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * Pins the pure helpers behind the HTTPS PDB download (URL construction and the
 * HTTP-status to exception decision). The network I/O itself is verified
 * interactively, not here.
 */
public class PDBStructureDownloaderTest {

    @Test
    public void buildsLowercaseRcsbPdbGzUrl() {
        String expected = "https://files.rcsb.org/download/1cqw.pdb.gz";
        assertEquals(expected, PDBStructureDownloader.buildDownloadUrl("1cqw"));
        assertEquals("uppercase code must be lowercased",
                expected, PDBStructureDownloader.buildDownloadUrl("1CQW"));
    }

    @Test
    public void notFoundOnlyFor404() {
        // 404 -> StructureIdException -> triggers the existing PDB->mmCIF fallback
        assertTrue(PDBStructureDownloader.isStructureNotFound(404));
        // anything else is NOT a "structure missing" signal
        assertFalse(PDBStructureDownloader.isStructureNotFound(200));
        assertFalse(PDBStructureDownloader.isStructureNotFound(403));
        assertFalse(PDBStructureDownloader.isStructureNotFound(500));
    }
}
