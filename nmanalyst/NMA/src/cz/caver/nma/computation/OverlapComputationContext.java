package cz.caver.nma.computation;

import com.caversoft.structure.primary.Atom;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import java.util.*;

/**
 * Pre-computed data structures for efficient overlap calculation. Built once
 * before entering the mode loop to avoid redundant computations.
 *
 * <p>
 * This class stores:</p>
 * <ul>
 * <li>Sphere list and count</li>
 * <li>Per-sphere atom indices and Cα flags (primitive arrays for
 * performance)</li>
 * <li>Pre-computed radial direction vectors (atom position - sphere center,
 * normalized)</li>
 * <li>Original atom positions for displacement calculation</li>
 * </ul>
 *
 * <p>
 * All arrays use primitive types to minimize object overhead and enable
 * cache-friendly memory access patterns.</p>
 */
public class OverlapComputationContext {

    /**
     * Whether this context contains only Cα atoms (Tier 1) or all atoms (Tier
     * 2/3).
     */
    private final boolean calphaOnly;

    // ==================== Sphere Data ====================
    /**
     * Ordered list of tunnel spheres.
     */
    private final List<Vector4f> spheres;

    /**
     * Number of spheres (cached for convenience).
     */
    private final int sphereCount;

    // ==================== Per-Sphere Atom Data ====================
    /**
     * Atom indices per sphere. sphereAtomGlobalIndices[sphereIdx][localAtomIdx]
     * → global index in {@link #allTunnelAtoms}
     */
    private final int[][] sphereAtomGlobalIndices;

    /**
     * Cα flag per atom per sphere. sphereAtomIsCAlpha[sphereIdx][localAtomIdx]
     * → true if the atom is an alpha carbon
     */
    private final boolean[][] sphereAtomIsCAlpha;

    /**
     * Number of atoms per sphere (cached for convenience).
     * sphereAtomCounts[sphereIdx] → number of atoms in that sphere's shell
     */
    private final int[] sphereAtomCounts;

    // ==================== Pre-computed Radial Directions ====================
    /**
     * Radial direction vectors per sphere (pre-normalized).
     * sphereRadialDirections[sphereIdx][localAtomIdx * 3 + component] →
     * direction component where component: 0=x, 1=y, 2=z
     *
     * <p>
     * These are unit vectors pointing from sphere center toward the atom's
     * original position.</p>
     */
    private final double[][] sphereRadialDirections;

    // ==================== Global Atom Data ====================
    /**
     * All unique atoms across all spheres that pass the filter (amino acid,
     * correct chain). Indexed by "global atom index" used throughout this
     * context.
     */
    private final List<Atom> allTunnelAtoms;

    /**
     * Reverse lookup: Atom → global index in {@link #allTunnelAtoms}.
     */
    private final Map<Atom, Integer> atomToGlobalIndex;

    /**
     * Original positions for all tunnel atoms (for non-Cα displacement
     * calculation). originalPositions[globalAtomIdx * 3 + component] → position
     * component
     */
    private final double[] originalPositions;

    // ==================== Snapshot Reference ====================
    /**
     * Snapshot ID used for position lookups.
     */
    private final int snapshotId;

    // ==================== Constructor ====================
    private OverlapComputationContext(Builder builder) {
        this.spheres = builder.spheres;
        this.sphereCount = builder.spheres.size();
        this.sphereAtomGlobalIndices = builder.sphereAtomGlobalIndices;
        this.sphereAtomIsCAlpha = builder.sphereAtomIsCAlpha;
        this.sphereAtomCounts = builder.sphereAtomCounts;
        this.sphereRadialDirections = builder.sphereRadialDirections;
        this.allTunnelAtoms = builder.allTunnelAtoms;
        this.atomToGlobalIndex = builder.atomToGlobalIndex;
        this.originalPositions = builder.originalPositions;
        this.snapshotId = builder.snapshotId;
        this.calphaOnly = builder.calphaOnly;
    }

    // ==================== Accessors ====================
    /**
     * Returns the total number of unique atoms in this context.
     */
    public int getAtomCount() {
        return allTunnelAtoms != null ? allTunnelAtoms.size() : 0;
    }

    public List<Vector4f> getSpheres() {
        return spheres;
    }

    public int getSphereCount() {
        return sphereCount;
    }

    public int[] getSphereAtomGlobalIndices(int sphereIdx) {
        return sphereAtomGlobalIndices[sphereIdx];
    }

    public boolean[] getSphereAtomIsCAlpha(int sphereIdx) {
        return sphereAtomIsCAlpha[sphereIdx];
    }

    public int getSphereAtomCount(int sphereIdx) {
        return sphereAtomCounts[sphereIdx];
    }

    public double[] getSphereRadialDirections(int sphereIdx) {
        return sphereRadialDirections[sphereIdx];
    }

    public List<Atom> getAllTunnelAtoms() {
        return allTunnelAtoms;
    }

