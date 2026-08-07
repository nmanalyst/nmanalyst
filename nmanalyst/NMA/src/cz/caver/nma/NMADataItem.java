package cz.caver.nma;

import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.gui.functions.Functions;
import cz.caver.nma.model.ModeExploration;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.properties.NMAPropertyID;
import cz.caver.nma.util.SphereMatchingUtility;
import cz.caver.visualization.dataitem.DefaultDataItem_OLD;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.PropertyController_OLD;
import cz.caver.visualization.properties.PropertyValue_OLD;
import cz.caver.visualization.properties.CategoricalProperty_OLD;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;
import cz.visitlab.visualization.properties.IPropertyID;
import java.util.AbstractMap.SimpleEntry;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.vecmath.Vector4f;
import org.openide.util.Lookup;

/**
 *
 * @author pierreb
 */
public class NMADataItem extends DefaultDataItem_OLD implements INMADataItem {

    protected double rmsd;
    protected HashMap<Tunnel, Double> rmsdSel;
    protected NMA mode;
    protected NMACombination modeCombination;
    protected double amplitude;
    protected Vector4f sphere;
    protected HashMap<Tunnel, Double> bottleR;
    protected HashMap<Tunnel, Double> tunnelR;
    protected HashMap<Vector4f, Double> sphereR = new HashMap<>();
    protected HashMap<Vector4f, Double> sphereO = new HashMap<>();
    protected HashMap<Vector4f, Double> sphereD = new HashMap<>();
    protected HashMap<Vector4f, Double> sphereF = new HashMap<>();

    private final Map<String, Double> sphereOStringMap = new HashMap<>();
    private final Map<String, Double> sphereRStringMap = new HashMap<>();
    private final Map<String, Double> sphereDStringMap = new HashMap<>();
    private final Map<String, Double> sphereFStringMap = new HashMap<>();

    /**
     * Direct property values for backup access when HashMap lookups fail
     */
    private double directOverlap = 0.0;
    private double directRadius = 0.0;
    private double directRadiusChange = 0.0;
    private double directFluctuation = 0.0;

    /**
     * The SPHERE OVERLAP variant that keeps rigid wall motion, stored alongside
     * the deformation variant above so that the display toggle never recomputes.
     * A single scalar suffices: sphereO and sphereOStringMap are single-entry per
     * item by construction (every call site keys them with this item's own
     * sphere), so the direct field is the tier that always resolves.
     *
     * hasOverlapTotal is false when the total was never computed, which happens
     * for the legacy flag compute path and for cells restored from a workspace.
     * Unlike directOverlap, a zero here is a real value, not a "missing" marker.
     */
    private double directOverlapTotal = 0.0;
    private boolean hasOverlapTotal = false;

    private static final Log LOG = new Log(NMADataItem.class);

    private final NMAController nmaController;

    public NMADataItem(double rmsd, HashMap<Tunnel, Double> rmsdSel, double amplitude, Vector4f sphere, HashMap<Tunnel, Double> br, HashMap<Tunnel, Double> tr, IPropertyID... propertyIDs) {
        super(NMAPropertyID.MODE, NMAPropertyID.PHASE, NMAPropertyID.AMPLITUDE, NMAPropertyID.SPHERE_ID, NMAPropertyID.SPHERE_OVERLAP,
                NMAPropertyID.SPHERE_RADIUS, NMAPropertyID.SPHERE_RADIUS_CHANGE, NMAPropertyID.SPHERE_FLUCTUATION, NMAPropertyID.NMA_RANK);
        this.rmsd = rmsd;
        this.rmsdSel = rmsdSel;
        this.amplitude = amplitude;
        this.bottleR = br;
        this.tunnelR = tr;
        this.sphere = sphere;

        nmaController = Lookup.getDefault().lookup(NMAController.class);
    }

    public double getRmsd() {
        return rmsd;
    }

    public HashMap<Tunnel, Double> getRMSDSel() {
        return rmsdSel;
    }

    public NMA getMode() {
        return mode;
    }

    public NMACombination getModeCombination() {
        if (modeCombination != null) {
            return modeCombination;
        } else {
            return null;
        }
    }

    public double getAmplitude() {
        return amplitude;
    }

    public Vector4f getSphere() {
        return sphere;
    }

