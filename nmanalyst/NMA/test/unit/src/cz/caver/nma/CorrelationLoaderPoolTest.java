package cz.caver.nma;

import com.caversoft.structure.Structure;
import java.io.File;
import java.util.Collections;
import java.util.concurrent.TimeUnit;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * Correlation loads run on one worker pool of daemon threads named "Correlation-Load-N": a load started after another
 * has ended runs on the thread the first ran on. The real loader on files of the threshold tests' fixture.
 */
public class CorrelationLoaderPoolTest {

    @Rule
    public final TemporaryFolder folder = new TemporaryFolder();

    @BeforeClass
    public static void installServices() throws Exception {
        CorrelationPairsFixture.install();
    }

    @AfterClass
    public static void removeTheHome() {
        CorrelationPairsFixture.uninstall();
    }

    /** The thread the load of a five-residue file ran on. */
    private Thread loadThread(String name) throws Exception {
        Structure structure = CorrelationPairsFixture.structure(CorrelationPairsFixture.helix(5),
                Collections.<Integer>emptySet());
        CorrelationPairsFixture.modes(structure);
        File file = CorrelationPairsFixture.file(folder.getRoot(), name, 5);
        Thread[] ranOn = new Thread[1];
        CorrelationLoader.Loaded loaded = new CorrelationLoader().load(structure, file, new CorrelationLoader.Control() {
            @Override
            public boolean stillWanted() {
                return true;
            }

            @Override
            public void batchRead(long lines, long expectedLines) {
                ranOn[0] = Thread.currentThread();
            }
        }).get(60, TimeUnit.SECONDS);
        assertEquals(25, loaded.dataset.size());
        CorrelationPairsFixture.forget(structure);
        return ranOn[0];
    }

    @Test
    public void aLoadAfterAnotherRunsOnThePoolsThread() throws Exception {
        Thread first = loadThread("first_corr.dat");
        // the load's result is handed back before its task has ended: the next load waits until the thread is idle
        long end = System.currentTimeMillis() + 10_000;
        while (first.getState() != Thread.State.TIMED_WAITING && System.currentTimeMillis() < end) {
            Thread.sleep(10);
        }
        Thread second = loadThread("second_corr.dat");

        assertTrue(first.getName(), first.getName().startsWith("Correlation-Load-"));
        assertTrue("the load's thread is not a daemon", first.isDaemon());
        assertSame("the second load did not run on the pool's thread", first, second);
    }
}
