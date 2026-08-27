package com.caversoft.tunnel.model;

import com.caversoft.color.Color;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringType;
import com.caversoft.structure.Structure;
import com.caversoft.tunnel.color.TunnelColorController;
import com.caversoft.tunnel.util.TunnelUtils;
import cz.caver.caver2.api.Caver2Tunnel;
import cz.caver.caver2.api.Caver2TunnelSnapshot;
import cz.visitlab.core.events.IDisposableListenerTarget;
import cz.visitlab.data.removable.RemovableData;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.ListIterator;
import java.util.Objects;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import javax.vecmath.Vector4f;

/**
 * A representation of a tunnel containing tunnel snapshots (tunnel evolving in
 * time) or snapshots - parts of tunnels arising and fading in time.
 *
 * @author Petr Beneš <author17@nmanalyst.invalid>
 * @author Ondřej Strnad <author07@nmanalyst.invalid>
 * @author Vilém Šustr <author11@nmanalyst.invalid>
 * @author Martin Bezděka <author15@nmanalyst.invalid>
 * @author Matúš Kotry <author16@nmanalyst.invalid>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class Tunnel extends RemovableData implements Iterable<TunnelSnapshot>, Comparable<Tunnel>, Colorable, IDisposableListenerTarget {

    /**
     * public ID.
     */
    private int id;
    /**
     * Priority of the tunnel in TunnelResult. For other tunnels than CAVER 3
     * tunnels, the priority is 0 by default.
     */
    private int priority = 0;
    /**
     * Unique ID.
     */
    final private int internalId;
    /**
     * Counter for generating of unique ID's.
     */
    private static int idCounter = 0;
    /**
     * Tunnel name.
     */
    private String name;
    /**
     * Tunnel snapshots. Multiple tunnel snapshots may appear in one structure
     * snapshot. AJ: Why?
     */
    private List<TunnelSnapshot> snapshots = new ArrayList<>();
    /**
     * Related tunnel result.
     */
    private TunnelResult result;
    /**
     * Color profile of the tunnel.
     */
    //private StructureColorProfile colorProfile;
    /**
     * Lists of highlighted spheres, for TunnelHighlightStrategy
     */
    private List<Vector4f> highlightedSpheres = new ArrayList<>();
    private List<Color> highlightedSphereColors = new ArrayList<>();
    /**
     * List of included items. By default, its AA.
     */
    private Set<String> includedItems = new HashSet<>();
    private List<Integer> mergedTunnelsPriorities = null;
    /**
     * Flag that determines whether tunnel is pore or not.
     */
    private boolean pore = false;
    /**
     * True when this tunnel's snapshot list was replaced by an NMA trajectory
     * sweep, so its geometry is no longer reproducible from a CAVER 3 output
     * directory and has to be persisted with the workspace.
     */
    private boolean snapshotsFromTrajectorySweep = false;

    //FIXME remove
    public Tunnel() {
        //colorProfile = new StructureColorProfile(null);
        this.internalId = ++idCounter;
    }

    public Tunnel(int id) {
        this(id, null);
    }

    public Tunnel(int id, List<Integer> mergedTunnelsPriorities) {
        this.id = id;
        this.name = "P#" + id;
        //colorProfile = new StructureColorProfile(null);
        this.internalId = ++idCounter;
        this.mergedTunnelsPriorities = mergedTunnelsPriorities;
        if (mergedTunnelsPriorities != null) {
            Collections.sort(mergedTunnelsPriorities);
        }
    }

    // Converts Caver2Tunnels to Tunnels
    // !!! NOT TESTED
    public Tunnel(Caver2Tunnel c2t) {
        this();
        for (Caver2TunnelSnapshot c2s : c2t.getTunnelSnapshots()) {
            addTunnelSnapshot(convertCaver2TunnelSnapshot(c2s));
        }
    }

    private TunnelSnapshot convertCaver2TunnelSnapshot(Caver2TunnelSnapshot c2s) {
        TunnelSnapshot ts = new TunnelSnapshot(c2s.getId(), c2s.getSnapshotId());

        for (Vector4f sph : c2s.getSpheres()) {
            ts.addSphere(sph);
        }

        return ts;
    }

    /**
     * Assembles tooltip information about the tunnel.
     *
     * @return tooltip string or <b>null</b> when color profile is not available
     */
    public String getTooltipText(int sphereId) {
        Color color = TunnelUtils.getColor(this);

        StringBuilder toolTipText = new StringBuilder();
        toolTipText.append("<html>");
        toolTipText.append("<div style='margin-top: 3px; padding: 1px; height: 20px; background-color: rgb(")
                .append(color.getRed()).append(",").append(color.getGreen()).append(",").append(color.getBlue()).append(");'>");
        toolTipText.append("<b>").append(getName()).append("</b>");
        toolTipText.append("</div>");
        toolTipText.append(getStructure().getName()).append(", ").append(getTunnelResult().getName());
        toolTipText.append("<br/>");

        if (sphereId > -1) {
            toolTipText.append("sphere: ").append(sphereId);
        }

        toolTipText.append("</html>");

        return toolTipText.toString();
    }

    public boolean isMerged() {
        return this.mergedTunnelsPriorities != null;
    }

    public List<Integer> getMergedTunnelsPriorities() {
        return this.mergedTunnelsPriorities;
    }

    public int getTunnelsCount() {
        Set<Integer> ut = new HashSet<>();

        for (TunnelSnapshot ts : snapshots) {
            ut.add(ts.getId());
        }

        return ut.size();
    }

    public int getNumberOfUniqueSnapshots() {
        Set<Integer> snaps = new HashSet<>();

        for (TunnelSnapshot ts : snapshots) {
            snaps.add(ts.getSnapshotId());
        }

        return snaps.size();
    }

    /**
     * Returns an unique ID.
     */
    public int getInternalId() {
        return internalId;
    }

    /**
     * Returns an public ID.
     */
    public int getId() {
        return id;
    }

    public void setPriority(int priority) {
        this.priority = priority;
    }

    /**
     * Returns tunnel priority (or rank) within tunnel's result set or 0 when
     * the tunnel does not possess this information, e.g., a tunnel imported
     * using Import Tunnels menu.
     *
     * @return priority or rank
     */
    public int getPriority() {
        return this.priority;
    }

    public boolean isPore() {
        return pore;
    }

    public void setPore(boolean pore) {
        this.pore = pore;
    }

    public boolean isSnapshotsFromTrajectorySweep() {
        return snapshotsFromTrajectorySweep;
    }

    public void setSnapshotsFromTrajectorySweep(boolean snapshotsFromTrajectorySweep) {
        this.snapshotsFromTrajectorySweep = snapshotsFromTrajectorySweep;
    }

    /**
     * Gets the list of included items.
     *
     * @param id
     */
    public Set<String> getIncludedItems() {
        return this.includedItems;
    }

    /**
     * Sets the included items.
     *
     * @param includedItems
     */
    public void setIncludedResiduesTypes(Set<String> excludedItems) {
        this.includedItems = excludedItems;
    }

    //FIXME remover
    public void setId(int id) {
        this.id = id;
        if (name.matches("P#\\d+")) {
            name = "P#" + (++id);
        }
    }

    /**
     * Returns a name of the tunnel.
     */
    public String getName() {
        return name;
    }

    /**
     * Sets new name for tunnel.
     *
     * @param name
     */
    public void setName(String name) {
        this.name = name;
    }

    public TunnelResult getTunnelResult() {
        return result;
    }

    public void setTunnelResult(TunnelResult result) {
        this.result = result;
    }

    @Override
    public Iterator<TunnelSnapshot> iterator() {
        return snapshots.iterator();
    }

    /**
     * Returns tunnel snapshots.
     *
     * @return tunnel snapshots
     */
    public List<TunnelSnapshot> getTunnelSnapshots() {
        return snapshots;
    }

    /**
     * Returns tunnel snapshot count.
     *
     * @return tunnel snapshot count
     */
    public int getTunnelSnapshotCount() {
        return snapshots.size();
    }

    /**
     * Retrieves resulting tunnel snapshots for given snapshot index.
     *
     * @param snapshot snapshot index
     *
     * @return snapshots with given index or empty list in case tunnel doesn't
     * exist in given snapshot.
     */
    public List<TunnelSnapshot> getTunnelsInSnapshot(int snapshot) {
        List<TunnelSnapshot> resultingSnapshots = new ArrayList<>();
        for (TunnelSnapshot ts : snapshots) {
            if (ts.getSnapshotId() == snapshot) {
                resultingSnapshots.add(ts);
            }
        }
        return resultingSnapshots;
    }

    /**
     * Returns the tunnel snapshot by index.
     * <p>
     * <b>Note:</b> Snapshots are kept in ascending order but without any gaps,
     * if they are present. This means that
     * {@code t.getTunnelSnapshotByIndex(0)} will return first tunnel snapshot
     * (if any), but this probably won't be a snapshot for a structure snapshot
     * 0.
     *
     * @param index the index of the requested snapshot
     *
     * @return the tunnel snapshot
     */
    public TunnelSnapshot getTunnelSnapshotByIndex(int index) {
        if (index < 0 || index >= snapshots.size()) {
            return null;
        }

        return snapshots.get(index);
    }

    /**
     * Returns the tunnel snapshot with a given ID.
     *
     * @param snapId the tunnel snapshot id
     *
     * @return the tunnel snapshot
     */
    public TunnelSnapshot getTunnelSnapshotById(int snapId) {
        sort(snapshots);

        int index = Collections.binarySearch(snapshots, snapId,
                Comparator.comparingInt(o -> {
                    return (o instanceof TunnelSnapshot) ? ((TunnelSnapshot) o).getSnapshotId() : (Integer) o;
                }));

        if (index >= 0) {
            return snapshots.get(index);
        } else {
            return null;
        }
    }

    private static void sort(List<TunnelSnapshot> list) {
        TunnelSnapshot[] a = list.toArray(new TunnelSnapshot[list.size()]);
        Arrays.sort(a, new SortbyId());
        ListIterator<TunnelSnapshot> i = list.listIterator();
        for (int j = 0; j < a.length; j++) {
            i.next();
            i.set((TunnelSnapshot) a[j]);
        }
    }

    static class SortbyId implements Comparator<TunnelSnapshot> {

        // Used for sorting in ascending order
        public int compare(TunnelSnapshot a, TunnelSnapshot b) {
            return a.getSnapshotId() - b.getSnapshotId();
        }
    }

    public TunnelSnapshot getTunnelSnapshotByTunnelId(int tunnelId, int snapshotId) {
        for (TunnelSnapshot ts : snapshots) {
            if (ts.getSnapshotId() == snapshotId && ts.getId() == tunnelId) {
                return ts;
            }
        }

        return null;
    }

    public TunnelSnapshot getTunnelSnapshotByName(String name) {
        for (TunnelSnapshot ts : snapshots) {
            if (ts.getName().equals(name)) {
                return ts;
            }
        }

        return null;
    }

    /**
     * Add tunnel snapshot to the tunnel.
     *
     * @param snapshot tunnel to be added
     */
    public void addTunnelSnapshot(TunnelSnapshot snapshot) {
        snapshots.add(snapshot);
    }

    /**
     * Add snapshots into the tunnel.
     *
     * @param snapshots
     */
    public void addTunnelSnapshots(List<TunnelSnapshot> snapshots) {
        this.snapshots.addAll(snapshots);
    }

    public Structure getStructure() {
        if (getTunnelResult() == null) {
            return null;
        }

        if (getTunnelResult().getBindingSite() == null) {
            return null;
        }

        return getTunnelResult().getBindingSite().getStructure();
    }

    public List<Vector4f> getHighlightedSpheres() {
        return highlightedSpheres;
    }

    public void setHighlightedSpheres(List<Vector4f> highlightedSpheres) {
        this.highlightedSpheres = highlightedSpheres;
    }

    public List<Color> getHighlightedSphereColors() {
        return highlightedSphereColors;
    }

    public void setHighlightedSphereColors(List<Color> highlightedSphereColors) {
        this.highlightedSphereColors = highlightedSphereColors;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public SortedMap<Integer, String> getPresentElements(ColoringType type) {
        SortedMap<Integer, String> presentElements = new TreeMap<>();
        if (type.equals(TunnelColorController.getDefault().UNIFORM_COLORING_TYPE)) {
            presentElements.put(getId(), getName());
        } else {
            // FIXME does not make sense, remove in 3.0
            for (Vector4f sphere : getTunnelSnapshotByIndex(0).getSpheres()) {
                presentElements.put(sphere.hashCode(), String.valueOf(presentElements.size() + 1));
            }
        }
        return presentElements;
    }

    @Override
    public String toString() {
        return name;
    }

    @Override
    public boolean equals(Object obj) {
        if (!(obj instanceof Tunnel)) {
            return false;
        }

        Tunnel other = (Tunnel) obj;

        if (id != other.getId()
                || internalId != other.internalId
                //|| !this.getName().equals(other.getName())
                || !result.equals(other.getTunnelResult())) {
            return false;
        }

        return true;
    }

    @Override
    public int hashCode() {
        int hash = 7;
        hash = 79 * hash + id;
        hash = 79 * hash + Objects.hashCode(result);
        hash = 79 * hash + internalId;
        //hash = 79 * hash + Objects.hashCode(this.name);
        return hash;
    }

    @Override
    public int compareTo(Tunnel o) {
        int value = Integer.compare(id, o.id);
        if (value == 0) {
            return Integer.compare(result.getId(), o.getTunnelResult().getId());
        }
        return value;
    }

}
