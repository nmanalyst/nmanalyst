package com.caversoft.structure.tertiary;

import com.caversoft.core.collection.CompositeList;
import com.caversoft.log.Log;
import com.caversoft.structure.io.RandomAccessAtomPositionsInput;
import com.caversoft.structure.Structure;
import com.caversoft.structure.exception.StructureInconsistenceException;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Queue;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import javax.vecmath.Vector3f;

/**
 * Atom positions in time. The class is not thread-safe, but some methods such
 * as {@code getSnapshot} are.
 * 
 * TODO breaks have to be stored in workspace.
 *
 * @author <a href="mailto:author07@nmanalyst.invalid">Ondřej Strnad</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class BufferedAtomPositions implements AtomPositions {

    /**
     * Number of buffered snapshots (PDB files from the hard drive) and number
     * of snapshots from which tunnels are read.
     */
    public static final int BUFFER_SIZE = 32; // 4 is minimum due to the interpolation in dynamics
    private static final int CACHE_SIZE = 16;
    public static boolean FORCED_USAGE = false;
    /**
     * Log.
     */
    private Log log = new Log(BufferedAtomPositions.class);
    /**
     * List of all snapshots;
     */
    private List<File> snapshots = null;
    /**
     * Main buffer.
     */
    private int sparsity = 1;
    /**
     * Structure.
     */
    private Structure structure = null;
    /**
     * Support for adding atoms, e.g., hydrogen computation.
     */
    private Map<Integer, List<Vector3f>> extraPositions = new HashMap<>();
    /**
     * Support for atom removal.
     */
    private int breaksSize = 0;
    private NavigableMap<Integer, Integer> breaks = new TreeMap<>();
    /**
     * Little performance tweak: just for not computing the center point over
     * and over again.
     */
    private Map<Integer, Vector3f> centers = new HashMap<>();
    /**
     * Input.
     */
    private int snapshotCount;
    private RandomAccessAtomPositionsInput positionsIn;
    /**
     * Buffer.
     */
    private SortedMap<Integer, List<Vector3f>> buffer
            = Collections.synchronizedSortedMap(new TreeMap<>());
    /**
     * Forward buffering algorithm.
     */
    private Buffering buffering = new Buffering();
    /**
     * Simple cache to retain neighbors. Enables limited random access for
     * other methods, e.g., interpolation in {@link Structure#getAtomPosition}.
     */
    private Cache cache = new Cache();
    /**
     * Support for thread name generation.
     */
    private static int nextThreadId = 0;
    
    public BufferedAtomPositions(List<File> snapshots, Structure structure) {
        this.snapshots = snapshots;
        this.structure = structure;
        startBufferingThread();
    }
    
    public BufferedAtomPositions(RandomAccessAtomPositionsInput positionsIn, Structure structure) throws IOException {
        this.positionsIn = positionsIn;
        this.snapshotCount = positionsIn.getSnapshotCount();
        this.structure = structure;
        startBufferingThread();
    }

    private void startBufferingThread() {
        Thread t = new Thread(buffering, "CA-Buffering-Thread-" + nextThreadId++);
        t.setUncaughtExceptionHandler((Thread bt, Throwable ex) -> {
            log.warn("Unhandled exception when buffering structure " + structure.getName(), ex);
            // restart buffering thread
            startBufferingThread();
        });
        t.start();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Vector3f getPosition(int atomId, int snapshotId) {
        List<Vector3f> positions = getSnapshotImpl(snapshotId);

        // add offset due to possible breaks caused by atom removal
        int positionIdx = atomId;
        Map.Entry<Integer, Integer> prevBreak = breaks.floorEntry(positionIdx);
        if (prevBreak != null) {
            positionIdx += prevBreak.getValue();
        }
        
        if (positionIdx >= positions.size()) {
            // extra positions are created while computing new atoms, i.e. hydrogen computation
            if (extraPositions.containsKey(snapshotId)) {
                int extraAtomIndex = positionIdx - positions.size();
                return extraPositions.get(snapshotId).get(extraAtomIndex);
            } else {
                // TODO throw invalid argument exception
                return null;
            }
        } else if (positions.get(positionIdx) == null) {
            throw new IllegalStateException("Should not happen!!!");
        }

        return positions.get(positionIdx);
    }

    @Override
    public void setPosition(int atomId, int snapshotId, Vector3f position) {
        // nothing to be done here
    }

    @Override
    public void addPosition(int snapshotId, Vector3f position) {
        List<Vector3f> positions = extraPositions.get(snapshotId);
        if (positions == null) {
            positions = new ArrayList<>();
            extraPositions.put(snapshotId, positions);
        }
        positions.add(position);
    }

    /**
     * {@inheritDoc}
     * Batch method {@link #removePositions} should be preferred instead.
     * 
     * @param atomId 
     */
    @Override
    public void removePosition(int atomId) {
        removePositions(Collections.singletonList(atomId));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void removePositions(List<Integer> atomIds) {
        int snapshotSize = getSnapshotImpl(structure.getCurrentKeyFrameSafe()).size();
        
        // process atom IDs in descending order otherwise higher IDs would become invalid
        atomIds = new ArrayList<>(atomIds);
        Collections.sort(atomIds);
        
        for (int i = 0; i < atomIds.size(); i++) {
            int atomId = atomIds.get(i) - i; // removal of an ID decrements the following IDs
            
            int positionIdx = atomId + breaksSize - snapshotSize;
            if (positionIdx > 0) {
                // remove added positions
                for (List<Vector3f> positions : extraPositions.values()) {
                    positions.remove(positionIdx);
                }
            } else {
                // mark original positions removed
                NavigableMap<Integer, Integer> nextBreaks = breaks.tailMap(atomId, true);
                
                if (!nextBreaks.isEmpty()) {
                    int next = nextBreaks.firstKey();
                    
                    if (atomId < next - 1) {
                        // add new break
                        Map.Entry<Integer, Integer> before = breaks.floorEntry(atomId);
                        int offset = 1;
                        if (before != null) {
                            offset += before.getValue();
                        }
                        breaks.put(atomId, offset);
                        // nextBreak is affected by breaks.put
                        nextBreaks = breaks.tailMap(next, true);
                    } else if (atomId == next) {
                        Integer nextnextOffset = breaks.get(next + 1);
                        if (nextnextOffset != null) {
                            // merge breaks that were separated by one atom
                            breaks.replace(atomId, nextnextOffset + 1);
                            breaks.remove(next + 1);
                            nextBreaks = breaks.tailMap(next + 2, true);
                        } else {
                            // enlarge current break
                            int nextOffset = breaks.get(next);
                            breaks.replace(atomId, nextOffset + 1);
                            nextBreaks = breaks.tailMap(next + 1, true);
                        }
                    }

                    // increment and shift other next breaks
                    Map<Integer, Integer> shiftedBreaks = new TreeMap<>();
                    for (Map.Entry<Integer, Integer> b : nextBreaks.entrySet()) {
                        shiftedBreaks.put(b.getKey() - 1, b.getValue() + 1);
                    }
                    nextBreaks.clear();
                    breaks.putAll(shiftedBreaks);
                } else {
                    // add new break
                    Map.Entry<Integer, Integer> before = breaks.floorEntry(atomId);
                    int offset = 1;
                    if (before != null) {
                        offset += before.getValue();
                    }
                    breaks.put(atomId, offset);
                }

                breaksSize++;
            }
        }
        
        // recompute centers after atom removal
        centers.clear();
        
        reset();
    }

    @Override
    public void addSnapshot(List<Vector3f> snapshot) {
        // nothing to be done here
    }

    @Override
    public void removeSnapshot(int index) {
        // nothing to be done here
    }

    /**
     * Gets atom positions in a snapshot. The method is thread-safe.
     * Note, positions of removed atoms are <b>not</b> contained.
     * 
     * @param snapshotId
     * @return 
     */
    @Override
    public List<Vector3f> getSnapshot(int snapshotId) {
        List<Vector3f> snapshot = getSnapshotImpl(snapshotId);
        
        if (!breaks.isEmpty()) {
            // copy positions without breaks
            List<Vector3f> positions = new ArrayList<>(snapshot.size() - breaksSize);
            
            // copy positions up to last break
            int i = 0;
            int removed = 0;
            for (Map.Entry<Integer, Integer> b : breaks.entrySet()) {
                int gap = b.getKey() + removed; // gap starts are shifted by previous gaps
                for (; i < gap; i++) {
                    positions.add(snapshot.get(i));
                }
                i += b.getValue() - removed; // lengths are accumulated
                removed = b.getValue();
            }
            
            // copy remaining positions (after last break)
            for (; i < snapshot.size(); i++) {
                positions.add(snapshot.get(i));
            }
            
            snapshot = positions;
        }
        
        // append extra positions if present
        List<Vector3f> extra = extraPositions.get(snapshotId);
        if (extra != null) {
            return new CompositeList<>(snapshot, extra);
        } else {
            return snapshot;
        }
    }
    
    /**
     * Gets atom positions in a snapshot. The method is thread-safe.
     * Note, positions of removed atoms <b>are</b> also contained while
     * positions of extra atoms <b>are not</b>.
     * 
     * @param snapshotId
     * @return 
     */
    private synchronized List<Vector3f> getSnapshotImpl(int snapshotId) {
        // remove old snapshots and resume buffering
        Map<Integer, List<Vector3f>> old = buffer.headMap(snapshotId);
        if (!old.isEmpty()) {
            old.clear();
            buffering.resume(); // note, there might be delay before running
        }
        
        // cache - optimize retrieving of snapshots in neighborhood
        List<Vector3f> positions = cache.get(snapshotId);
        if (positions != null) {
            return positions;
        }
        
        // buffer - optimize retrieving of snapshots forwards
        positions = buffer.get(snapshotId);
        if (positions == null) {
            positions = restart(snapshotId);
        }
        
        // cache used snapshot
        cache.put(snapshotId, positions);
        
        return positions;
    }
    
    private List<Vector3f> restart(int snapshot) {
        buffering.stop();

        // clear buffer but keep snapshots in new interval
        buffer.headMap(snapshot).clear();
        buffer.tailMap(snapshot + BUFFER_SIZE).clear();

        // get snapshot synchronouslly
        List<Vector3f> positions;
        try {
            // buffer current snapshot
            positions = readPositions(snapshot);
            buffer.put(snapshot, positions);
        } catch (IOException ex) {
            throw new RuntimeException(ex);
        }

        // buffer following snapshots
        int nextSnapshot = (snapshot + 1) % getSnapshotCount();
        buffering.start(nextSnapshot);

        return positions;
    }
    
    private List<Vector3f> readPositions(int snapshot) throws IOException {
        if (positionsIn == null) {
            return reloadPositionsFromPDB(snapshot);
        }
        return positionsIn.readPositions(snapshot);
    }
    
    @Override
    public int getSnapshotCount() {
        int count;
        if (positionsIn != null) {
            count = snapshotCount;
        } else {
            count = snapshots.size();
        }
        return count;
    }

    public synchronized void reset() {
        buffering.stop();
        buffer.clear();
        cache.clear();
    }

    @Override
    public Vector3f getCenter(int snapshotId) {
        if (!centers.containsKey(snapshotId)) {
            Vector3f center = new Vector3f();

            List<Vector3f> snapshot = getSnapshot(snapshotId);

            for (Vector3f v : snapshot) {
                center.x += v.x;
                center.y += v.y;
                center.z += v.z;
            }
            center.scale(1f / snapshot.size());

            centers.put(snapshotId, center);
        }

        return centers.get(snapshotId);
    }

    /**
     * Checks the selected sequence for consistency.
     *
     * @throws StructureInconsistenceException
     */
    public void checkSequence() throws StructureInconsistenceException {
        if (positionsIn != null) {
            // TODO
            return;
        }
        String pdbLine;
        for (int i = 0; i < Math.min(snapshots.size(), 10); i++) {
            File file = snapshots.get(i);
            int counter = 0;
            try (BufferedReader br = new BufferedReader(new FileReader(file))) {
                while ((pdbLine = br.readLine()) != null) {
                    // loading header from PDB file
                    if (pdbLine.startsWith("HEADER")) {
                    } else if ((pdbLine.startsWith("ATOM") || pdbLine.startsWith("HETATM"))) {
                        int serialNumber = Integer.valueOf(pdbLine.substring(6, 11).trim());

                        if (structure.getAtomBySerialNumber(serialNumber) != null) {
                            counter++;
                        }
                        //if (removedAtoms.contains(serialNumber)) {
                        //    continue;
                        //}

                        //counter++;
                    }
                }

                if (counter != structure.getAtomCount()) {
                    throw new StructureInconsistenceException();
                }
            } catch (IOException ex) {
                log.error(ex);
            }
        }
    }
    
    /**
     * Method for loading positions from trajectory.
     *
     * @param snapshot
     * @return
     */
    /*public Vector3f[] reloadPositions(int snapshot) {
        if (positionsIn != null) {
            try {
                int count = threadCount.incrementAndGet();
                if (count == 2) {
                    throw new IllegalStateException();
                }
                return positionsIn.readPositions(snapshot).toArray(new Vector3f[] {});
            } catch (IOException ex) {
                // TODO
                throw new RuntimeException(ex.fillInStackTrace());
            } finally {
                threadCount.decrementAndGet();
            }
        } else {
            return reloadPositionsFromPDB(snapshot);
        }
    }*/
    
    private List<Vector3f> reloadPositionsFromPDB(int snapshot) throws IOException {
        File sourceFile = snapshots.get(snapshot);
        try (BufferedReader br = new BufferedReader(new FileReader(sourceFile))) {
            // there should be at least structure.getAtomCount() atoms in the PDB
            List<Vector3f> positions = new ArrayList<>(structure.getAtomCount());
            
            String pdbLine;
            while ((pdbLine = br.readLine()) != null) {
                // loading ATOMs and HETATMs from PDB
                if ((pdbLine.startsWith("ATOM") || pdbLine.startsWith("HETATM"))) {
                    positions.add(new Vector3f(
                            Float.parseFloat(pdbLine.substring(30, 38).trim()),
                            Float.parseFloat(pdbLine.substring(38, 46).trim()),
                            Float.parseFloat(pdbLine.substring(46, 54).trim())));
                }
            }

            return positions;
        } catch (IOException ex) {
            log.error("Failed to load atom positions from PDB " + sourceFile.getPath(), ex);
            throw ex;
        }
    }

    public void setSparsity(int sparsity) {
        sparsity = 1; //Math.min(sparsity, (int)Math.floor(getSnapshotCount() / BUFFER_SIZE));
        //sparsity = sparsity;
        //reset();
    }

    public int getSparsity() {
        return sparsity;
    }

    /*public Structure getStructure() {
        return structure;
    }

    public List<File> getSnapshots() {
        return snapshots;
    }*/

    @Override
    public void close() {
        buffering.kill();
    }
    
    private class Buffering implements Runnable {

        Lock lock = new ReentrantLock();
        // conditions release the lock when waiting
        Condition started = lock.newCondition();
        Condition stopped = lock.newCondition();
        
        int nextSnapshot;
        boolean alive = true;
        boolean run = true;
        
        Thread thread;
        
        void start(int snapshot) {
            nextSnapshot = snapshot;
            resume();
        }
        
        void resume() {
            lock.lock();
            try {
                run = true;
                started.signal();
            } finally {
                lock.unlock();
            }
        }
        
        void stop() {
            lock.lock();
            try {
                if (!run) {
                    return;
                }
                run = false;
                // wait for the buffering thread to stop
                boolean waited = false;
                boolean interrupted = false;
                while (!waited) {
                    try {
                        stopped.await();
                        waited = true;
                    } catch (InterruptedException ex) {
                        // caller might want to know it was interrupted
                        interrupted = true;
                    }
                }
                if (interrupted) {
                    Thread.currentThread().interrupt();
                }
            } finally {
                lock.unlock();
            }
        }
        
        void kill() {
            alive = false;
            if (thread != null) {
                thread.interrupt();
            }
        }
        
        @Override
        public void run() {
            thread = Thread.currentThread();
            while (alive) {
                try {
                    // stop buffering if needed
                    lock.lock();
                    try {
                        while (!run) { // maybe a little optimization when the thread is stopped right after it was started
                            stopped.signal();
                            started.await();
                        }
                    } finally {
                        lock.unlock();
                    }

                    // buffer next snapshot or stop when buffer is full or all snapshots are buffered
                    int snapshots = getSnapshotCount();
                    if (buffer.size() == BUFFER_SIZE || buffer.size() == snapshots) {
                        run = false;
                    } else if (buffer.containsKey(nextSnapshot)) {
                        // snapshot was already buffered
                        nextSnapshot = (nextSnapshot + 1) % snapshots;
                    } else {
                        try {
                            List<Vector3f> positions = readPositions(nextSnapshot);
                            buffer.put(nextSnapshot, positions);
                            nextSnapshot = (nextSnapshot + 1) % snapshots;
                        } catch (IOException ex) {
                            // unable to read positions
                            log.error(ex);
                        }
                    }
                } catch (InterruptedException ex) {
                    // we were interrupted, the thread might have been killed
                }
            }
        }
        
    }
    
    private static class Cache {
        
        Queue<Integer> queue = new LinkedList<>();
        Map<Integer, List<Vector3f>> snapshots = new HashMap<>(CACHE_SIZE);
        
        List<Vector3f> get(int snapshot) {
            if (queue.remove(snapshot)) {
                // refresh snapshot if present
                queue.add(snapshot);
            }
            return snapshots.get(snapshot);
        }
        
        void put(int snapshot, List<Vector3f> positions) {
            if (queue.size() == CACHE_SIZE) {
                int old = queue.remove();
                snapshots.remove(old);
            }
            queue.add(snapshot);
            snapshots.put(snapshot, positions);
        }

        void clear() {
            queue.clear();
            snapshots.clear();
        }
        
    }
    
}
