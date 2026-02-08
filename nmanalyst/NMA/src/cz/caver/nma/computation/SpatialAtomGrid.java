package cz.caver.nma.computation;

import com.caversoft.log.Log;
import com.caversoft.structure.primary.Atom;

import javax.vecmath.Vector3f;
import java.util.*;

/**
 * A spatial hash grid for efficient proximity queries on atoms.
 *
 * <p>This data structure divides 3D space into a uniform grid of cubic cells.
 * Each atom is assigned to exactly one cell based on its position. Proximity
 * queries (e.g., "find all atoms within distance D of point P") only need to
 * examine atoms in nearby cells, reducing complexity from O(N) to O(k) where
 * k is the number of atoms in the relevant cells.</p>
 *
 * <p>The grid uses a hash map with encoded cell coordinates as keys, so it
 * efficiently handles sparse distributions without allocating empty cells.</p>
 *
 * <h3>Usage:</h3>
 * <pre>{@code
 * SpatialAtomGrid grid = new SpatialAtomGrid(3.0); // 3Å cell size
 * grid.addAtom(atom, atom.getPosition(snapshotId));
 * // ... add more atoms ...
 * grid.freeze(); // Optional: optimize for queries
 *
 * List<Atom> nearby = grid.findAtomsInSphericalShell(center, innerRadius, outerRadius);
 * }</pre>
 *
 * <p>Thread safety: This class is NOT thread-safe. Build the grid from a single
 * thread, then query from multiple threads only after calling {@link #freeze()}.</p>
 */
public class SpatialAtomGrid {

    private static final Log LOG = new Log(SpatialAtomGrid.class);

    // ==================== Configuration ====================

    /** Cell size in Ångströms. */
    private final double cellSize;

    /** Inverse of cell size (for faster division). */
    private final double invCellSize;

    // ==================== Grid Data ====================

    /**
     * The spatial hash map: cell key → list of atoms in that cell.
     * Cell key is computed by {@link #cellKey(int, int, int)}.
     */
    private final Map<Long, List<Atom>> cells;

    /**
     * Position cache: atom → position used when adding to grid.
     * Stored to avoid re-fetching positions during queries.
     */
    private final Map<Atom, float[]> atomPositions;

    /** Whether the grid has been frozen (optimized for queries). */
    private boolean frozen = false;

    /** Statistics: total atoms added. */
    private int atomCount = 0;

    /** Statistics: number of non-empty cells. */
    private int cellCount = 0;

    // ==================== Constructor ====================

    /**
     * Creates a new spatial hash grid with the specified cell size.
     *
     * @param cellSize The size of each cubic cell in Ångströms.
     *                 Typically 3-5Å for atomic proximity queries.
     */
    public SpatialAtomGrid(double cellSize) {
        if (cellSize <= 0) {
            throw new IllegalArgumentException("Cell size must be positive: " + cellSize);
        }
        this.cellSize = cellSize;
        this.invCellSize = 1.0 / cellSize;
        this.cells = new HashMap<>();
        this.atomPositions = new HashMap<>();
    }

    // ==================== Building the Grid ====================

    /**
     * Adds an atom to the grid at the specified position.
     *
     * @param atom     The atom to add
     * @param position The atom's position (will be cached internally)
     */
    public void addAtom(Atom atom, Vector3f position) {
        if (frozen) {
            throw new IllegalStateException("Cannot add atoms to a frozen grid");
        }
        if (atom == null || position == null) {
            return;
        }

        // Cache the position
        atomPositions.put(atom, new float[]{position.x, position.y, position.z});

        // Compute cell indices
        int cx = cellIndex(position.x);
        int cy = cellIndex(position.y);
        int cz = cellIndex(position.z);

        // Add to cell
        long key = cellKey(cx, cy, cz);
        List<Atom> cellAtoms = cells.computeIfAbsent(key, k -> new ArrayList<>());
        cellAtoms.add(atom);

        atomCount++;
    }

    /**
     * Adds multiple atoms to the grid.
     *
     * @param atoms      Collection of atoms to add
     * @param snapshotId Snapshot ID for position lookup
     */
    public void addAtoms(Collection<Atom> atoms, int snapshotId) {
        for (Atom atom : atoms) {
            addAtom(atom, atom.getPosition(snapshotId));
        }
    }

    /**
     * Freezes the grid, optimizing internal structures for queries.
     * After calling this method, no more atoms can be added.
     */
    public void freeze() {
        if (frozen) {
            return;
        }

        // Convert ArrayLists to trimmed arrays for memory efficiency
        // (In Java 8, ArrayList.trimToSize() is the best we can do without replacing the lists)
        for (List<Atom> cellAtoms : cells.values()) {
            if (cellAtoms instanceof ArrayList) {
                ((ArrayList<Atom>) cellAtoms).trimToSize();
            }
        }

        cellCount = cells.size();
        frozen = true;

        LOG.debug("SpatialAtomGrid frozen: " + atomCount + " atoms in " + cellCount + " cells");
    }

    // ==================== Queries ====================

