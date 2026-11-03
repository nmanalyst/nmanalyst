package cz.caver.nma.computation;

import com.caversoft.structure.Structure;
import java.util.concurrent.CompletableFuture;
import net.tascalate.concurrent.Promise;
import net.tascalate.concurrent.Promises;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * The registry's stops: a structure's computations and no other's, every computation started before a load and none
 * after it, every computation at once; and a cancelled promise cancels its computation's token. Only computations that
 * stop on every trigger (stopOnEveryTrigger) are reached by a removal, quitting or their promise's cancel; the others
 * (SNMV, CNMV, the suggestions) only by a load, as before.
 */
public class ComputationRegistryStopTest {

    private static int ids;

    /** Structures are told apart by their id, as the application gives each one its own. */
    private static Structure structure(String name) {
        Structure s = new Structure();
        s.setName(name);
        s.setId(++ids);
        return s;
    }

    @Test
    public void aStructuresComputationsAreCancelledAndAnotherStructuresAreNot() {
        ComputationRegistry registry = new ComputationRegistry();
        Structure removed = structure("removed");
        Structure kept = structure("kept");
        ComputationHandle first = registry.startComputation("Modes", removed).stopOnEveryTrigger();
        ComputationHandle second = registry.startComputation("Correlations", removed).stopOnEveryTrigger();
        ComputationHandle other = registry.startComputation("Modes", kept).stopOnEveryTrigger();

        assertEquals(2, registry.cancelForStructure(removed, "structure removed"));
        assertTrue(first.getToken().isExplicitlyCancelled());
        assertTrue(second.getToken().isExplicitlyCancelled());
        assertFalse("another structure's computation runs on", other.getToken().isCancelled());
        assertEquals("structure removed", first.getToken().getCancellationReason());
    }

    @Test
    public void aLoadReachesEveryComputationStartedBeforeItAndNoneAfter() {
        ComputationRegistry registry = new ComputationRegistry();
        ComputationHandle before = registry.startComputation("Modes", structure("before"));
        long generation = registry.beginWorkspaceTransition();
        ComputationHandle after = registry.startComputation("Modes", structure("after"));

        assertEquals(1, registry.cancelAllBefore(generation));
        assertTrue(before.getToken().isExplicitlyCancelled());
        assertFalse("a computation of the loaded workspace runs on", after.getToken().isCancelled());
    }

    @Test
    public void quittingCancelsEveryComputation() {
        ComputationRegistry registry = new ComputationRegistry();
        ComputationHandle one = registry.startComputation("Modes", structure("one")).stopOnEveryTrigger();
        ComputationHandle two = registry.startComputation("Fluctuations", structure("two")).stopOnEveryTrigger();

        assertEquals(2, registry.cancelAll("application closing"));
        assertTrue(one.getToken().isCancelled());
        assertTrue(two.getToken().isCancelled());
    }

    @Test
    public void aCancelledPromiseCancelsItsToken() {
        ComputationRegistry registry = new ComputationRegistry();
        ComputationHandle handle = registry.startComputation("Modes", structure("s")).stopOnEveryTrigger();
        Promise<Void> promise = Promises.from(new CompletableFuture<Void>());
        handle.setPromise(promise);

        assertFalse(handle.getToken().isCancelled());
        promise.cancel(true);
        assertTrue("the work is told to stop", handle.getToken().isCancelled());
    }

    @Test
    public void aCompletedPromiseLeavesItsTokenAlone() {
        ComputationRegistry registry = new ComputationRegistry();
        ComputationHandle handle = registry.startComputation("Modes", structure("s")).stopOnEveryTrigger();
        CompletableFuture<Void> work = new CompletableFuture<>();
        handle.setPromise(Promises.from(work));

        work.complete(null);
        assertFalse(handle.getToken().isCancelled());
    }

    /** A computation that does not stop on every trigger (SNMV, CNMV, the suggestions) keeps its token. */
    @Test
    public void aHandleWithoutTheLinkKeepsItsTokenWhenItsPromiseIsCancelled() {
        ComputationRegistry registry = new ComputationRegistry();
        ComputationHandle handle = registry.startComputation("SNMV", structure("s"));
        Promise<Void> promise = Promises.from(new CompletableFuture<Void>());
        handle.setPromise(promise);

        promise.cancel(true);
        assertFalse("its token is as before", handle.getToken().isCancelled());
    }

    /** A removal and quitting do not reach such a computation; a load does, as before. */
    @Test
    public void aRemovalAndQuittingReachOnlyTheComputationsThatStopOnEveryTrigger() {
        ComputationRegistry registry = new ComputationRegistry();
        Structure s = structure("s");
        ComputationHandle snmv = registry.startComputation("SNMV", s);
        ComputationHandle modes = registry.startComputation("Modes", s).stopOnEveryTrigger();

        assertEquals(1, registry.cancelForStructure(s, "structure removed"));
        assertEquals(0, registry.cancelAll("application closing"));
        assertFalse("the removal leaves SNMV alone", snmv.getToken().isCancelled());
        assertTrue(modes.getToken().isCancelled());
        assertEquals("a load reaches it", 1, registry.cancelAllBefore(registry.beginWorkspaceTransition()));
        assertTrue(snmv.getToken().isExplicitlyCancelled());
    }
}
