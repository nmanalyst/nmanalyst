package cz.caver.nma.util;

import com.caversoft.core.utilities.file.ZipUtils;
import java.io.File;
import java.nio.file.Files;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * Pins the workspace nested-'data'-zip bundling helper. Regression guard for the
 * tunnels+NMA save: NMA must add its mode data to the 'data' zip WITHOUT clobbering
 * content already bundled there by the tunnel controller (ZipUtils overwrites on zip).
 */
public class DataZipBundlerTest {

    @Test
    public void mergePreservesExistingTunnelContentAndAddsNma() throws Exception {
        File root = Files.createTempDirectory("dzb").toFile();

        // existing nested 'data' zip with simulated tunnel content
        File tunnelStaging = new File(root, "tunnelStaging");
        File outFile = new File(tunnelStaging, "out_x/a.txt");
        outFile.getParentFile().mkdirs();
        Files.write(outFile.toPath(), "tunnel".getBytes("UTF-8"));
        File dataZip = new File(root, "data");
        ZipUtils.zipFolder(dataZip, tunnelStaging, false);
        assertTrue("precondition: data is a zip file", dataZip.isFile());

        // NMA staging dir to bundle in
        File staging = new File(root, "nmaStaging");
        File nmaFile = new File(staging, "1cqw/1cqw_nma.dat");
        nmaFile.getParentFile().mkdirs();
        Files.write(nmaFile.toPath(), "modes".getBytes("UTF-8"));

        DataZipBundler.bundleStagingIntoDataZip(dataZip, staging);

        File verify = new File(root, "verify");
        ZipUtils.unzip(dataZip, verify);
        assertTrue("tunnel content preserved", new File(verify, "out_x/a.txt").isFile());
        assertTrue("nma content added", new File(verify, "1cqw/1cqw_nma.dat").isFile());
    }

    @Test
    public void createsZipWhenNoneExists() throws Exception {
        File root = Files.createTempDirectory("dzb2").toFile();

        File staging = new File(root, "nmaStaging");
        File nmaFile = new File(staging, "1cqw/1cqw_nma.dat");
        nmaFile.getParentFile().mkdirs();
        Files.write(nmaFile.toPath(), "modes".getBytes("UTF-8"));

        File dataZip = new File(root, "data");
        assertFalse(dataZip.exists());

        DataZipBundler.bundleStagingIntoDataZip(dataZip, staging);

        assertTrue("data zip created", dataZip.isFile());
        File verify = new File(root, "verify");
        ZipUtils.unzip(dataZip, verify);
        assertTrue(new File(verify, "1cqw/1cqw_nma.dat").isFile());
    }
}
