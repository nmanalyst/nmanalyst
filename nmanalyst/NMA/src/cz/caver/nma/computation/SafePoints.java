package cz.caver.nma.computation;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * The named safe points of a computation, where a test can hold its worker and see where a stopped worker ended. A
 * worker passes a safe point with {@link #pass}; in the application no hold is set and it returns at once. A test
 * holds the next worker that passes a point for a subject (a structure's name), waits until it is held, triggers what
 * it tests, and releases it. A worker that stops at a safe point records it ({@link #stopped}), so a test can name
 * where the stop took effect.
 *
 * @author Pierre Bedoucha
 */
public final class SafePoints {

    private static final Map<String, Hold> HOLDS = new ConcurrentHashMap<>();
    /** Every hold made since the last clear, reached or not: pass takes a reached one out of HOLDS. */
    private static final Set<Hold> MADE = ConcurrentHashMap.newKeySet();
    private static final Map<String, String> STOPPED_AT = new ConcurrentHashMap<>();
    private static final Map<String, IOException> FAILED_READS = new ConcurrentHashMap<>();

    private SafePoints() {
    }

    /** A worker at the named safe point of the subject: held there while a test holds the point. */
    public static void pass(String point, String subject) {
        if (HOLDS.isEmpty()) {
            return;
        }
        Hold hold = HOLDS.remove(key(point, subject));
        if (hold != null) {
            hold.reached.countDown();
            try {
                hold.released.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    /**
     * A worker about to read data at the named read point of the subject: it throws the failure a test set there
     * ({@link #failReads}), each time it passes, until cleared; otherwise it passes as at a safe point.
     */
    public static void read(String point, String subject) throws IOException {
        if (!FAILED_READS.isEmpty()) {
            IOException failure = FAILED_READS.get(key(point, subject));
            if (failure != null) {
                throw failure;
            }
        }
        pass(point, subject);
    }

    /** Makes every read of the subject at the point throw the failure, until {@link #clear} (a read that fails). */
    public static void failReads(String point, String subject, IOException failure) {
        FAILED_READS.put(key(point, subject), failure);
    }

    /** A worker of the subject stopped at the named safe point. */
    public static void stopped(String point, String subject) {
        STOPPED_AT.put(subject, point);
    }

    /** The safe point where the subject's last stopped worker ended, or null. */
    public static String stoppedAt(String subject) {
        return STOPPED_AT.get(subject);
    }

    /** Holds the next worker that passes the point for the subject (one worker, once). */
    public static Hold hold(String point, String subject) {
        Hold hold = new Hold();
        MADE.add(hold);
        HOLDS.put(key(point, subject), hold);
        STOPPED_AT.remove(subject);
        return hold;
    }

    /** Lets every held worker go, one already held included, and forgets every hold not yet reached (a test's end). */
    public static void clear() {
        for (Hold hold : MADE) {
            hold.released.countDown();
        }
        MADE.clear();
        HOLDS.clear();
        STOPPED_AT.clear();
        FAILED_READS.clear();
    }

    private static String key(String point, String subject) {
        return point + "\u0000" + subject;
    }

    /** A worker held at a safe point. */
    public static final class Hold {

        private final CountDownLatch reached = new CountDownLatch(1);
        private final CountDownLatch released = new CountDownLatch(1);

        /** Waits until a worker is held here; false if none came within the wait. */
        public boolean awaitReached(long seconds) throws InterruptedException {
            return reached.await(seconds, TimeUnit.SECONDS);
        }

        /** Lets the held worker go on. */
        public void release() {
            released.countDown();
        }
    }
}