    /**
     * Gets the sphere ID for a specific tunnel, bypassing the active tunnel
     * check. This is used during recalculation when ModeExploration has been
     * temporarily updated to a different tunnel than the active one.
     *
     * @param structure The structure
     * @param tunnel The tunnel to use for sphere matching (not the active
     * tunnel)
     * @return The sphere index, or -1 if not found
     */
    public double getSphereIdForTunnel(Structure structure, Tunnel tunnel) {
        if (structure == null || tunnel == null || sphere == null) {
            return -1d;
        }

        // Get the tunnel snapshot to use for sphere matching
        int currentInitialSnap = nmaController.getActiveInitialTunnelSnapshotIdByTunnel(tunnel);
        TunnelSnapshot tunnelSnapshot = tunnel.getTunnelSnapshotById(currentInitialSnap);

        // Try primary lookup in tunnel snapshot
        if (tunnelSnapshot != null) {
            List<Vector4f> spheres = tunnelSnapshot.getSpheres();
            int sphereIndex = SphereMatchingUtility.findSphereIndex(tunnel, sphere, spheres);
            if (sphereIndex >= 0) {
                return (double) sphereIndex;
            }
            LOG.debug("No matching sphere found in tunnel snapshot for sphere: " + sphere);
        }

        // Also try ModeExploration's snapshot as fallback
        boolean isDataItemFromCombine = this.getModeCombination() != null;
        Optional<ModeExploration> modeExpl = nmaController.getLatestModeExploration(structure, isDataItemFromCombine);

        if (modeExpl.isPresent() && modeExpl.get().getCurrentInitialTunnelSnapshot() != null) {
            TunnelSnapshot modeTrajectorySnapshot = modeExpl.get().getCurrentInitialTunnelSnapshot();
            List<Vector4f> spheres = modeTrajectorySnapshot.getSpheres();
            int sphereIndex = SphereMatchingUtility.findSphereIndex(tunnel, sphere, spheres);
            if (sphereIndex >= 0) {
                return (double) sphereIndex;
            }
        }

        LOG.debug("Could not find matching sphere for tunnel: " + tunnel.getName() + ", sphere: " + sphere);
        return -1d;
    }

    public double getSphereId(Structure structure) {
        // === DIAGNOSTIC: Track who is calling the dynamic version ===
        /* LOG.warn("DIAGNOSTIC: getSphereId(Structure) called! Cached sphereId=" + this.sphereId
        + ", sphere=" + sphere + ", caller=" + Thread.currentThread().getStackTrace()[2]);*/

        if (structure == null) {
            return -1d;  // Changed from 0d to distinguish from valid sphere ID 0
        }

        Tunnel activeTunnel = nmaController.getActiveTunnelByStruct(structure);
        if (activeTunnel == null) {
            return -1d;
        }

        int currentInitialSnap = nmaController.getActiveInitialTunnelSnapshotIdByTunnel(activeTunnel);
        TunnelSnapshot activeTunnelSnap = activeTunnel.getTunnelSnapshotById(currentInitialSnap);

        // Getting the latest ModeExploration by structure
        boolean isDataItemFromCombine = this.getModeCombination() != null;
        Optional<ModeExploration> latestModeExpl = nmaController.getLatestModeExploration(structure, isDataItemFromCombine);

        if (!latestModeExpl.isPresent()) {
            return -1d;
        }

        Tunnel latestTunnel = latestModeExpl.get().getTunnel();
        TunnelSnapshot modeTrajectoryMiddleTunnelSnap = latestModeExpl.get().getCurrentInitialTunnelSnapshot();

        // === CRITICAL: Check for tunnel mismatch before attempting sphere matching ===
        // This can happen during workspace loading when active tunnel changes
        // after dataset was computed for a different tunnel
        if (latestTunnel != null && activeTunnel != null
                && latestTunnel.getInternalId() != activeTunnel.getInternalId()) {
            LOG.debug("Tunnel mismatch in getSphereId: ModeExploration tunnel="
                    + latestTunnel.getName() + " (ID:" + latestTunnel.getInternalId()
                    + "), active tunnel=" + activeTunnel.getName()
                    + " (ID:" + activeTunnel.getInternalId() + "). Sphere: " + sphere);
            // Return invalid ID - rendering will handle this gracefully
            return -1d;
        }

        // Try primary lookup in active tunnel snapshot
        int sphereIndex = -1;
        if (activeTunnelSnap != null) {
            List<Vector4f> spheres = activeTunnelSnap.getSpheres();
            sphereIndex = SphereMatchingUtility.findSphereIndex(latestTunnel, sphere, spheres);
            if (sphereIndex >= 0) {
                return (double) sphereIndex;
            }
            // Log at debug level only - this is expected during transitions
            LOG.debug("No matching sphere found in active tunnel snapshot for sphere: " + sphere);
        }

        // Fallback to mode trajectory snapshot
        if (latestTunnel != null && modeTrajectoryMiddleTunnelSnap != null) {
            List<Vector4f> spheres = modeTrajectoryMiddleTunnelSnap.getSpheres();
            sphereIndex = SphereMatchingUtility.findSphereIndex(latestTunnel, sphere, spheres);
            if (sphereIndex >= 0) {
                return (double) sphereIndex;
            }
            LOG.debug("No matching sphere found in mode trajectory snapshot for sphere: " + sphere);
        }

        // === CHANGED: Return safe default instead of throwing exception ===
        // This prevents rendering crashes when sphere matching fails due to
        // tunnel transitions or stale data during async operations
        LOG.debug("Could not find matching sphere in any tunnel snapshot for sphere: "
                + sphere + " - returning invalid sphere ID (-1)");
        return -1d;
    }

