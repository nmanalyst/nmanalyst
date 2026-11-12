package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import cz.caver.nma.NMAController;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAResult;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * A structure's entries leave the controller's map of mode files when the structure is removed, whether or not one of
 * its modes is active. Before, only the entry of the active mode's file was removed, so a structure removed with no
 * active mode stayed in the map, and a structure loaded again later from another file was never put in it (the load
 * puts a structure only when the map holds none of it). NMAController.isActive's answers before and after the removal
 * are printed (ISACTIVE lines).
 */
public class ModeFileMapRemovalTest {

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install();
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.uninstall();
    }

    @Test
    public void aStructureRemovedWithoutAnActiveModeLeavesTheMap() throws Exception {
        removedLeavesTheMap("maprm_none", false);
    }

    @Test
    public void aStructureRemovedWithAnActiveModeLeavesTheMap() throws Exception {
        removedLeavesTheMap("maprm_active", true);
    }

    private static void removedLeavesTheMap(String name, boolean active) throws Exception {
        NMAController nma = NetworkFixture.nma;
        File modes = ModeLoadsAtOnceTest.written(name, "A");
        Structure s = NetworkFixture.open(NetworkFixture.t3r(), name, "A");
        boolean closed = false;
        try {
            CountDownLatch loaded = new CountDownLatch(1);
            NMAResult[] got = new NMAResult[1];
            nma.loadNormalModesAsync(s, modes, r -> {
                got[0] = r;
                loaded.countDown();
            });
            assertTrue("the load ended", loaded.await(120, TimeUnit.SECONDS));
            assertNotNull("the structure's modes loaded", got[0]);
            assertTrue("the load did not put the structure in the map: " + entriesOf(s), !entriesOf(s).isEmpty());
            if (active) {
                List<NMA> list = NMAController.getNmaListByStruct(s);
                assertNotNull("the structure has no mode list", list);
                nma.setActiveModeByStruct(s, list.get(Math.min(6, list.size() - 1)), false);
                assertNotNull("no mode made active", nma.getActiveModeByStruct(s));
            }
            String before = "active mode " + (nma.getActiveModeByStruct(s) != null) + ", entries " + entriesOf(s).size()
                    + ", isActive(its file) " + nma.isActive(Collections.singletonMap(modes, s))
                    + ", isActive(empty) " + nma.isActive(Collections.<File, Structure>emptyMap());
            NetworkFixture.close(s);
            closed = true;
            List<File> left = entriesOf(s);
            String after = "entries " + left.size() + ", isActive(its file) " + nma.isActive(Collections.singletonMap(modes, s))
                    + ", isActive(empty) " + nma.isActive(Collections.<File, Structure>emptyMap());
            System.out.println("ISACTIVE|" + name + " before the removal: " + before + "; after: " + after);
            if (!left.isEmpty()) {
                fail("the removed structure " + name + " is still in the map of mode files (" + left + "); before: " + before);
            }
        } finally {
            if (!closed) {
                NetworkFixture.close(s);
            }
        }
    }

    /** The files the controller's map of mode files holds for the structure. */
    private static List<File> entriesOf(Structure s) {
        List<File> files = new ArrayList<>();
        for (Map.Entry<Map.Entry<Integer, File>, Structure> e : new ArrayList<>(NetworkFixture.nma.getActiveModeFileStructMap().entrySet())) {
            if (e.getValue() == s) {
                files.add(e.getKey().getValue());
            }
        }
        return files;
    }
}
