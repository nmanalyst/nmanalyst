package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import cz.caver.nma.NMAExport;
import cz.caver.nma.model.NMAResult;
import java.io.File;
import java.util.AbstractSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Spliterator;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Two structures' mode files loaded at once, as a workspace load or the mode-file wizard loads them: the second load
 * begins while the first builds its modes' atom maps. NMAController's map of mode files is replaced by one that holds
 * the first walk of it until another thread puts into it (the second load's Loading constructor), so a walk and a put
 * always meet. Both loads must give their modes, with no residue skipped and nothing logged at SEVERE. (Apply 125: in a
 * reopen of ChartStopTest's r17 that walk met such a put; its ConcurrentModificationException skipped one residue, and
 * the load failed at NMA.setX with "Failed to load NMA file".)
 */
public class ModeLoadsAtOnceTest {

    /** The controller's mode-file map, with its first walk held until another thread puts into it. */
    static final class HoldingMap extends HashMap<Map.Entry<Integer, File>, Structure> {
        volatile boolean armed;
        final CountDownLatch reached = new CountDownLatch(1);
        final CountDownLatch putAfter = new CountDownLatch(1);
        volatile Thread held;
        volatile String walkThrow = "none";

        HoldingMap(Map<Map.Entry<Integer, File>, Structure> from) {
            super(from);
        }

        @Override
        public Structure put(Map.Entry<Integer, File> k, Structure v) {
            Structure r = super.put(k, v);
            if (held != null && Thread.currentThread() != held && putAfter.getCount() > 0) {
                putAfter.countDown();
            }
            return r;
        }

        @Override
        public Set<Map.Entry<Map.Entry<Integer, File>, Structure>> entrySet() {
            final Set<Map.Entry<Map.Entry<Integer, File>, Structure>> inner = super.entrySet();
            return new AbstractSet<Map.Entry<Map.Entry<Integer, File>, Structure>>() {
                @Override
                public Iterator<Map.Entry<Map.Entry<Integer, File>, Structure>> iterator() {
                    return inner.iterator();
                }

                @Override
                public int size() {
                    return inner.size();
                }

                @Override
                public Spliterator<Map.Entry<Map.Entry<Integer, File>, Structure>> spliterator() {
                    final Spliterator<Map.Entry<Map.Entry<Integer, File>, Structure>> s = inner.spliterator();
                    return new Spliterator<Map.Entry<Map.Entry<Integer, File>, Structure>>() {
                        @Override
                        public boolean tryAdvance(Consumer<? super Map.Entry<Map.Entry<Integer, File>, Structure>> a) {
                            return s.tryAdvance(a);
                        }

                        @Override
                        public void forEachRemaining(Consumer<? super Map.Entry<Map.Entry<Integer, File>, Structure>> a) {
                            try {
                                s.forEachRemaining(e -> {
                                    a.accept(e);
                                    maybeHold();
                                });
                            } catch (RuntimeException ex) {
                                if (Thread.currentThread() == held) {
                                    walkThrow = ex.getClass().getName() + " on " + Thread.currentThread().getName();
                                }
                                throw ex;
                            }
                        }

                        @Override
                        public Spliterator<Map.Entry<Map.Entry<Integer, File>, Structure>> trySplit() {
                            return null;
                        }

                        @Override
                        public long estimateSize() {
                            return s.estimateSize();
                        }

                        @Override
                        public int characteristics() {
                            return s.characteristics();
                        }
                    };
                }
            };
        }

        void release() {
            putAfter.countDown();
        }

        private boolean maybeHold() {
            synchronized (this) {
                if (!armed) {
                    return false;
                }
                armed = false;
            }
            held = Thread.currentThread();
            reached.countDown();
            try {
                putAfter.await(60, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return true;
        }
    }

    static final List<LogRecord> SEVERE = new CopyOnWriteArrayList<>();
    static final Handler RECORDS = new Handler() {
        @Override
        public void publish(LogRecord r) {
            if (r.getLevel().intValue() >= Level.SEVERE.intValue()) {
                SEVERE.add(r);
            }
        }

        @Override
        public void flush() {
        }

        @Override
        public void close() {
        }
    };

    private static Map<Map.Entry<Integer, File>, Structure> controllersOwn;

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install();
        Logger.getLogger("").addHandler(RECORDS);
        controllersOwn = NetworkFixture.nma.getActiveModeFileStructMap();
    }

    @AfterClass
    public static void uninstall() throws Exception {
        if (controllersOwn != null) {
            NetworkFixture.nma.setActiveModeFileStructMap(controllersOwn);
        }
        Logger.getLogger("").removeHandler(RECORDS);
        NetworkFixture.uninstall();
    }

    static File written(String name, String chain) throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.t3r(), name, chain);
        try {
            NMAResult r = NetworkFixture.modes(s);
            File f = new File(RoundTrip.folder("mode_loads_at_once"), name + "_nma.dat");
            NMAExport.exportNMAResult(r, f);
            return f;
        } finally {
            NetworkFixture.close(s);
        }
    }

    @Test
    public void twoLoadsAtOnceBothGiveTheirModes() throws Exception {
        File fx = written("loads_x", "A");
        File fy = written("loads_y", "B");
        Structure x = NetworkFixture.open(NetworkFixture.t3r(), "loads_x", "A");
        Structure y = NetworkFixture.open(NetworkFixture.t3r(), "loads_y", "B");
        HoldingMap map = new HoldingMap(controllersOwn);
        NetworkFixture.nma.setActiveModeFileStructMap(map);
        try {
            int severeBefore = SEVERE.size();
            int logBefore = RoundTrip.log != null && RoundTrip.log.lines != null ? RoundTrip.log.lines.size() : 0;
            final NMAResult[] got = new NMAResult[2];
            CountDownLatch xDone = new CountDownLatch(1);
            CountDownLatch yDone = new CountDownLatch(1);
            map.armed = true;
            NetworkFixture.nma.loadNormalModesAsync(x, fx, r -> {
                got[0] = r;
                xDone.countDown();
            });
            // the second load begins while the first's walk is held, or once the first has ended without one
            long until = System.currentTimeMillis() + 120_000;
            while (System.currentTimeMillis() < until && map.reached.getCount() > 0 && xDone.getCount() > 0) {
                Thread.sleep(20);
            }
            boolean held = map.reached.getCount() == 0;
            NetworkFixture.nma.loadNormalModesAsync(y, fy, r -> {
                got[1] = r;
                yDone.countDown();
            });
            assertTrue("the first load ended", xDone.await(120, TimeUnit.SECONDS));
            assertTrue("the second load ended", yDone.await(120, TimeUnit.SECONDS));
            List<String> severe = new ArrayList<>();
            for (LogRecord r : SEVERE.subList(severeBefore, SEVERE.size())) {
                severe.add(r.getMessage() + (r.getThrown() == null ? "" : ": " + r.getThrown()));
            }
            List<String> skipped = new ArrayList<>();
            if (RoundTrip.log != null && RoundTrip.log.lines != null) {
                for (String l : RoundTrip.log.lines.subList(logBefore, RoundTrip.log.lines.size())) {
                    if (l.contains("Error processing residue") || l.contains("Failed to load NMA file")) {
                        skipped.add(l);
                    }
                }
            }
            String seen = "(a walk held: " + held + ", it threw: " + map.walkThrow + "; SEVERE " + severe + "; lines " + skipped + ")";
            assertNotNull("the first structure's modes, loaded while the second load began " + seen, got[0]);
            assertNotNull("the second structure's modes " + seen, got[1]);
            assertTrue("no residue skipped and no load failed " + seen, skipped.isEmpty());
            assertTrue("nothing logged at SEVERE " + seen, severe.isEmpty());
        } finally {
            map.release();
            NetworkFixture.nma.setActiveModeFileStructMap(controllersOwn);
            NetworkFixture.close(x);
            NetworkFixture.close(y);
        }
    }
}