    public double getDirectOverlap() {
        return directOverlap;
    }

    public double getDirectRadius() {
        return directRadius;
    }

    public double getDirectRadiusChange() {
        return directRadiusChange;
    }

    public double getDirectFluctuation() {
        return directFluctuation;
    }

    public void setDirectOverlap(double directOverlap) {
        this.directOverlap = directOverlap;
    }

    public void setDirectRadius(double directRadius) {
        this.directRadius = directRadius;
    }

    public void setDirectRadiusChange(double directRadiusChange) {
        this.directRadiusChange = directRadiusChange;
    }

    public void setDirectFluctuation(double directFluctuation) {
        this.directFluctuation = directFluctuation;
    }

    public Map<String, Double> getSphereOStringMap() {
        return sphereOStringMap;
    }

    public Map<String, Double> getSphereRStringMap() {
        return sphereRStringMap;
    }

    public Map<String, Double> getSphereDStringMap() {
        return sphereDStringMap;
    }

    public Map<String, Double> getSphereFStringMap() {
        return sphereFStringMap;
    }

    /**
     * Converts a Vector4f to a consistent string key This is more reliable than
     * Vector4f as map keys
     */
    public String vectorToStringKey(Vector4f vec) {
        if (vec == null) {
            return "";
        }
        // Format with fixed precision to avoid floating point comparison issues
        return String.format("%.3f,%.3f,%.3f,%.3f", vec.x, vec.y, vec.z, vec.w);
    }

    private int sphereId = -1;

    /**
     * The internal id of the tunnel this item's {@link #sphereId} is an index into,
     * or -1 when unknown.
     * <p>
     * WHY THE ITEM RECORDS THIS. SPHERE_ID is the matrix ROW KEY, read twice per
     * item when a lookup table is built and twice per item on every draw. Resolving
     * it dynamically costs four controller lookups plus a linear scan of the
     * tunnel's spheres: measured at 23 seconds for 11,840 items, and it is why
     * 896-cell draws took 6-7 seconds while an 11,840-cell draw took 930 ms once
     * the values were cached.
     * <p>
     * Caching the index alone is NOT safe, and this field is what makes it safe.
     * Without it the reader has only {@code sphereId >= 0} and must consult current
     * state to guess whether that index still means anything — reconstruction, and
     * the reason the answer could be wrong in four ways: a tunnel mismatch, a
     * duplicate sphere resolving to the first occurrence, the dynamic-structure
     * fallback assigning indices by call order, and snapshot drift between compute
     * and read. Recording the tunnel at the moment the index is known replaces the
     * guess with a check.
     * <p>
     * This is the same correction already made for the conformer provenance line,
     * the achieved conformer sweep and the displayed chart key: record the fact
     * when it is known, do not rebuild it afterwards.
     */
    private int computedForTunnelInternalId = -1;

    /**
     * Records the sphere index AND the tunnel it indexes into, together.
     * <p>
     * There is deliberately no single-argument setter. One would have to fill the
     * tunnel id by consulting current state, which is precisely the inference this
     * field exists to remove — it would reappear at a different call site. Every
     * caller knows its tunnel: the compute loop has it from the ModeExploration,
     * {@code recalculateSphereIds} recalculated against one, and the two chart
     * loaders are loading a chart for one.
     *
     * @param sphereId the index of this item's sphere within the tunnel's snapshot
     * @param tunnelInternalId the internal id of that tunnel
     */
    public void setComputedSphereIdentity(int sphereId, int tunnelInternalId) {
        this.sphereId = sphereId;
        this.computedForTunnelInternalId = tunnelInternalId;
    }

    public int getSphereId() {
        return sphereId;
    }

    /** @return the tunnel this item's sphere index belongs to, or -1 if unknown. */
    public int getComputedForTunnelInternalId() {
        return computedForTunnelInternalId;
    }

    /**
     * Whether a cached sphere index may be trusted, or resolution must run.
     * <p>
     * Static and pure so the whole fast-path decision is testable without a
     * controller, a property registry or the platform. Asserting this predicate is
     * therefore equivalent to asserting the slow path was not taken.
     *
     * @param sphereId the recorded index, or -1 if none
     * @param computedForTunnelId the tunnel that index belongs to, or -1 if unknown
     * @param currentTunnelId the tunnel being displayed now, or -1 if unknown
     * @return true when the cached index is provably about the current tunnel
     */
    public static boolean canUseCachedSphereId(int sphereId, int computedForTunnelId,
            int currentTunnelId) {
        return sphereId >= 0
                && computedForTunnelId >= 0
                && currentTunnelId >= 0
                && computedForTunnelId == currentTunnelId;
    }

