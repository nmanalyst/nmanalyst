package cz.caver.nma.verification;

import java.awt.Component;
import java.awt.Graphics2D;
import java.awt.event.InputEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Field;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import javax.imageio.ImageIO;
import javax.swing.JFormattedTextField;
import javax.swing.JSpinner;
import javax.swing.SwingUtilities;
import org.openide.util.Lookup;

/**
 * The verification session's helpers for the event thread: run code there and wait for it, wait for a condition
 * with a timeout, paint a Swing component into a PNG, type into a spinner the way a user does, and read a field by
 * reflection, read only.
 */
final class SessionUi {

    private SessionUi() {
    }

    /** Runs the callable on the event thread and returns its result (rethrowing what it threw). */
    static <T> T onEdt(Callable<T> callable) throws Exception {
        if (SwingUtilities.isEventDispatchThread()) {
            return callable.call();
        }
        AtomicReference<T> result = new AtomicReference<>();
        AtomicReference<Exception> failure = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                result.set(callable.call());
            } catch (Exception ex) {
                failure.set(ex);
            }
        });
        if (failure.get() != null) {
            throw failure.get();
        }
        return result.get();
    }

    /** Runs the code on the event thread and waits for it. */
    static void onEdt(Runnable runnable) throws Exception {
        onEdt(() -> {
            runnable.run();
            return null;
        });
    }

    /**
     * Waits until the condition holds, evaluating it on the event thread every 250 ms.
     *
     * @return whether it held before the timeout
     */
    static boolean waitFor(BooleanSupplier condition, long timeoutMillis) throws InterruptedException {
        long end = System.currentTimeMillis() + timeoutMillis;
        while (true) {
            try {
                if (onEdt(condition::getAsBoolean)) {
                    return true;
                }
            } catch (InterruptedException ex) {
                throw ex;
            } catch (Exception ex) {
                // a condition that throws has not held yet
            }
            if (System.currentTimeMillis() >= end) {
                return false;
            }
            Thread.sleep(250);
        }
    }

    /**
     * Paints the component into a PNG in the folder (on the event thread), at the component's own size. The session
     * never paints the 3D view (an OpenGL panel whose image here would be its last read-back frame, if any) nor the
     * main window that holds it.
     *
     * @return the PNG, or null when the component has no size
     */
    static File png(Component component, File folder, String name) throws Exception {
        return onEdt(() -> {
            int w = component.getWidth();
            int h = component.getHeight();
            if (w <= 0 || h <= 0) {
                return null;
            }
            BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = image.createGraphics();
            try {
                component.printAll(g);
            } finally {
                g.dispose();
            }
            File file = new File(folder, name.replaceAll("[^A-Za-z0-9._-]", "_") + ".png");
            ImageIO.write(image, "png", file);
            return file;
        });
    }

    /**
     * Types the text into the spinner's editor and commits it, which is what typing and pressing Enter or Tab does:
     * the formatter commits the value into the spinner's model and the spinner's change listeners run.
     */
    static void typeIntoSpinner(JSpinner spinner, String text) throws Exception {
        onEdt(() -> {
            JFormattedTextField field = ((JSpinner.DefaultEditor) spinner.getEditor()).getTextField();
            field.setText(text);
            field.commitEdit();
            return null;
        });
    }

    /**
     * The extended (down) modifiers of a key mask of the old style, such as a chart panel's {@code selectionMask}
     * ({@code ALT_MASK} on macOS, {@code CTRL_MASK} elsewhere). A mouse event made with them has the old-style bits
     * again in {@code getModifiers()}, which is what the panel's listener tests.
     */
    static int downMaskOf(int keyMask) {
        int down = 0;
        if ((keyMask & InputEvent.SHIFT_MASK) != 0) {
            down |= InputEvent.SHIFT_DOWN_MASK;
        }
        if ((keyMask & InputEvent.CTRL_MASK) != 0) {
            down |= InputEvent.CTRL_DOWN_MASK;
        }
        if ((keyMask & InputEvent.META_MASK) != 0) {
            down |= InputEvent.META_DOWN_MASK;
        }
        if ((keyMask & InputEvent.ALT_MASK) != 0) {
            down |= InputEvent.ALT_DOWN_MASK;
        }
        if ((keyMask & InputEvent.ALT_GRAPH_MASK) != 0) {
            down |= InputEvent.ALT_GRAPH_DOWN_MASK;
        }
        return down;
    }

    /** The result of a read by reflection: the value, or why it could not be read. */
    static final class Read {

        final Object value;
        final String missing;

        private Read(Object value, String missing) {
            this.value = value;
            this.missing = missing;
        }

        boolean found() {
            return missing == null;
        }
    }

    /**
     * Follows a chain of field names from the target and returns the last value. Read only: nothing is ever set.
     * A missing field (or a null on the way) gives a Read that says so, never a value.
     */
    static Read read(Object target, String... fieldNames) {
        Object value = target;
        StringBuilder path = new StringBuilder(target == null ? "null" : target.getClass().getSimpleName());
        for (String name : fieldNames) {
            if (value == null) {
                return new Read(null, path + " is null");
            }
            Field field = findField(value.getClass(), name);
            path.append('.').append(name);
            if (field == null) {
                return new Read(null, "no field " + path);
            }
            try {
                field.setAccessible(true);
                value = field.get(value);
            } catch (IllegalAccessException | RuntimeException ex) {
                return new Read(null, "cannot read " + path + ": " + ex);
            }
        }
        return new Read(value, null);
    }

    private static Field findField(Class<?> type, String name) {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            try {
                return c.getDeclaredField(name);
            } catch (NoSuchFieldException ex) {
                // look in the superclass
            }
        }
        return null;
    }

    /**
     * A class of any enabled module, through the platform's system class loader (for a module the NMA module does not
     * depend on), or null when it is not there.
     */
    static Class<?> systemClass(String name) {
        ClassLoader loader = Lookup.getDefault().lookup(ClassLoader.class);
        try {
            return Class.forName(name, false, loader != null ? loader : SessionUi.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError ex) {
            return null;
        }
    }
}
