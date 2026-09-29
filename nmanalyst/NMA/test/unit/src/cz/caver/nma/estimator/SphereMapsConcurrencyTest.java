package cz.caver.nma.estimator;

import com.caversoft.structure.primary.Atom;
import cz.caver.nma.NMAController;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import javax.vecmath.Vector4f;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * {@code sphereAtomMap} and {@code sphereDispMap} are written by {@code compSphereVecLocal} from whatever thread runs
 * a computation, so they must be concurrent maps and must never be swapped for a new object under a reader.
 *
 * <p><b>WHY THIS EXISTS.</b> Both were plain {@code HashMap}s. The SNMV pool is serial today (core size 1, unbounded
 * queue), so nothing overlapped in the logged sessions, but the sibling {@code sphereSignedClearanceMap} was already
 * made concurrent because the maps are shared by the SNMV, CNMV, trajectory, overlay and Suggest paths, and a plain
 * HashMap written by two threads loses puts, miscounts {@code size()} and can duplicate keys (measured: with six
 * threads running the real estimator into a fresh map, {@code sphereDispMap}'s size and its iteration disagreed in
 * about two trials in three). The Suggest also REASSIGNED the {@code sphereAtomMap} field
 * ({@code sphereAtomMap = new HashMap<>()}), which a non-volatile field does not publish safely; a {@code final}
 * field cannot be reassigned, so the hazard cannot come back.</p>
 *
 * <p>The first three tests are deterministic (they read the declared shape and the live object). The stress test is
 * probabilistic on the old code by nature and cannot fail on a concurrent map.</p>
 */
public class SphereMapsConcurrencyTest {

    private static NMAController controller;

    @BeforeClass
    public static void installControllersWithoutBootingTheModuleSystem() throws Exception {
        controller = SphereMapsFixture.installController();
    }

    private static Field field(String name) throws Exception {
        Field f = NMAController.class.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    @Test
    public void bothSphereMapsAreConcurrentMaps() throws Exception {
        for (String name : new String[]{"sphereAtomMap", "sphereDispMap"}) {
            Object live = field(name).get(controller);
            assertTrue(name + " must be a java.util.concurrent.ConcurrentMap, it is " + live.getClass().getName(),
                    live instanceof ConcurrentMap);
        }
    }

    @Test
    public void bothSphereMapFieldsAreFinal() throws Exception {
        for (String name : new String[]{"sphereAtomMap", "sphereDispMap"}) {
            assertTrue(name + " must be final: a reassignment (the Suggest used to do one) is not safely published "
                    + "to the threads that read it", Modifier.isFinal(field(name).getModifiers()));
        }
    }

    /**
     * {@code getSphereDispMap} has no caller in the suite; its declared type is what a caller would bind to, and it
     * must not promise a HashMap the field no longer is. Read through reflection so this class compiles against
     * either signature.
     */
    @Test
    public void getSphereDispMapReturnsTheLiveMapAsAMap() throws Exception {
        Method getter = NMAController.class.getMethod("getSphereDispMap");
        assertEquals(Map.class, getter.getReturnType());
        assertSame(field("sphereDispMap").get(controller), getter.invoke(controller));
        assertSame(field("sphereAtomMap").get(controller), controller.getSphereAtomMap());
    }

    /**
     * Six threads run the real {@code compSphereVecLocal} at once into the shared maps, trial after trial. At rest
     * each map must be internally consistent: {@code size()} equal to the number of keys iterated, no duplicate key,
     * and (for the sphere map) every reference sphere present exactly once.
     *
     * <p>The timeout is deliberate: a plain HashMap damaged by concurrent puts can send an iteration into an endless
     * loop, and a hang must show up as a failure, not block the runner.</p>
     */
    @Test(timeout = 180000)
    public void concurrentWritersLeaveBothMapsIntact() throws Exception {
        final int threads = 6;
        final int trials = 120;
        final SphereMapsFixture f = new SphereMapsFixture(20260929L, 0.05, threads);
        @SuppressWarnings("unchecked")
        final Map<Object, Object> dispMap = (Map<Object, Object>) field("sphereDispMap").get(controller);
        int damaged = 0;
        String first = null;
        for (int t = 0; t < trials; t++) {
            controller.clearSphereComputationMaps();
            ExecutorService pool = Executors.newFixedThreadPool(threads);
            final CountDownLatch go = new CountDownLatch(1);
            List<Future<?>> futures = new ArrayList<>();
            for (int m = 0; m < threads; m++) {
                final int mode = m;
                futures.add(pool.submit(() -> {
                    go.await();
                    controller.compSphereVecLocal(f.tunnel, f.reference, f.modes.get(mode), false);
                    return null;
                }));
            }
            go.countDown();
            for (Future<?> future : futures) {
                try {
                    future.get(60, TimeUnit.SECONDS);
                } catch (ExecutionException e) {
                    throw new AssertionError("a writer threw: " + e.getCause(), e.getCause());
                }
            }
            pool.shutdownNow();

            String problem = null;
            Map<Vector4f, List<Atom>> atomMap = controller.getSphereAtomMap();
            List<Vector4f> keys = new ArrayList<>(atomMap.keySet());
            if (atomMap.size() != SphereMapsFixture.SPHERES) {
                problem = "sphereAtomMap.size() = " + atomMap.size() + ", expected " + SphereMapsFixture.SPHERES;
            } else if (keys.size() != new HashSet<>(keys).size()) {
                problem = "sphereAtomMap iterates a duplicate key";
            } else if (!atomMap.keySet().containsAll(f.spheres)) {
                problem = "sphereAtomMap lost a reference sphere";
            } else {
                List<Object> dispKeys = new ArrayList<>(dispMap.keySet());
                if (dispMap.size() != dispKeys.size() || dispKeys.size() != new HashSet<>(dispKeys).size()) {
                    problem = "sphereDispMap.size() = " + dispMap.size() + " but iterates " + dispKeys.size()
                            + " keys, " + new HashSet<>(dispKeys).size() + " distinct";
                }
            }
            if (problem != null) {
                damaged++;
                if (first == null) {
                    first = "trial " + t + ": " + problem;
                }
            }
        }
        assertEquals("trials with a damaged map out of " + trials + " (" + threads + " threads), first: " + first,
                0, damaged);
    }
}