    /**
     * Why a sphere-id resolution ended as it did.
     * <p>
     * Splits what {@code -1} used to conflate. A caller seeing -1 could not tell a
     * tunnel mismatch from a sphere that was simply not found, from a missing
     * context, and the numeric return still cannot — so -1 remains the value for
     * every failure and this reports the reason alongside it.
     */
    /**
     * The internal id of the tunnel currently active for a structure, or -1 when
     * there is none. Cheap: one controller map lookup, no sphere scanning.
     */
    private int currentActiveTunnelInternalId(Structure structure) {
        if (structure == null || nmaController == null) {
            return -1;
        }
        Tunnel activeTunnel = nmaController.getActiveTunnelByStruct(structure);
        return (activeTunnel == null) ? -1 : activeTunnel.getInternalId();
    }

    /**
     * The last tunnel-mismatch pair reported, so the WARN fires ONCE PER BATCH
     * rather than once per item.
     * <p>
     * A dataset is per tunnel, so when this condition holds it holds for EVERY item
     * in it. At 11,840 items a per-item line would emit 11,840 warnings and bury
     * the one thing worth reading. Keying the suppression on the (computed-for,
     * current) pair means a genuinely different mismatch still reports, while a
     * batch of identical ones reports once. Static because the flood is across
     * items, not within one.
     */
    private static volatile String lastReportedTunnelMismatch = null;

    /**
     * Reports a cached index that belongs to a different tunnel, at WARN, once per
     * distinct mismatch. Names both tunnels, since that pair is the diagnosis.
     */
    private static void reportTunnelMismatchOnce(int computedForTunnelId, int currentTunnelId) {
        String pair = computedForTunnelId + "->" + currentTunnelId;
        if (pair.equals(lastReportedTunnelMismatch)) {
            return;
        }
        lastReportedTunnelMismatch = pair;
        LOG.warn("SPHERE_ID cache refused: these items were computed for tunnel internalId "
                + computedForTunnelId + " but tunnel internalId " + currentTunnelId
                + " is active now, so the cached sphere indices are about a different"
                + " sphere list and are not used. Resolution runs instead, and where it"
                + " fails the cells resolve to -1. A dataset is per tunnel, so this"
                + " applies to every item in it: expect the chart to collapse rather"
                + " than to show stale-but-plausible cells. Logged once per distinct"
                + " tunnel pair, not per item.");
    }

    // =====================================================================
    // DIAGNOSTIC ONLY -- STRIPPABLE.
    //
    // Counts how the SPHERE_ID branch resolved across a whole lookup-table build,
    // so one log line says which path was taken and why. It exists because a
    // refusal of the cached index is currently SILENT: the mismatch WARN needs all
    // three values non-negative, so a -1 anywhere produces a fallthrough with no
    // trace, and two independent causes look identical from outside.
    //
    // Static because the question is about a batch, not an item. Remove this block,
    // countOutcome, recordDiagnosticTriple and logAndResetSphereIdOutcomes together
    // once the question is answered.
    // =====================================================================
    private static final java.util.Map<SphereIdOutcome, java.util.concurrent.atomic.AtomicInteger>
            SPHERE_ID_OUTCOMES = new java.util.concurrent.ConcurrentHashMap<>();

    private static volatile String firstDiagnosticTriple = null;

    private static void countOutcome(SphereIdOutcome outcome) {
        SPHERE_ID_OUTCOMES.computeIfAbsent(outcome,
                k -> new java.util.concurrent.atomic.AtomicInteger()).incrementAndGet();
    }

    private static void recordDiagnosticTriple(int sphereId, int computedForTunnelId, int currentTunnelId) {
        if (firstDiagnosticTriple == null) {
            firstDiagnosticTriple = "sphereId=" + sphereId
                    + " computedForTunnelInternalId=" + computedForTunnelId
                    + " currentTunnelInternalId=" + currentTunnelId;
        }
    }

    /**
     * Logs the outcome distribution for the batch just finished and resets it.
     * RESOLVED_ACTIVE_SNAPSHOT here means "resolution succeeded", without
     * distinguishing which snapshot matched -- enough to answer which BRANCH ran.
     *
     * @param context where the batch came from, for the log line
     */
    public static void logAndResetSphereIdOutcomes(String context) {
        int total = 0;
        StringBuilder counts = new StringBuilder();
        for (SphereIdOutcome outcome : SphereIdOutcome.values()) {
            java.util.concurrent.atomic.AtomicInteger n = SPHERE_ID_OUTCOMES.get(outcome);
            int value = (n == null) ? 0 : n.get();
            total += value;
            counts.append(' ').append(outcome).append('=').append(value);
        }
        if (total == 0) {
            return;
        }
        LOG.info("[SPHERE_ID_OUTCOMES] " + context + ", " + total + " reads:" + counts
                + " | first read: " + (firstDiagnosticTriple == null ? "none" : firstDiagnosticTriple));
        SPHERE_ID_OUTCOMES.clear();
        firstDiagnosticTriple = null;
    }

