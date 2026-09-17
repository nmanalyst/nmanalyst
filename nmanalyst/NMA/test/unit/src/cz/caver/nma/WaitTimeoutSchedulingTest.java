package cz.caver.nma;

import com.caversoft.configuration.Configuration;
import com.caversoft.log.LogController;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import java.io.IOException;
import java.nio.file.Files;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * Unit tests for how {@code NMAController.waitForNMAResultAdded} arms its timeout.
 * <p>
 * MEASURED DEFECT. {@code calculateTimeout} returns MILLISECONDS — its other consumer,
 * {@code waitForFluctuationsComputation}, measures it against {@code System.currentTimeMillis()}
 * deltas, and its own comment calls a return of {@code 20000} "20 seconds" — while the scheduler
 * armed that value with {@code TimeUnit.SECONDS}. On the branch taken when the workspace-loading
 * flag is clear that is 20000 s, about 5.6 hours: a probe on the pre-fix code read 19999 s still
 * pending in the scheduler's own queue. The awaited promise therefore never completes in any real
 * session, and because the post-load chain joins it through {@code Promises.all}, the whole
 * workspace finalisation stops with it — no final UI update, global UI updates left disabled, and
 * the progress bar never finished. The 30 s workspace branch was correct only by accident, the
 * literal being small enough to be plausible as seconds.
 * <p>
 * WHY SEAMS RATHER THAN A REAL TIMER. The shortest timeout the code can arm is 20 s, so a test
 * that waited for one would cost that on every run; the timeout choice and the scheduler are
 * therefore exposed as package-private statics and tested directly. The self-interrupt this
 * change also removes (shutdownNow ran on the scheduler's own worker, interrupting the thread
 * the rest of the chain continued on) has NO regression test for the same reason — it is
 * recorded in the state-of-play notes instead.
 */
public class WaitTimeoutSchedulingTest {

    /**
     * {@code NMAController}'s static initialiser builds {@code LOG_NMA}, and {@code Log} resolves
     * {@code LogController} through {@code Lookup} without a null check, so merely touching a
     * static on the class needs the services installed. Same list and reasoning as
     * {@code SphereRadiusClearanceTest}; no controller instance is constructed here because these
     * seams are static.
     */
    @BeforeClass
    public static void installControllersWithoutBootingTheModuleSystem() throws IOException {
        MockServices.setServices(
                Configuration.class,
                LogController.class,
                StructureController.class,
                DynamicsController.class,
                TunnelController.class,
                WorkspaceControllerImpl.class);

        Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
        assertNotNull("Configuration service did not install", configuration);
        configuration.setParameter(Configuration.PARAM_CAVER_HOME_DIR,
                Files.createTempDirectory("nma-wait-timeout-test").toString());
    }

    // --- the timeout value ----------------------------------------------------

    @Test
    public void workspaceLoadKeepsItsThirtySecondTimeout() {
        assertEquals("the workspace branch must stay at the 30 s it already waited",
                TimeUnit.SECONDS.toMillis(30),
                NMAController.nmaResultWaitTimeoutMillis(true, 24_000L));
    }

    @Test
    public void nonWorkspaceWaitUsesTheCalculatedValueUnchanged() {
        assertEquals(24_000L, NMAController.nmaResultWaitTimeoutMillis(false, 24_000L));
    }

    /**
     * The regression this whole change exists for: 20000 is {@code calculateTimeout}'s own base,
     * documented by its comment as 20 seconds. Read as seconds it arms 5.6 hours.
     */
    @Test
    public void theCalculatedValueIsMillisecondsNotSeconds() {
        long armed = NMAController.nmaResultWaitTimeoutMillis(false, 20_000L);

        assertEquals(TimeUnit.SECONDS.toMillis(20), armed);
        assertTrue("a 20 s wait must never arm more than a minute", armed <= TimeUnit.MINUTES.toMillis(1));
    }

    // --- the scheduler --------------------------------------------------------

    @Test
    public void timeoutSchedulerRunsDaemonThreads() throws Exception {
        ScheduledExecutorService scheduler = NMAController.newWaitTimeoutScheduler();
        try {
            Future<Boolean> onDaemonThread = scheduler.submit(() -> Thread.currentThread().isDaemon());

            assertTrue("a stray timeout timer must never hold the VM open",
                    onDaemonThread.get(5, TimeUnit.SECONDS));
        } finally {
            // shutdownNow is right HERE and wrong in production: this executor belongs to the
            // test and nothing downstream runs on its worker, so there is no thread whose
            // interruption could matter. Do not "consistency-fix" this to shutdown().
            scheduler.shutdownNow();
        }
    }

    @Test
    public void timeoutSchedulerThreadsAreNamed() throws Exception {
        ScheduledExecutorService scheduler = NMAController.newWaitTimeoutScheduler();
        try {
            Future<String> threadName = scheduler.submit(() -> Thread.currentThread().getName());

            String name = threadName.get(5, TimeUnit.SECONDS);
            assertTrue("an anonymous pool thread cannot be attributed in a thread dump: " + name,
                    name.toLowerCase().contains("nma"));
        } finally {
            scheduler.shutdownNow();
        }
    }
}
