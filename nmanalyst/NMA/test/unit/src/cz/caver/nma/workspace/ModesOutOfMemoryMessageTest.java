package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import cz.caver.nma.NMAController;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.SwingUtilities;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * A modes computation that runs out of memory: the error is thrown at the computation's own place (its first progress
 * step, inside compNormalModes, by a progress reporter the test sets), and NMA tells the user once, in the place where
 * it shows its other failed computations, what happened and what to do. Lines start with "MODESOOM|".
 */
public class ModesOutOfMemoryMessageTest {

    static final String TEXT = "Not enough memory to compute the normal modes of oom_t3r. Close structures that are not"
            + " needed, or raise the maximum heap size in File, Application Settings, General, and start NMAnalyst again.";

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.uninstall();
    }

    @Test
    public void anOutOfMemoryErrorInAModesComputationIsToldOnce() throws Exception {
        RoundTrip.clearSession();
        NMAController nma = NetworkFixture.nma;
        Structure s = NetworkFixture.open(NetworkFixture.t3r(), "oom_t3r");
        try {
            List<String> messages = AsyncTrackingTest.RecordingDialogs.MESSAGES;
            int before = messages.size();
            nma.setProgressReporter(s, info -> {
                throw new OutOfMemoryError("Java heap space (thrown by the test)");
            });
            AtomicReference<Object> task = new AtomicReference<>();
            SwingUtilities.invokeAndWait(() -> task.set(nma.computeNormalModesAsync(s, r -> {
            })));
            assertNotNull("the computation started", task.get());
            long end = System.currentTimeMillis() + 60_000L;
            while (System.currentTimeMillis() < end && !(Boolean) task.get().getClass().getMethod("isDone").invoke(task.get())) {
                Thread.sleep(100);
            }
            for (int i = 0; i < 5; i++) {
                SwingUtilities.invokeAndWait(() -> {
                });
            }
            Thread.sleep(1000);
            SwingUtilities.invokeAndWait(() -> {
            });
            List<String> after = messages.subList(before, messages.size());
            System.out.println("MODESOOM|messages after the computation|" + after);
            assertTrue("the computation ended", (Boolean) task.get().getClass().getMethod("isDone").invoke(task.get()));
            assertEquals("the memory message, once", 1, after.stream().filter(TEXT::equals).count());
        } finally {
            NetworkFixture.close(s);
            RoundTrip.clearSession();
        }
    }
}
