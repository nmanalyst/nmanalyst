package cz.caver.nma.gui;

import com.caversoft.configuration.Configuration;
import com.caversoft.log.LogController;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.nma.NMAController;
import cz.caver.nma.NoRenderManager;
import cz.caver.nma.StubWindowManager;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import cz.caver.nma.model.ModeTrajectory;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAResult;
import java.awt.EventQueue;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.function.BooleanSupplier;
import javax.swing.DefaultListModel;
import javax.swing.JList;
import javax.swing.JToggleButton;
import javax.swing.SwingUtilities;
import net.tascalate.concurrent.Promise;
import net.tascalate.concurrent.Promises;
import org.junit.After;
import org.junit.AfterClass;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import org.junit.BeforeClass;
import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runners.MethodSorters;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;
import org.openide.util.SharedClassObject;
import org.openide.util.actions.BooleanStateAction;
import sun.misc.Unsafe;

/**
 * The structure lock in the Normal Mode Analysis window's trajectory and fluctuation steps and in the Fluctuations
 * menu action (apply 116, T31 b and c): the screen thread does not wait for a structure lock a worker holds, and no
 * step leaves a structure lock held for a later step, also when it returns early.
 *
 * <p>The steps under test are the window's and the action's own, on the services of the slider tests' fixture: the
 * window and the action allocated without their constructors over a controller whose trajectory and fluctuation
 * computations are held (each returns a promise the test ends), so that what happens while they run is seen. The
 * window's two calls into its many controls (setGUIEnabled, testModeTrajectory) are answered here. A worker holding
 * the lock is a thread of the test. A hang test: run alone; a screen thread that does not answer within 2 s is
 * reported with its state and stack (LOCKSTACK lines), and released.</p>
 */
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class StructureLockStepsTest {

    /** The controller with its trajectory and fluctuation computations held until the test ends them. */
    static final class HeldController extends NMAController {

        final List<Structure> trajectoryOf = new CopyOnWriteArrayList<>();
        final List<CompletableFuture<Void>> trajectories = new CopyOnWriteArrayList<>();
        final List<CompletableFuture<Void>> fluctuations = new CopyOnWriteArrayList<>();

        @Override
        public Promise<Void> computeTraj(Structure struct) {
            CompletableFuture<Void> work = new CompletableFuture<>();
            trajectoryOf.add(struct);
            trajectories.add(work);
            return Promises.from(work);
        }

        @Override
        public Promise<Void> computeFluctuations(NMAResult nmaRes) {
            CompletableFuture<Void> work = new CompletableFuture<>();
            fluctuations.add(work);
            return Promises.from(work);
        }

        void endAll() {
            for (CompletableFuture<Void> work : trajectories) {
                work.completeExceptionally(new CancellationException("ended by the test"));
            }
            for (CompletableFuture<Void> work : fluctuations) {
                work.completeExceptionally(new CancellationException("ended by the test"));
            }
        }
    }

    /** The window, with its calls into the controls this test does not build answered. Never constructed. */
    static class Window extends NMATopComponent {

        @Override
        public void setGUIEnabled(boolean enabled, boolean isImportExcluded, boolean isTrajectoryExcluded) {
            // the controls are not built: nothing to enable
        }

        @Override
        public ModeTrajectory testModeTrajectory() {
            return null;
        }
    }

    private static Unsafe unsafe;
    private static HeldController held;
    private static StructureController structures;
    private static Map<Structure, ReentrantReadWriteLock> locks;
    /** Structures are equal when their ids are; ids of their own keep these apart from every other test's. */
    private static int nextStructureId = 34_000_000;

    private final List<Structure> made = new ArrayList<>();
    private Window window;
    private JToggleButton toggle;

    @BeforeClass
    @SuppressWarnings("unchecked")
    public static void install() throws Exception {
        // The colour controllers first, with a colours folder: a controller's constructor looks them up, and in a JVM
        // whose first lookup fails (no colours folder yet) the platform's lookup keeps them as not creatable, so
        // every later test class of the JVM finds none
        MockServices.setServices(Configuration.class, LogController.class, StructureController.class,
                TunnelController.class);
        Configuration first = Lookup.getDefault().lookup(Configuration.class);
        java.io.File colours = Files.createTempDirectory("nma-lock-steps-colours").toFile();
        first.setParameter(Configuration.PARAM_CAVER_HOME_DIR, colours.toString());
        first.introduceParameter("CAVER_COLORS_DIR", new java.io.File(colours, "colors").toString());
        System.out.println("LOCKSTEPS|colour controllers made first: structure "
                + (com.caversoft.structure.color.StructureColorController.getDefault() != null) + ", tunnel "
                + (com.caversoft.tunnel.color.TunnelColorController.getDefault() != null));
        NMATopComponentFixture.install();
        // the fixture's services and the tests' stand-in window manager: it finds no structure window, so the step
        // skips the close button of a structure panel this test has not got (the application always has one)
        MockServices.setServices(
                Configuration.class,
                LogController.class,
                StructureController.class,
                DynamicsController.class,
                TunnelController.class,
                WorkspaceControllerImpl.class,
                StubWindowManager.class);
        Lookup.getDefault().lookup(Configuration.class).setParameter(Configuration.PARAM_CAVER_HOME_DIR,
                Files.createTempDirectory("nma-lock-steps-test").toString());
        Field theUnsafe = Unsafe.class.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        unsafe = (Unsafe) theUnsafe.get(null);
        held = new HeldController();
        NoRenderManager.installOn(held);
        structures = Lookup.getDefault().lookup(StructureController.class);
        Field lockMap = StructureController.class.getDeclaredField("locks");
        lockMap.setAccessible(true);
        locks = (Map<Structure, ReentrantReadWriteLock>) lockMap.get(structures);
    }

    @AfterClass
    public static void uninstall() {
        NMATopComponentFixture.uninstall();
    }

    @After
    public void dispose() throws Exception {
        held.endAll();
        screenAnswers(5000);
        screenAnswers(5000);
        structures.getActiveStructures().clear();
        for (Structure s : made) {
            locks.remove(s);
            held.endFluctuationComputation(s);
        }
        held.trajectoryOf.clear();
        held.trajectories.clear();
        held.fluctuations.clear();
        // the trajectory's cleanup starts the player: its timer is stopped, it has no structure here
        Field timer = DynamicsController.class.getDeclaredField("timer");
        timer.setAccessible(true);
        ((javax.swing.Timer) timer.get(DynamicsController.getDefault())).stop();
    }

    // ---- the trajectory step (NMATopComponent.performTrajectoryComputation, its step on the screen thread) ----

    @Test
    public void aTheTrajectoryStepDoesNotWaitOnTheScreenThreadForALockAWorkerHolds() throws Exception {
        Structure s = structure("lock_traj_a");
        active(s);
        window();
        boolean answers;
        try (Holder worker = new Holder(s)) {
            onScreen(() -> invoke(window, "performTrajectoryComputation", new Class<?>[]{Structure.class}, s));
            answers = screenAnswers(2000);
            if (!answers) {
                stacks("trajectory step while a worker holds the lock");
            }
        }
        boolean computed = waitUntil(() -> held.trajectories.size() == 1, 10);
        record("trajectory step while a worker holds the structure's lock: the screen thread answers within 2 s "
                + answers + "; the trajectory then starts " + computed);
        assertTrue("the screen thread does not wait for the structure's lock", answers);
        assertTrue("the step reaches the trajectory", computed);
    }

    @Test
    public void bTheTrajectoryStepHoldsNoLockWhileTheTrajectoryRuns() throws Exception {
        Structure s = structure("lock_traj_b");
        active(s);
        window();
        onScreen(() -> invoke(window, "performTrajectoryComputation", new Class<?>[]{Structure.class}, s));
        boolean computed = waitUntil(() -> held.trajectories.size() == 1, 10);
        assertTrue("the screen thread answers", screenAnswers(5000));
        boolean freeWhileRunning = freeForAnotherThread(s);
        held.endAll();
        assertTrue("the screen thread answers", screenAnswers(5000));
        assertTrue("the screen thread answers", screenAnswers(5000));
        boolean freeAfter = freeForAnotherThread(s);
        record("trajectory running: started " + computed + ", the structure free for a worker while it runs "
                + freeWhileRunning + ", after it ends " + freeAfter);
        assertTrue("the step reaches the trajectory", computed);
        assertTrue("no structure lock is held from the step to a later one", freeWhileRunning);
        assertTrue("and none after the trajectory", freeAfter);
    }

    @Test
    public void cATrajectoryStepThatReturnsEarlyLeavesNoLock() throws Exception {
        window();
        // 1. two structures active when the step runs: the window's own structure is none, the step returns
        Structure two = structure("lock_traj_c1");
        Structure second = structure("lock_traj_c1_other");
        active(two, second);
        onScreen(() -> invoke(window, "performTrajectoryComputation", new Class<?>[]{Structure.class}, two));
        assertTrue("the screen thread answers", screenAnswers(5000));
        assertTrue("the screen thread answers", screenAnswers(5000));
        boolean freeTwo = freeForAnotherThread(two);
        int startedTwo = held.trajectories.size();
        // 2. a second request within 500 ms of the last one: the step returns
        Structure rapid = structure("lock_traj_c2");
        active(rapid);
        set(window, "lastTrajectoryRequestTime", System.currentTimeMillis());
        onScreen(() -> invoke(window, "performTrajectoryComputation", new Class<?>[]{Structure.class}, rapid));
        assertTrue("the screen thread answers", screenAnswers(5000));
        assertTrue("the screen thread answers", screenAnswers(5000));
        boolean freeRapid = freeForAnotherThread(rapid);
        int startedRapid = held.trajectories.size() - startedTwo;
        set(window, "lastTrajectoryRequestTime", null);
        // 3. another single structure active when the step runs: the trajectory is the window's structure's
        Structure asked = structure("lock_traj_c3");
        Structure shown = structure("lock_traj_c3_shown");
        active(shown);
        int before = held.trajectories.size();
        onScreen(() -> invoke(window, "performTrajectoryComputation", new Class<?>[]{Structure.class}, asked));
        boolean computed = waitUntil(() -> held.trajectories.size() == before + 1, 10);
        held.endAll();
        assertTrue("the screen thread answers", screenAnswers(5000));
        assertTrue("the screen thread answers", screenAnswers(5000));
        boolean freeAsked = freeForAnotherThread(asked);
        boolean freeShown = freeForAnotherThread(shown);
        record("trajectory step returning early: two active, started " + startedTwo + ", free " + freeTwo
                + "; within 500 ms, started " + startedRapid + ", free " + freeRapid + "; another structure shown, "
                + "started " + computed + " for " + (held.trajectoryOf.isEmpty() ? "none"
                : held.trajectoryOf.get(held.trajectoryOf.size() - 1).getName()) + ", asked free " + freeAsked
                + ", shown free " + freeShown);
        assertEquals("two active: no trajectory", 0, startedTwo);
        assertTrue("two active: the structure is left free", freeTwo);
        assertEquals("within 500 ms: no trajectory", 0, startedRapid);
        assertTrue("within 500 ms: the structure is left free", freeRapid);
        assertTrue("another structure shown: its trajectory starts", computed);
        assertTrue("another structure shown: the structure asked is left free", freeAsked);
        assertTrue("another structure shown: the structure shown is left free", freeShown);
    }

    // ---- the Fluctuations toggle of the window (NMATopComponent.jToggleFluctuationAction) ----

    @Test
    public void dTheFluctuationToggleDoesNotWaitOnTheScreenThreadForALockAWorkerHolds() throws Exception {
        Structure s = withModes(structure("lock_fluct_d"));
        active(s);
        window();
        boolean answers;
        try (Holder worker = new Holder(s)) {
            pressLater(true);
            answers = screenAnswers(2000);
            if (!answers) {
                stacks("fluctuation toggle while a worker holds the lock");
            }
        }
        boolean computed = waitUntil(() -> held.fluctuations.size() == 1, 10);
        record("fluctuation toggle while a worker holds the structure's lock: the screen thread answers within 2 s "
                + answers + "; the computation then starts " + computed);
        assertTrue("the screen thread does not wait for the structure's lock", answers);
        assertTrue("the toggle reaches the computation", computed);
    }

    @Test
    public void eTheFluctuationToggleHoldsNoLockWhileItsComputationRuns() throws Exception {
        Structure s = withModes(structure("lock_fluct_e"));
        active(s);
        window();
        onScreen(() -> {
            toggle.setSelected(true);
            invoke(window, "jToggleFluctuationAction", new Class<?>[0]);
        });
        boolean computed = waitUntil(() -> held.fluctuations.size() == 1, 10);
        assertTrue("the screen thread answers", screenAnswers(5000));
        boolean freeWhileRunning = freeForAnotherThread(s);
        held.endAll();
        assertTrue("the screen thread answers", screenAnswers(5000));
        assertTrue("the screen thread answers", screenAnswers(5000));
        boolean freeAfter = freeForAnotherThread(s);
        boolean flagFreed = held.tryStartFluctuationComputation(s);
        record("fluctuation toggle: computation started " + computed + ", the structure free for a worker while it "
                + "runs " + freeWhileRunning + ", after it ends " + freeAfter + ", its in-progress mark freed "
                + flagFreed);
        assertTrue("the toggle reaches the computation", computed);
        assertTrue("no structure lock is held from the toggle's step to a later one", freeWhileRunning);
        assertTrue("and none after the computation", freeAfter);
        assertTrue("the in-progress mark is freed when the computation ends", flagFreed);
    }

    // ---- the Fluctuations action of the Visualization menu (StructureFluctuationsViewAction1) ----

    @Test
    public void fTheMenuActionDoesNotWaitOnTheScreenThreadForALockAWorkerHolds() throws Exception {
        Structure s = withModes(structure("lock_menu_f"));
        active(s);
        StructureFluctuationsViewAction1 action = action();
        boolean answers;
        try (Holder worker = new Holder(s)) {
            EventQueue.invokeLater(() -> action.actionPerformed(null));
            answers = screenAnswers(2000);
            if (!answers) {
                stacks("menu action while a worker holds the lock");
            }
        }
        boolean computed = waitUntil(() -> held.fluctuations.size() == 1, 10);
        record("Fluctuations menu action while a worker holds the structure's lock: the screen thread answers within"
                + " 2 s " + answers + "; the computation then starts " + computed);
        assertTrue("the screen thread does not wait for the structure's lock", answers);
        assertTrue("the action reaches the computation", computed);
    }

    @Test
    public void gTheMenuActionHoldsNoLockWhileItsComputationRuns() throws Exception {
        Structure s = withModes(structure("lock_menu_g"));
        active(s);
        StructureFluctuationsViewAction1 action = action();
        onScreen(() -> action.actionPerformed(null));
        boolean computed = waitUntil(() -> held.fluctuations.size() == 1, 10);
        assertTrue("the screen thread answers", screenAnswers(5000));
        boolean freeWhileRunning = freeForAnotherThread(s);
        held.endAll();
        assertTrue("the screen thread answers", screenAnswers(5000));
        assertTrue("the screen thread answers", screenAnswers(5000));
        boolean freeAfter = freeForAnotherThread(s);
        boolean flagFreed = held.tryStartFluctuationComputation(s);
        record("Fluctuations menu action: computation started " + computed + ", the structure free for a worker "
                + "while it runs " + freeWhileRunning + ", after it ends " + freeAfter + ", its in-progress mark freed "
                + flagFreed);
        assertTrue("the action reaches the computation", computed);
        assertTrue("no structure lock is held from the action's step to a later one", freeWhileRunning);
        assertTrue("and none after the computation", freeAfter);
        assertTrue("the in-progress mark is freed when the computation ends", flagFreed);
    }

    // ---- the window, the action, the structures ----

    private void window() throws Exception {
        window = (Window) unsafe.allocateInstance(Window.class);
        set(window, "nmaController", held);
        set(window, "structureController", structures);
        set(window, "tunnelController", Lookup.getDefault().lookup(TunnelController.class));
        // a mode is selected in the list: the step adds no mode of its own
        DefaultListModel<NMA> listed = new DefaultListModel<>();
        listed.addElement(null);
        JList<NMA> list = new JList<>(listed);
        list.setSelectedIndex(0);
        set(window, "testListSel", list);
        toggle = new JToggleButton();
        set(window, "jToggleFluctuation", toggle);
    }

    /** The menu action without its constructor (which needs the OpenGL display), its state off as it starts. */
    private static StructureFluctuationsViewAction1 action() throws Exception {
        StructureFluctuationsViewAction1 action
                = (StructureFluctuationsViewAction1) unsafe.allocateInstance(StructureFluctuationsViewAction1.class);
        Class<?> entryClass = Class.forName("org.openide.util.SharedClassObject$DataEntry");
        Constructor<?> make = entryClass.getDeclaredConstructor();
        make.setAccessible(true);
        Object entry = make.newInstance();
        HashMap<Object, Object> values = new HashMap<>();
        values.put(BooleanStateAction.PROP_BOOLEAN_STATE, Boolean.FALSE);
        setField(entryClass, entry, "map", values);
        setField(entryClass, entry, "initialized", true);
        setField(SharedClassObject.class, action, "dataEntry", entry);
        setField(StructureFluctuationsViewAction1.class, action, "structureController", structures);
        setField(StructureFluctuationsViewAction1.class, action, "nmaController", held);
        return action;
    }

    private Structure structure(String name) {
        Structure s = new Structure();
        s.setId(nextStructureId++);
        s.setName(name);
        locks.put(s, new ReentrantReadWriteLock());
        made.add(s);
        return s;
    }

    /** A structure whose normal modes are there and whose fluctuations are not computed yet. */
    private static Structure withModes(Structure s) throws Exception {
        held.storeLatestNMAResult(s, new NMAResult(1, s));
        held.getFluctMapRawByMode(s).clear();
        return s;
    }

    private static void active(Structure... active) {
        structures.getActiveStructures().clear();
        for (Structure s : active) {
            structures.getActiveStructures().add(s);
        }
    }

    private void pressLater(boolean selected) {
        EventQueue.invokeLater(() -> {
            toggle.setSelected(selected);
            try {
                invoke(window, "jToggleFluctuationAction", new Class<?>[0]);
            } catch (Exception ex) {
                throw new IllegalStateException(ex);
            }
        });
    }

    /** A thread of the test that holds the structure's write lock, as a worker does, until closed. */
    private static final class Holder implements AutoCloseable {

        private final CountDownLatch taken = new CountDownLatch(1);
        private final CountDownLatch release = new CountDownLatch(1);
        private final Thread thread;

        Holder(Structure s) throws InterruptedException {
            thread = new Thread(() -> {
                structures.lockStructureWrite(s);
                taken.countDown();
                try {
                    release.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    structures.unlockStructureWrite(s);
                }
            }, "lock-steps-worker");
            thread.setDaemon(true);
            thread.start();
            assertTrue("the worker holds the lock", taken.await(5, TimeUnit.SECONDS));
        }

        @Override
        public void close() throws InterruptedException {
            release.countDown();
            thread.join(5000);
        }
    }

    /** Whether a thread other than the screen thread can take the structure's lock now. */
    private static boolean freeForAnotherThread(Structure s) {
        if (structures.tryLockStructureRead(s)) {
            structures.unlockStructureRead(s);
            return true;
        }
        return false;
    }

    /** Whether the screen thread runs a posted step within the time. */
    private static boolean screenAnswers(long millis) throws InterruptedException {
        CountDownLatch ran = new CountDownLatch(1);
        EventQueue.invokeLater(ran::countDown);
        return ran.await(millis, TimeUnit.MILLISECONDS);
    }

    private interface Step {

        void run() throws Exception;
    }

    /** Runs the step on the screen thread and waits for it, its exception thrown here. */
    private static void onScreen(Step step) throws Exception {
        Exception[] thrown = {null};
        SwingUtilities.invokeAndWait(() -> {
            try {
                step.run();
            } catch (Exception ex) {
                thrown[0] = ex;
            }
        });
        if (thrown[0] instanceof InvocationTargetException && thrown[0].getCause() instanceof Exception) {
            throw (Exception) thrown[0].getCause();
        }
        if (thrown[0] != null) {
            throw thrown[0];
        }
    }

    private static void invoke(Object target, String name, Class<?>[] types, Object... args) throws Exception {
        Method method = NMATopComponent.class.getDeclaredMethod(name, types);
        method.setAccessible(true);
        method.invoke(target, args);
    }

    private static void set(Object target, String field, Object value) throws Exception {
        setField(NMATopComponent.class, target, field, value);
    }

    private static void setField(Class<?> owner, Object target, String field, Object value) throws Exception {
        Field f = owner.getDeclaredField(field);
        f.setAccessible(true);
        f.set(target, value);
    }

    private static boolean waitUntil(BooleanSupplier condition, long seconds) throws InterruptedException {
        long end = System.currentTimeMillis() + seconds * 1000;
        while (!condition.getAsBoolean() && System.currentTimeMillis() < end) {
            Thread.sleep(20);
        }
        return condition.getAsBoolean();
    }

    /** The screen thread's state and stack, when it does not answer. */
    private static void stacks(String when) {
        for (Map.Entry<Thread, StackTraceElement[]> each : Thread.getAllStackTraces().entrySet()) {
            Thread t = each.getKey();
            if (t.getName().startsWith("AWT-EventQueue") || t.getName().equals("lock-steps-worker")) {
                System.out.println("LOCKSTACK|" + when + ": " + t.getName() + " " + t.getState());
                StackTraceElement[] frames = each.getValue();
                for (int i = 0; i < Math.min(frames.length, 14); i++) {
                    System.out.println("LOCKSTACK|    at " + frames[i]);
                }
            }
        }
    }

    private static void record(String line) {
        System.out.println("LOCKSTEPS|" + line);
    }
}