    public enum SphereIdOutcome {
        /** Served from the cache; the tunnel was proven to match. */
        CACHED,
        /** Matched within the active tunnel's snapshot. */
        RESOLVED_ACTIVE_SNAPSHOT,
        /** Matched within the mode trajectory's snapshot. */
        RESOLVED_TRAJECTORY_SNAPSHOT,
        /** No structure, no active tunnel, or no mode exploration to resolve against. */
        NO_CONTEXT,
        /** The item belongs to a different tunnel than the one now active. */
        TUNNEL_MISMATCH,
        /** Context was fine; the sphere matched nothing in any snapshot. */
        NOT_FOUND
    }

    /**
     * Enhanced setter that stores in both Vector4f map and string map
     */
    public void setSphereO(SimpleEntry<Vector4f, Double> entry) {
        if (entry != null && entry.getKey() != null && entry.getValue() != null) {
            Vector4f key = entry.getKey();
            Double value = entry.getValue();

            // Store in both maps
            this.sphereO.put(key, value);
            this.sphereOStringMap.put(vectorToStringKey(key), value);

            // Also store in direct field
            this.directOverlap = value;
        }
    }

    /**
     * Similarly update other setters for R, D, and F maps
     */
    public void setSphereR(SimpleEntry<Vector4f, Double> entry) {
        if (entry != null && entry.getKey() != null && entry.getValue() != null) {
            Vector4f key = entry.getKey();
            Double value = entry.getValue();

            this.sphereR.put(key, value);
            this.sphereRStringMap.put(vectorToStringKey(key), value);

            this.directRadius = value;
        }
    }

    public void setSphereD(SimpleEntry<Vector4f, Double> entry) {
        if (entry != null && entry.getKey() != null && entry.getValue() != null) {
            Vector4f key = entry.getKey();
            Double value = entry.getValue();

            this.sphereD.put(key, value);
            this.sphereDStringMap.put(vectorToStringKey(key), value);

            this.directRadiusChange = value;
        }
    }

    public void setSphereF(SimpleEntry<Vector4f, Double> entry) {
        if (entry != null && entry.getKey() != null && entry.getValue() != null) {
            Vector4f key = entry.getKey();
            Double value = entry.getValue();

            this.sphereF.put(key, value);
            this.sphereFStringMap.put(vectorToStringKey(key), value);

            this.directFluctuation = value;
        }
    }

    /**
     * Enhanced getter that tries string map first, then Vector4f map, then
     * direct field
     */
    @Override
    public double getSphereOverlap() {
        //if (nmaController.getActiveTunnelByStruct(nmaController.getSelectedStructure()) != null) {
        // Try string-based lookup first (most reliable)
        String key = vectorToStringKey(this.sphere);
        Double stringValue = sphereOStringMap.get(key);
        if (stringValue != null && stringValue != 0.0) {
            return stringValue;
        }

        // Try coordinate-based lookup as fallback
        Double coordValue = findByCoordinates(sphereO, this.sphere);
        if (coordValue != null && coordValue != 0.0) {
            return coordValue;
        }

        // Last resort - direct field
        if (directOverlap != 0.0) {
            return directOverlap;
        }
        //}
        return 0d;
    }

    /**
     * Stores the SPHERE OVERLAP variant that keeps rigid wall motion, and marks
     * it available. Called once per cell from the compute passes, next to
     * setSphereO.
     *
     * @param value the total variant for this item's sphere
     */
    public void setSphereOTotal(double value) {
        this.directOverlapTotal = value;
        this.hasOverlapTotal = true;
    }

    /**
     * @return the SPHERE OVERLAP variant that keeps rigid wall motion.
     * Meaningful only when {@link #hasOverlapTotal()} is true.
     */
    public double getSphereOverlapTotal() {
        return directOverlapTotal;
    }

    /**
     * @return whether the total variant was computed for this cell. False for
     * cells restored from a workspace and for the legacy flag compute path.
     */
    public boolean hasOverlapTotal() {
        return hasOverlapTotal;
    }

    /**
     * The SPHERE OVERLAP value the chart displays, honoring the shared toggle.
     * The selection rule itself lives in {@link SphereOverlapPair#selectVariant}.
     *
     * This is the single dispatch point: both getPropertyValue switches delegate
     * here. {@link #getSphereOverlap()} deliberately does NOT consult the toggle,
     * because it is what the binary chart export and the repair passes read, and
     * they must always see the canonical deformation value.
     *
     * @return the deformation or the total variant, per the shared flag
     */
    public double getSphereOverlapDisplayed() {
        boolean includeRigid = (nmaController != null)
                && nmaController.isOverlapIncludeRigidWallMotion();
        return SphereOverlapPair.selectVariant(includeRigid, hasOverlapTotal,
                directOverlapTotal, getSphereOverlap());
    }

