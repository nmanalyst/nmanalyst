package cz.caver.nma.workspace;

import com.caversoft.structure.controller.StructureController;
import cz.caver.controller.selection.SelectionController;
import cz.caver.nma.NMAController;
import cz.caver.workspace.WorkspaceController;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.swing.SwingUtilities;
import org.openide.util.Lookup;
import org.openide.windows.TopComponent;

/**
 * (apply 223, to-do A15) The fluctuation windows a test builds, closed and taken off the shared controllers at the
 * class's end. A FluctuationTopComponent and the FluctuationPanel inside it register themselves with the structure,
 * selection, workspace, colour and NMA controllers when they are built, and nothing takes them off: a window a class
 * left answered the events of every later class of the JVM, and its panel's timer then waited on the screen's thread
 * for a fluctuation computation a later test held (apply 211's red of FluctuationRestoreLockTest). They are taken off the
 * controllers they hold in their own fields (those they registered with, whatever the lookup holds by then) and the
 * lookup's present ones; their timers are stopped.
 */
public final class FluctuationWindows {

    private static final List<Object> BUILT = new CopyOnWriteArrayList<>();

    /** What a window and its panel register; each is called on every controller that has it. */
    private static final String[] REMOVALS = {"removeStructureListener", "removeStructureActivityListener",
        "removeSelectionListener", "removeSelectionActivityListener", "removeSelectionChangeListener", "removeListener",
        "removeWorkspaceStateListener", "removeColorListener"};

    private FluctuationWindows() {
    }

    /** A window a test built, kept to be closed by {@link #closeAll}. */
    public static <T> T track(T window) {
        BUILT.add(window);
        return window;
    }

    /** Closes every window {@link #track} kept, as {@link #close} does. */
    public static void closeAll() throws Exception {
        for (Object window : BUILT) {
            close(window);
        }
        BUILT.clear();
    }

    /** Closes the window and takes it and its fluctuation panel off the controllers, on the screen's thread. */
    public static void close(Object window) throws Exception {
        close(window, 30_000);
    }

    /** As {@link #close(Object)}, waiting for the screen's thread at most limitMillis. */
    static void close(Object window, long limitMillis) throws Exception {
        if (window == null) {
            return;
        }
        Exception[] failed = {null};
        Runnable now = () -> {
            try {
                closeNow(window);
            } catch (Exception e) {
                failed[0] = e;
            }
        };
        if (SwingUtilities.isEventDispatchThread()) {
            now.run();
        } else {
            // a blocked screen's thread fails the close instead of hanging the class's clean-up (apply 223's review)
            java.util.concurrent.CountDownLatch done = new java.util.concurrent.CountDownLatch(1);
            SwingUtilities.invokeLater(() -> {
                try {
                    now.run();
                } finally {
                    done.countDown();
                }
            });
            if (!done.await(limitMillis, java.util.concurrent.TimeUnit.MILLISECONDS)) {
                throw new IllegalStateException("the screen's thread did not close the fluctuation window within "
                        + limitMillis + " ms: it is blocked");
            }
        }
        if (failed[0] != null) {
            throw failed[0];
        }
    }

    private static void closeNow(Object window) throws Exception {
        ((TopComponent) window).close();
        Object panel = field(window, "fluctuationPanel1");
        Map<Object, Boolean> controllers = new IdentityHashMap<>();
        for (String name : new String[]{"structureController", "nmaController", "selectionController", "workspaceController"}) {
            add(controllers, field(window, name));
        }
        if (panel != null) {
            for (String name : new String[]{"structureController", "nmaController", "selectionController",
                "structureColorController", "controller"}) {
                add(controllers, field(panel, name));
            }
        }
        for (Class<?> c : new Class<?>[]{StructureController.class, SelectionController.class, NMAController.class,
            WorkspaceController.class}) {
            add(controllers, Lookup.getDefault().lookup(c));
        }
        for (Object controller : controllers.keySet()) {
            off(window, controller);
            Object modifications = field(controller, "structureModificationListeners");
            if (modifications instanceof List) {
                // the structure controller has no method that takes a modification listener off: its list
                ((List<?>) modifications).remove(window);
            }
            if (panel != null) {
                off(panel, controller);
            }
        }
        if (panel != null) {
            for (String timer : new String[]{"recomputeDebounceTimer", "selectionRecomputeTimer"}) {
                Object t = field(panel, timer);
                if (t instanceof javax.swing.Timer) {
                    ((javax.swing.Timer) t).stop();
                }
            }
        }
    }

    private static void add(Map<Object, Boolean> controllers, Object controller) {
        if (controller != null) {
            controllers.put(controller, true);
        }
    }

    /** Calls each of REMOVALS the controller has for the listener's type (one argument, the listener). */
    private static void off(Object listener, Object controller) throws Exception {
        for (Method m : controller.getClass().getMethods()) {
            if (m.getParameterCount() == 1 && m.getParameterTypes()[0].isInstance(listener)) {
                for (String name : REMOVALS) {
                    if (m.getName().equals(name)) {
                        m.invoke(controller, listener);
                    }
                }
            }
        }
    }

    /** The field of the object or of a superclass, or null when there is none. */
    private static Object field(Object target, String name) throws Exception {
        for (Class<?> c = target.getClass(); c != null; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(target);
            } catch (NoSuchFieldException up) {
                // its superclass
            }
        }
        return null;
    }
}