    public Integer getAtomGlobalIndex(Atom atom) {
        return atomToGlobalIndex.get(atom);
    }

    public double[] getOriginalPositions() {
        return originalPositions;
    }

    public int getSnapshotId() {
        return snapshotId;
    }

    /**
     * Returns whether this context contains only Cα atoms.
     *
     * @return true for Tier 1 (Cα-only), false for Tier 2/3 (all atoms)
     */
    public boolean isCalphaOnly() {
        return calphaOnly;
    }

    /**
     * Gets the original position of an atom by global index.
     *
     * @param globalAtomIdx The global atom index
     * @return A new Vector3f with the original position
     */
    public Vector3f getOriginalPosition(int globalAtomIdx) {
        int base = globalAtomIdx * 3;
        return new Vector3f(
                (float) originalPositions[base],
                (float) originalPositions[base + 1],
                (float) originalPositions[base + 2]
        );
    }

    /**
     * Gets the radial direction for a specific sphere and local atom index.
     *
     * @param sphereIdx Sphere index
     * @param localAtomIdx Local atom index within the sphere
     * @return A new Vector3f with the pre-computed radial direction
     * (normalized)
     */
    public Vector3f getRadialDirection(int sphereIdx, int localAtomIdx) {
        double[] dirs = sphereRadialDirections[sphereIdx];
        int base = localAtomIdx * 3;
        return new Vector3f(
                (float) dirs[base],
                (float) dirs[base + 1],
                (float) dirs[base + 2]
        );
    }

    /**
     * Computes dot product of radial direction with a displacement vector.
     * Inlined for performance in hot loops.
     *
     * @param sphereIdx Sphere index
     * @param localAtomIdx Local atom index within the sphere
     * @param dx Displacement X component
     * @param dy Displacement Y component
     * @param dz Displacement Z component
     * @return Dot product (positive = expansion, negative = constriction)
     */
    public double dotRadialDirection(int sphereIdx, int localAtomIdx, double dx, double dy, double dz) {
        double[] dirs = sphereRadialDirections[sphereIdx];
        int base = localAtomIdx * 3;
        return dirs[base] * dx + dirs[base + 1] * dy + dirs[base + 2] * dz;
    }

    /**
     * Gets the Atom object for a global index.
     */
    public Atom getAtom(int globalAtomIdx) {
        return allTunnelAtoms.get(globalAtomIdx);
    }

    /**
     * Checks if the context is empty (no spheres or no atoms).
     */
    public boolean isEmpty() {
        return sphereCount == 0 || allTunnelAtoms.isEmpty();
    }

    // ==================== Builder ====================
    public static class Builder {

        private List<Vector4f> spheres;
        private int[][] sphereAtomGlobalIndices;
        private boolean[][] sphereAtomIsCAlpha;
        private int[] sphereAtomCounts;
        private double[][] sphereRadialDirections;
        private List<Atom> allTunnelAtoms;
        private Map<Atom, Integer> atomToGlobalIndex;
        private double[] originalPositions;
        private int snapshotId;
        private boolean calphaOnly = false;

        public Builder spheres(List<Vector4f> spheres) {
            this.spheres = spheres;
            return this;
        }

        public Builder sphereAtomGlobalIndices(int[][] indices) {
            this.sphereAtomGlobalIndices = indices;
            return this;
        }

        public Builder calphaOnly(boolean calphaOnly) {
            this.calphaOnly = calphaOnly;
            return this;
        }

        public Builder sphereAtomIsCAlpha(boolean[][] flags) {
            this.sphereAtomIsCAlpha = flags;
            return this;
        }

        public Builder sphereAtomCounts(int[] counts) {
            this.sphereAtomCounts = counts;
            return this;
        }

        public Builder sphereRadialDirections(double[][] directions) {
            this.sphereRadialDirections = directions;
            return this;
        }

        public Builder allTunnelAtoms(List<Atom> atoms) {
            this.allTunnelAtoms = atoms;
            return this;
        }

        public Builder atomToGlobalIndex(Map<Atom, Integer> map) {
            this.atomToGlobalIndex = map;
            return this;
        }

        public Builder originalPositions(double[] positions) {
            this.originalPositions = positions;
            return this;
        }

        public Builder snapshotId(int id) {
            this.snapshotId = id;
            return this;
        }

        public OverlapComputationContext build() {
            Objects.requireNonNull(spheres, "Spheres list is required");
            Objects.requireNonNull(allTunnelAtoms, "Tunnel atoms list is required");
            return new OverlapComputationContext(this);
        }
    }
    
    /**
     * Returns the number of spheres that contain at least one atom.
     * Used for calculating sphere coverage ratio.
     *
     * @return Count of spheres with atomCount > 0
     */
    public int getSpheresWithAtoms() {
        int count = 0;
        for (int i = 0; i < sphereCount; i++) {
            if (sphereAtomCounts[i] > 0) {
                count++;
            }
        }
        return count;
    }
}