    /**
     * Similarly enhance other getters
     */
    @Override
    public double getSphereRadius() {
        //if (nmaController.getActiveTunnelByStruct(nmaController.getSelectedStructure()) != null) {
        String key = vectorToStringKey(this.sphere);
        Double stringValue = sphereRStringMap.get(key);
        if (stringValue != null && stringValue != 0.0) {
            return stringValue;
        }

        Double coordValue = findByCoordinates(sphereR, this.sphere);
        if (coordValue != null && coordValue != 0.0) {
            return coordValue;
        }

        if (directRadius != 0.0) {
            return directRadius;
        }
        //}
        return 0d;
    }

    @Override
    public double getSphereRadiusChange() {
        String key = vectorToStringKey(this.sphere);
        Double stringValue = sphereDStringMap.get(key);
        if (stringValue != null) {
            // LOG_NMA.debug("getSphereRadiusChange (item: " + getDataItemID() + ", sphereKey: " + key + ") -> from stringMap: " + stringValue);
            return stringValue;
        }

        Double coordValue = findByCoordinates(sphereD, this.sphere);
        if (coordValue != null) {
            // LOG_NMA.debug("getSphereRadiusChange (item: " + getDataItemID() + ", sphere: " + sphere + ") -> from coordMap: " + coordValue);
            return coordValue;
        }
        // LOG_NMA.debug("getSphereRadiusChange (item: " + getDataItemID() + ") -> from directField: " + directRadiusChange);
        return directRadiusChange;
    }

    @Override
    public double getSphereFluctuation() {
        //if (nmaController.getActiveTunnelByStruct(nmaController.getSelectedStructure()) != null) {
        String key = vectorToStringKey(this.sphere);
        Double stringValue = sphereFStringMap.get(key);
        if (stringValue != null && stringValue != 0.0) {
            return stringValue;
        }

        Double coordValue = findByCoordinates(sphereF, this.sphere);
        if (coordValue != null && coordValue != 0.0) {
            return coordValue;
        }

        if (directFluctuation != 0.0) {
            return directFluctuation;
        }
        //}
        return 0d;
    }

    /**
     * Enhanced helper method to find values in Vector4f-keyed maps by
     * coordinate comparison This resolves issues with Vector4f objects not
     * properly working as HashMap keys
     */
    private <T> T findByCoordinates(Map<Vector4f, T> map, Vector4f target) {
        if (map == null || target == null || map.isEmpty()) {
            return null;
        }

        // Try direct lookup first (fast path)
        T directResult = map.get(target);
        if (directResult != null) {
            return directResult;
        }

        // Fall back to coordinate comparison
        float epsilon = 0.0001f; // Tolerance for floating point comparison
        for (Map.Entry<Vector4f, T> entry : map.entrySet()) {
            Vector4f key = entry.getKey();
            if (key == null) {
                continue;
            }

            // Compare coordinates directly rather than using equals()
            if (Math.abs(key.x - target.x) < epsilon
                    && Math.abs(key.y - target.y) < epsilon
                    && Math.abs(key.z - target.z) < epsilon
                    && Math.abs(key.w - target.w) < epsilon) {
                return entry.getValue();
            }
        }
        return null;
    }

    public HashMap<Tunnel, Double> getBottleR() {
        return bottleR;
    }

    public HashMap<Tunnel, Double> getTunnelR() {
        return tunnelR;
    }

    public HashMap<Vector4f, Double> getSphereR() {
        return sphereR;
    }

    public HashMap<Vector4f, Double> getSphereO() {
        return sphereO;
    }

    public HashMap<Vector4f, Double> getSphereD() {
        return sphereD;
    }

    /**
     * Whether this item carries the given property: one hash probe per map.
     * <p>
     * WHAT THIS REPLACED, AND WHY IT MATTERED. Both {@code getPropertyValue}
     * overrides used to open with
     * {@code if (!getProperties().contains(property))}, under a comment saying it
     * was skipping complex validation. It was not cheaper than the base class's
     * check -- it was about fifty times more expensive, and it sat on the hottest
     * path in the module.
     * <p>
     * {@code getProperties()} builds a FRESH {@code TreeSet} on every call
     * (DefaultDataItem_OLD:151-158). The sources are {@code HashMap.keySet()}s, so
     * {@code TreeSet.addAll} cannot bulk-load and degrades to a
     * {@code TreeMap.put} per element, i.e. a {@code GenericProperty.compareTo}
     * per insert. Every property in this suite has priority 0, so every comparison
     * falls through to comparing NAMES -- and {@code GenericProperty.getName()} is
     * not a field read: it calls {@code PropertyController_OLD.getIdentifier},
     * which takes a {@code ReentrantReadWriteLock} read lock and LINEARLY SCANS a
     * 42-entry registry. Then {@code contains} does the same again.
     * <p>
     * So one property read cost roughly fifty locked registry scans. Measured on
     * the SNMV compute path: 105,596 reads for 9,792 items, a 13-second
     * "Building matrix lookup table", and the same 896-cell chart drawing in
     * ~5,900 ms while that ran versus ~200 ms on a quiet machine. A sampling
     * thread dump put the EDT in exactly this stack in 8 of 15 samples.
     * <p>
     * SPHERE_ID and MODE are the matrix ROW and COLUMN keys, read twice per item
     * on every lookup-table build and every draw, which is what turned a per-read
     * cost into a stall.
     * <p>
     * NOT delegated to {@code super.checkConsistency}, which is otherwise the
     * right check: that method builds its exception message -- including
     * {@code property.getName()} -- UNCONDITIONALLY, before the test that would
     * need it (DefaultDataItem_OLD:190). It would leave one locked scan per read,
     * and it is in shared code this change deliberately does not touch.
     *
     * @param property the property to test; may be null
     * @return true if this item carries a value for it
     */
    private boolean possessesProperty(GenericProperty property) {
        if (property instanceof QuantitativeProperty_OLD) {
            return quantitativeProperties.containsKey((QuantitativeProperty_OLD) property);
        }
        if (property instanceof CategoricalProperty_OLD) {
            return categoricalProperties.containsKey((CategoricalProperty_OLD) property);
        }
        return false;
    }

