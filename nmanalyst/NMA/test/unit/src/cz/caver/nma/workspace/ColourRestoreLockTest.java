package cz.caver.nma.workspace;

import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.Colorable;
import com.caversoft.color.strategy.ColoringStrategy;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.color.StructureColorController;
import cz.caver.nma.NMAController;
import cz.caver.nma.NoRenderManager;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * The colour restore at a workspace load's end does not wait for a structure's write lock while its thread holds the
 * structure's read lock (item D2). In check 42's W4 the event thread held the read lock through updateStructure, a
 * modal dialog's event loop ran the restore inside the structure event, and the restore asked for the write lock: a
 * read lock never upgrades, so the window froze.
 *
 * <p>The real structure controller, holding a structure the loader read from a real file; the real
 * updateStructure, which holds the read lock while it tells its listeners; a listener that runs the real
 * restoreColouringAtLoadEnd, as the dialog's event loop did. The thread is a worker of the test's own, not the event
 * thread, so that on HEAD's code the test fails at its time limit instead of freezing the suite; a read lock is held
 * per thread, so the wait is the same. The restore's colouring change acts on the event thread only, so here it is the
 * lock and the flag that are exercised; the colouring controller is a light one of the test's own.</p>
 */
public class ColourRestoreLockTest {

    /** How long the restore may take before it is taken as waiting for itself. */
    private static final long LIMIT_MS = 10_000;

    @BeforeClass
    public static void installTheControllers() throws Exception {
        RoundTrip.install();
    }

    @AfterClass
    public static void putTheTempFolderBack() throws Exception {
        // the structure the test opened (outpd2) leaves the session; the class began with none loaded
        RoundTrip.clearSession();
        RoundTrip.uninstall();
    }

    @Test
    public void theRestoreInsideAStructureEventDoesNotWaitForItself() throws Exception {
        File pdb = RoundTrip.writePdb(new File(RoundTrip.folder("D2/structures"), "output(1)_d2.pdb"), false, 0);
        Structure structure = RoundTrip.open(pdb, "outpd2");
        NMAController nma = new NMAController();
        NoRenderManager.installOn(nma);
        // The colouring controller is the restore's collaborator, not what is tested: built without its constructor
        // (which loads the colour schemes, global state a later test class would trip on), with an empty set of
        // colour profiles for the structure. Off the event thread the colouring change then sets nothing.
        Field profiles = ColorController.class.getDeclaredField("colorProfiles");
        profiles.setAccessible(true);
        StructureColorController colors = (StructureColorController) unsafe().allocateInstance(StructureColorController.class);
        Map<Colorable, Set<ColorProfile>> map = new HashMap<>();
        map.put(structure, new HashSet<>());
        profiles.set(colors, map);
        Field held = NMAController.class.getDeclaredField("structureColorController");
        held.setAccessible(true);
        held.set(nma, colors);
        // the structure was saved on a colouring other than the fluctuation one: the restore takes its locking branch
        ColoringStrategy saved = (ColoringStrategy) Proxy.newProxyInstance(ColoringStrategy.class.getClassLoader(),
                new Class<?>[]{ColoringStrategy.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getName":
                            return "SavedColouringOfTheTest";
                        case "toString":
                            return "SavedColouringOfTheTest";
                        case "hashCode":
                            return System.identityHashCode(proxy);
                        case "equals":
                            return proxy == args[0];
                        default:
                            return method.getReturnType() == boolean.class ? Boolean.FALSE : null;
                    }
                });
        Field preserved = NMAController.class.getDeclaredField("preservedColoringStrategies");
        preserved.setAccessible(true);
        @SuppressWarnings("unchecked")
        Map<Structure, ColoringStrategy> strategies = (Map<Structure, ColoringStrategy>) preserved.get(nma);
        strategies.put(structure, saved);
        Method restore = NMAController.class.getDeclaredMethod("restoreColouringAtLoadEnd", Structure.class, boolean.class);
        restore.setAccessible(true);

        // only this listener hears the structure event (the controller itself listens too)
        RoundTrip.isolate();
        CountDownLatch restored = new CountDownLatch(1);
        AtomicReference<Throwable> failed = new AtomicReference<>();
        StructureListener inside = new StructureListener() {
            @Override
            public void structureChanged(StructureEvent e) {
                try {
                    restore.invoke(nma, structure, true);
                } catch (ReflectiveOperationException ex) {
                    failed.set(ex.getCause() != null ? ex.getCause() : ex);
                }
                restored.countDown();
            }

            @Override
            public void structureAdded(StructureEvent e) {
            }

            @Override
            public void structureRemoved(StructureEvent e) {
            }
        };
        RoundTrip.structures.addStructureListener(inside);
        Thread holder = new Thread(() -> RoundTrip.structures.updateStructure(structure), "holds the read lock");
        holder.setDaemon(true);
        holder.start();

        boolean done = restored.await(LIMIT_MS, TimeUnit.MILLISECONDS);
        RoundTrip.structures.removeStructureListener(inside);

        assertTrue("the restore waited for the write lock of a structure whose read lock its thread holds", done);
        if (failed.get() != null) {
            throw new AssertionError("the restore failed", failed.get());
        }
        assertEquals("the restore did not record the structure as not coloured by fluctuation",
                Boolean.FALSE, nma.getFluctuationBooleanStructMap().get(structure));
    }

    private static sun.misc.Unsafe unsafe() throws Exception {
        Field f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        return (sun.misc.Unsafe) f.get(null);
    }
}
