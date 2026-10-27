package cz.caver.nma;

import cz.caver.nma.properties.AmplitudeProperty;
import cz.caver.nma.properties.CorrelationProperty;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.PropertyController_OLD;
import cz.visitlab.visualization.properties.IPropertyID;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * The property controller (PropertyController_OLD) of the old visualization API, as every data item and chart uses
 * it: a lookup of a property the registry does not hold ends with an exception and leaves no lock held, and a
 * property registered again stays the registered object for every thread.
 * <p>
 * Before, the exception's message asked the property its name, and the name is looked up by the same method, so the
 * lookup recursed until the stack overflowed. An overflow that struck while a level released its read lock left that
 * lock held after the thread had ended, and the next registration (every NMAController constructor makes ten) waited
 * for the write lock forever. A thread met such a property after a registration of the same ID replaced the object
 * its cache held: every lookup hashes the thread's cache, which asks each cached property its name.
 * <p>
 * The application's own controller; the properties under IDs of the test's own.
 */
public class PropertyControllerLockTest {

    private enum TestPropertyID implements IPropertyID {
        AFTER_THE_LOOKUPS, SAME_CLASS, OTHER_CLASS
    }

    private static PropertyController_OLD controller() {
        return PropertyController_OLD.getDefault();
    }

    private static ReentrantReadWriteLock lock() throws ReflectiveOperationException {
        Field f = PropertyController_OLD.class.getDeclaredField("rwLock");
        f.setAccessible(true);
        return (ReentrantReadWriteLock) f.get(controller());
    }

    private static ExecutorService anotherThread() {
        return Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "property-lookups");
            t.setDaemon(true);
            return t;
        });
    }

    /** The property's name, asked after descending the given number of frames. */
    private static String nameAt(int depth, GenericProperty property) {
        return depth <= 0 ? property.getName() : nameAt(depth - 1, property);
    }

    /** Whether a registration on a thread of its own completes within ten seconds. */
    private static boolean registrationCompletes(IPropertyID id, GenericProperty property) throws InterruptedException {
        Thread t = new Thread(() -> controller().registerProperty(id, property), "registration");
        t.setDaemon(true);
        t.start();
        t.join(10_000);
        return !t.isAlive();
    }

    /**
     * The name of a property the registry does not hold, asked from stack depths 0 to 300 (where the recursion's
     * overflow strikes depends on the depth it starts at): an IllegalStateException naming the class every time, no
     * read lock held after any, and a registration after them completes.
     */
    @Test(timeout = 300_000)
    public void aLookupOfAnUnregisteredPropertyEndsWithAnExceptionAndLeavesNoLockHeld() throws Exception {
        GenericProperty unregistered = new CorrelationProperty();
        List<String> wrong = new ArrayList<>();
        for (int depth = 0; depth <= 300; depth += 7) {
            final int d = depth;
            Throwable[] ended = new Throwable[1];
            Thread t = new Thread(() -> {
                try {
                    nameAt(d, unregistered);
                } catch (Throwable thrown) {
                    ended[0] = thrown;
                }
            }, "unregistered-name");
            t.setDaemon(true);
            t.start();
            t.join(60_000);
            int held = lock().getReadLockCount();
            if (!(ended[0] instanceof IllegalStateException)
                    || !("Property (" + CorrelationProperty.class.getName() + ") not registered.").equals(ended[0].getMessage())
                    || held != 0) {
                wrong.add("depth " + d + ": " + ended[0] + ", read locks held " + held);
            }
        }

        boolean registered = registrationCompletes(TestPropertyID.AFTER_THE_LOOKUPS, new CorrelationProperty());

        assertEquals("lookups that did not end with the exception or left a lock held", "[]", wrong.toString());
        assertTrue("a registration after the lookups did not complete within 10 s", registered);
    }

    /** The same property registered again: the registered object stays, for the registering thread and any other. */
    @Test(timeout = 60_000)
    public void theSamePropertyRegisteredAgainStaysTheSameObjectForEveryThread() throws Exception {
        CorrelationProperty first = new CorrelationProperty();
        controller().registerProperty(TestPropertyID.SAME_CLASS, first);
        ExecutorService other = anotherThread();
        try {
            assertSame(first, other.submit(() -> controller().getProperty(TestPropertyID.SAME_CLASS)).get());

            controller().registerProperty(TestPropertyID.SAME_CLASS, new CorrelationProperty());

            assertSame(first, controller().getProperty(TestPropertyID.SAME_CLASS));
            assertSame(first, other.submit(() -> controller().getProperty(TestPropertyID.SAME_CLASS))
                    .get(30, TimeUnit.SECONDS));
            assertEquals("SAME CLASS", other.submit(first::getName).get(30, TimeUnit.SECONDS));
            assertEquals(0, lock().getReadLockCount());
        } finally {
            other.shutdownNow();
        }
    }

    /**
     * A property of another class replacing a registered one (left as before: the registry takes the new object): the
     * thread that cached the old one ends its next lookup with the IllegalStateException naming the old class, holds
     * no lock, and a later registration completes.
     */
    @Test(timeout = 60_000)
    public void aPropertyOfAnotherClassReplacingOneEndsAnotherThreadsLookupWithTheException() throws Exception {
        CorrelationProperty replaced = new CorrelationProperty();
        controller().registerProperty(TestPropertyID.OTHER_CLASS, replaced);
        ExecutorService other = anotherThread();
        try {
            assertSame(replaced, other.submit(() -> controller().getProperty(TestPropertyID.OTHER_CLASS)).get());

            AmplitudeProperty replacing = new AmplitudeProperty();
            controller().registerProperty(TestPropertyID.OTHER_CLASS, replacing);
            assertSame(replacing, controller().getProperty(TestPropertyID.OTHER_CLASS));

            Throwable ended = null;
            try {
                other.submit(() -> controller().getProperty(TestPropertyID.OTHER_CLASS)).get(30, TimeUnit.SECONDS);
            } catch (ExecutionException ex) {
                ended = ex.getCause();
            }
            assertTrue(String.valueOf(ended), ended instanceof IllegalStateException);
            assertEquals("Property (" + CorrelationProperty.class.getName() + ") not registered.", ended.getMessage());
            assertEquals(0, lock().getReadLockCount());
            assertFalse(lock().isWriteLocked());
            assertTrue("a later registration did not complete within 10 s",
                    registrationCompletes(TestPropertyID.OTHER_CLASS, new AmplitudeProperty()));
        } finally {
            other.shutdownNow();
        }
    }
}