    /**
     * Override getPropertyValue to use our direct property access methods
     */
    @Override
    public PropertyValue_OLD getPropertyValue(GenericProperty property) {
        // A HASH PROBE, NOT A SORTED-SET BUILD. See possessesProperty.
        if (!possessesProperty(property)) {
            // Message built ONLY here, in the throwing branch: property.getName()
            // is itself a locked registry scan.
            throw new IllegalArgumentException("The data item does not possess the specified property: " + property.getName());
        }

        IPropertyID propertyID = PropertyController_OLD.getDefault().getIdentifier(property);

        if (propertyID == NMAPropertyID.SPHERE_OVERLAP) {
            return new PropertyValue_OLD(getSphereOverlapDisplayed());
        } else if (propertyID == NMAPropertyID.SPHERE_RADIUS) {
            return new PropertyValue_OLD(getSphereRadius());
        } else if (propertyID == NMAPropertyID.SPHERE_RADIUS_CHANGE) {
            return new PropertyValue_OLD(getSphereRadiusChange());
        } else if (propertyID == NMAPropertyID.SPHERE_FLUCTUATION) {
            return new PropertyValue_OLD(getSphereFluctuation());
        } else if (propertyID == NMAPropertyID.SPHERE_ID) {
            Structure structure = (mode != null) ? mode.getStructure() : null;

            // FAST PATH: the cached index, used only when this item's recorded tunnel
            // matches the one being displayed. The old test was `sphereId >= 0`
            // alone, which returned a stale index whenever the tunnel had changed --
            // plausible, wrong, and silent. See computedForTunnelInternalId.
            int currentTunnelId = currentActiveTunnelInternalId(structure);
            recordDiagnosticTriple(sphereId, computedForTunnelInternalId, currentTunnelId);

            if (canUseCachedSphereId(sphereId, computedForTunnelInternalId, currentTunnelId)) {
                countOutcome(SphereIdOutcome.CACHED);
                return new PropertyValue_OLD(sphereId);
            }

            // A cached index that is about ANOTHER tunnel is the case worth saying out
            // loud: it means this dataset is being displayed against a tunnel it was
            // not computed for. Rate-limited to once per resolution batch; see
            // reportTunnelMismatchOnce.
            if (sphereId >= 0 && computedForTunnelInternalId >= 0
                    && currentTunnelId >= 0
                    && computedForTunnelInternalId != currentTunnelId) {
                countOutcome(SphereIdOutcome.TUNNEL_MISMATCH);
                reportTunnelMismatchOnce(computedForTunnelInternalId, currentTunnelId);
            } else if (structure == null || currentTunnelId < 0) {
                countOutcome(SphereIdOutcome.NO_CONTEXT);
            }

            double resolved = getSphereId(structure);
            if (resolved >= 0) {
                countOutcome(SphereIdOutcome.RESOLVED_ACTIVE_SNAPSHOT);
            } else {
                countOutcome(SphereIdOutcome.NOT_FOUND);
            }
            return new PropertyValue_OLD(resolved);
        }

        // For other properties, call super
        return super.getPropertyValue(property);
    }