    /**
     * Finds all atoms within a spherical shell around a center point.
     *
     * <p>Returns atoms where: {@code innerRadius < distance(atom, center) <= outerRadius}</p>
     *
     * @param center      The center point of the shell
     * @param innerRadius The inner radius (exclusive) — atoms closer than this are excluded
     * @param outerRadius The outer radius (inclusive) — atoms farther than this are excluded
     * @return List of atoms within the spherical shell (may be empty, never null)
     */
    public List<Atom> findAtomsInSphericalShell(Vector3f center, double innerRadius, double outerRadius) {
        if (outerRadius <= 0 || outerRadius <= innerRadius) {
            return Collections.emptyList();
        }

        List<Atom> result = new ArrayList<>();

        // Compute the range of cells that could contain atoms within outerRadius
        int minCx = cellIndex(center.x - (float) outerRadius);
        int maxCx = cellIndex(center.x + (float) outerRadius);
        int minCy = cellIndex(center.y - (float) outerRadius);
        int maxCy = cellIndex(center.y + (float) outerRadius);
        int minCz = cellIndex(center.z - (float) outerRadius);
        int maxCz = cellIndex(center.z + (float) outerRadius);

        double innerRadiusSq = innerRadius * innerRadius;
        double outerRadiusSq = outerRadius * outerRadius;

        // Iterate over candidate cells
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cy = minCy; cy <= maxCy; cy++) {
                for (int cz = minCz; cz <= maxCz; cz++) {
                    long key = cellKey(cx, cy, cz);
                    List<Atom> cellAtoms = cells.get(key);
                    if (cellAtoms == null || cellAtoms.isEmpty()) {
                        continue;
                    }

                    // Check each atom in this cell
                    for (Atom atom : cellAtoms) {
                        float[] pos = atomPositions.get(atom);
                        if (pos == null) {
                            continue;
                        }

                        double dx = pos[0] - center.x;
                        double dy = pos[1] - center.y;
                        double dz = pos[2] - center.z;
                        double distSq = dx * dx + dy * dy + dz * dz;

                        // Check: innerRadius < distance <= outerRadius
                        if (distSq > innerRadiusSq && distSq <= outerRadiusSq) {
                            result.add(atom);
                        }
                    }
                }
            }
        }

        return result;
    }

    /**
     * Finds all atoms within a given distance of a center point.
     *
     * @param center    The center point
     * @param maxRadius The maximum distance (inclusive)
     * @return List of atoms within the radius
     */
    public List<Atom> findAtomsWithinRadius(Vector3f center, double maxRadius) {
        return findAtomsInSphericalShell(center, 0.0, maxRadius);
    }

    /**
     * Gets the cached position for an atom.
     *
     * @param atom The atom
     * @return The position as [x, y, z], or null if not in the grid
     */
    public float[] getAtomPosition(Atom atom) {
        return atomPositions.get(atom);
    }

    /**
     * Checks if an atom is in the grid.
     */
    public boolean contains(Atom atom) {
        return atomPositions.containsKey(atom);
    }

    // ==================== Cell Indexing ====================

    /**
     * Computes the cell index for a coordinate.
     */
    private int cellIndex(double coord) {
        return (int) Math.floor(coord * invCellSize);
    }

    /**
     * Computes a unique key for a cell given its 3D indices.
     *
     * <p>Uses bit packing: 21 bits per dimension allows coordinates
     * from -1,048,576 to +1,048,575 cells, which at 3Å cell size
     * covers structures up to ~6 million Å (~600 μm) in each dimension.</p>
     */
    private long cellKey(int cx, int cy, int cz) {
        // Offset to handle negative indices (shift by 2^20)
        long lx = (long) cx + 0x100000L;
        long ly = (long) cy + 0x100000L;
        long lz = (long) cz + 0x100000L;

        return (lx << 42) | (ly << 21) | lz;
    }

    // ==================== Statistics ====================

    /**
     * Returns the number of atoms in the grid.
     */
    public int getAtomCount() {
        return atomCount;
    }

    /**
     * Returns the number of non-empty cells.
     */
    public int getCellCount() {
        return frozen ? cellCount : cells.size();
    }

    /**
     * Returns the cell size in Ångströms.
     */
    public double getCellSize() {
        return cellSize;
    }

    /**
     * Returns whether the grid has been frozen.
     */
    public boolean isFrozen() {
        return frozen;
    }

    /**
     * Returns statistics about the grid.
     */
    public String getStatistics() {
        int maxAtomsPerCell = 0;
        int totalAtoms = 0;
        for (List<Atom> cellAtoms : cells.values()) {
            int size = cellAtoms.size();
            totalAtoms += size;
            maxAtomsPerCell = Math.max(maxAtomsPerCell, size);
        }
        double avgAtomsPerCell = cells.isEmpty() ? 0 : (double) totalAtoms / cells.size();

        return String.format("SpatialAtomGrid[cellSize=%.1fÅ, atoms=%d, cells=%d, avgPerCell=%.1f, maxPerCell=%d]",
                cellSize, atomCount, cells.size(), avgAtomsPerCell, maxAtomsPerCell);
    }
}