    /**
     * Override quantitative property access method to use our direct access
     * methods
     */
    @Override
    public double getPropertyValue(QuantitativeProperty_OLD<IDataItem_OLD> property) {
        // A HASH PROBE, NOT A SORTED-SET BUILD. See possessesProperty.
        if (!possessesProperty(property)) {
            // Message built ONLY here, in the throwing branch: property.getName()
            // is itself a locked registry scan.
            throw new IllegalArgumentException("The data item does not possess the specified property: " + property.getName());
        }

        IPropertyID propertyID = PropertyController_OLD.getDefault().getIdentifier(property);

        if (propertyID == NMAPropertyID.SPHERE_OVERLAP) {
            return getSphereOverlapDisplayed();
        } else if (propertyID == NMAPropertyID.SPHERE_RADIUS) {
            return getSphereRadius();
        } else if (propertyID == NMAPropertyID.SPHERE_RADIUS_CHANGE) {
            return getSphereRadiusChange();
        } else if (propertyID == NMAPropertyID.SPHERE_FLUCTUATION) {
            return getSphereFluctuation();
        } else if (propertyID == NMAPropertyID.SPHERE_ID) {
            // ============ FIX: Return cached sphereId if set, otherwise calculate dynamically ============
            if (sphereId >= 0) {
                return (double) sphereId;
            }
            // Fallback to dynamic calculation
            Structure structure = (mode != null) ? mode.getStructure() : null;
            return getSphereId(structure);
        }

        // For standard properties, use caching mechanism
        return super.getPropertyValue(property);
    }

    public void setMode(NMA mode) {
        this.mode = mode;
    }

    public void setModeCombination(NMACombination modeCombination) {
        this.modeCombination = modeCombination;
    }

    public void setRmsd(double rmsd) {
        this.rmsd = rmsd;
    }

    public void setRmsdSel(SimpleEntry<Tunnel, Double> rmsdSel) {
        this.rmsdSel.put(rmsdSel.getKey(), rmsdSel.getValue());
    }

    public void setBottleR(SimpleEntry<Tunnel, Double> br) {
        this.bottleR.put(br.getKey(), br.getValue());
    }

    public void setTunnelR(SimpleEntry<Tunnel, Double> br) {
        this.tunnelR.put(br.getKey(), br.getValue());
    }

    @Override
    public double getBR() {
        if (nmaController.getActiveTunnelByStruct(nmaController.getSelectedStructure()) != null
                && bottleR.containsKey(nmaController.getActiveTunnelByStruct(nmaController.getSelectedStructure()))) {
            return bottleR.get(nmaController.getActiveTunnelByStruct(nmaController.getSelectedStructure()));
        } else {
            return 0d;
        }
    }

    @Override
    public double getStructRMSD() {
        return rmsd;
    }

    @Override
    public double getTunnelRMSD() {
        if (nmaController.getActiveTunnelByStruct(nmaController.getSelectedStructure()) != null
                && rmsdSel.containsKey(nmaController.getActiveTunnelByStruct(nmaController.getSelectedStructure()))) {
            return rmsdSel.get(nmaController.getActiveTunnelByStruct(nmaController.getSelectedStructure()));
        } else {
            return 0d;
        }
    }

    @Override
    public double getTunnelRadius() {
        if (nmaController.getActiveTunnelByStruct(nmaController.getSelectedStructure()) != null
                && tunnelR.containsKey(nmaController.getActiveTunnelByStruct(nmaController.getSelectedStructure()))) {
            return tunnelR.get(nmaController.getActiveTunnelByStruct(nmaController.getSelectedStructure()));
        } else {
            return 0d;
        }
    }

    @Override
    public double getModeNumber() {
        // First check for direct mode object access
        if (mode == null) {
            return 0d;
        }

        // Use direct number from mode object rather than context-dependent lookup
        // This ensures consistent behavior during loading
        return (double) this.mode.getNumber();
    }

    /**
     * Debug helper to dump the contents of map keys and values
     */
    public void dumpMapContents() {
        StringBuilder sb = new StringBuilder();
        sb.append("==== Property Map Contents ====\n");

        sb.append("Sphere: ").append(vectorToStringKey(this.sphere)).append("\n");

        // Sphere Overlap
        sb.append("sphereO Map (").append(sphereO.size()).append(" entries):\n");
        for (Map.Entry<Vector4f, Double> entry : sphereO.entrySet()) {
            sb.append("  Key: ").append(vectorToStringKey(entry.getKey()))
                    .append(" Value: ").append(entry.getValue()).append("\n");
        }

        sb.append("sphereO String Map (").append(sphereOStringMap.size()).append(" entries):\n");
        for (Map.Entry<String, Double> entry : sphereOStringMap.entrySet()) {
            sb.append("  Key: ").append(entry.getKey())
                    .append(" Value: ").append(entry.getValue()).append("\n");
        }

        // Sphere Radius
        sb.append("sphereR Map (").append(sphereR.size()).append(" entries):\n");
        for (Map.Entry<Vector4f, Double> entry : sphereR.entrySet()) {
            sb.append("  Key: ").append(vectorToStringKey(entry.getKey()))
                    .append(" Value: ").append(entry.getValue()).append("\n");
        }

        sb.append("sphereR String Map (").append(sphereRStringMap.size()).append(" entries):\n");
        for (Map.Entry<String, Double> entry : sphereRStringMap.entrySet()) {
            sb.append("  Key: ").append(entry.getKey())
                    .append(" Value: ").append(entry.getValue()).append("\n");
        }

        LOG.debug(sb.toString());
    }
}
