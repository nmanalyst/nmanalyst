package com.caversoft.tunnel.model;

import com.caversoft.structure.Structure;
import com.caversoft.sites.Site;
import com.caversoft.tunnel.controller.TunnelController;
import cz.visitlab.core.events.IDisposableListenerTarget;
import cz.visitlab.data.removable.RemovableData;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.openide.util.Lookup;

/**
 * Class representing the result of the tunnel computation. Contains the set of resulting tunnels Philosophy:
 * <p>
 * TunnelResult -> Tunnel -> TunnelSnapshot.
 * <p>
 * Such design can capture clustering, tracking and also dynamic tunnels.
 *
 * @author <a href="mailto:author17@nmanalyst.invalid">Petr Beneš</a>
 * @author <a href="mailto:author07@nmanalyst.invalid">Ondřej Strnad</a>
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author <a href="mailto:author15@nmanalyst.invalid">Martin Bezděka</a>
 * @author <a href="mailto:author16@nmanalyst.invalid">Matúš Kotry</a>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class TunnelResult extends RemovableData implements Iterable<Tunnel>, Comparable<TunnelResult>, IDisposableListenerTarget {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The instance of the tunnel controller.
     */
    protected static TunnelController tunnelController = Lookup.getDefault().lookup(TunnelController.class);

//==============================================================================
// Methods
//==============================================================================    
    /**
     * Checks if all tunnels in this tunnel result are active.
     *
     * @return {@code true} if all tunnels are active; {@code false} otherwise
     */
    public boolean hasAllTunnelsActive() {
        boolean active = true;
        for (Tunnel tunnel : getTunnels()) {
            if (!tunnelController.isActive(tunnel)) {
                active = false;
                break;
            }
        }
        return active;
    }

//==============================================================================
// Methods (Remove / Add)
//==============================================================================
    /**
     * Removes a specified tunnel.
     *
     * @param tunnel tunnel to be removed
     */
    public void removeTunnel(Tunnel tunnel) {
        tunnels.remove(tunnel);
    }

//==============================================================================
// NOT CLEARED
//==============================================================================
    /**
     * Unique ID.
     */
    private int id;
    /**
     * Related binding site.
     */
    private Site bindingSite;
    /**
     * Set of included residues into channel computation.
     */
    private Set<String> includedItems;
    /**
     * Channel name.
     */
    private String name;
    /**
     * Included tunnels. Each tunnel represents a cluster evolving in time.
     */
    private List<Tunnel> tunnels = new ArrayList<>();
    /**
     * Caver3 computation settings.
     */
    private String caver3ConfigData = null;
    /**
     * Computation directory of current results.
     */
    private File computationDirectory = null;
    /**
     * Externally pointed config.txt.
     */
    private File externalConfigFile = null;
    private Map<Integer, String> filenames = new HashMap<>();
    private Set<Integer> loadedFrames = new HashSet<>();

    //FIXME remove
    public TunnelResult() {
    }

    /**
     * Tunnel result constructor.
     */
    public TunnelResult(int id, Site bindingSite, Set<String> includedItems) {
        this.id = id;
        this.name = "SET#" + id;
        this.bindingSite = bindingSite;
        this.includedItems = new TreeSet<>(includedItems);
    }

    public File getExternalConfigFile() {
        return externalConfigFile;
    }

    public Set<Tunnel> getMergedTunnels() {
        Set<Tunnel> merged = new HashSet<>();

        for (Tunnel t : tunnels) {
            if (t.isMerged()) {
                merged.add(t);
            }
        }

        return merged;
    }

    public void setExternalConfigFile(File externalConfigFile) {
        this.externalConfigFile = externalConfigFile;
    }

    public void addFilename(int snapId, String filename) {
        filenames.put(snapId, filename);
    }

    public Map<Integer, String> getFilenames() {
        return filenames;
    }

    /**
     * Finds the index of filename. Since Caver 3 produces filenames "aaa.pdb0" when no number character is presented in
     * original filename such a fix is necessary.
     *
     * @param name
     *
     * @return
     */
    public int findFilename(String name) {
        for (int i = 0; i < filenames.size(); i++) {
            String filename = filenames.get(i);

            if (name.startsWith(filename)) {
                return i;
            }
        }

        return -1;
    }

    public void setFilenames(Map<Integer, String> filenames) {
        this.filenames = filenames;
    }

    public void setCaver3ConfigData(String data) {
        caver3ConfigData = data;
    }

    public String getCaver3SettingsData() {
        return caver3ConfigData;
    }

    public void setComputationDirectory(File directory) {
        computationDirectory = directory;
    }

    public File getComputationDirectory() {
        return computationDirectory;
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public Site getBindingSite() {
        return bindingSite;
    }

    public Set<String> getIncludedItems() {
        return includedItems;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Set<Integer> getLoadedFrames() {
        return this.loadedFrames;
    }

    public void setLoadedFrames(Set<Integer> loadedFrames) {
        this.loadedFrames = loadedFrames;
    }

    /**
     * Returns the number of tunnels currently present in the result.
     *
     * @return tunnel count
     */
    public int getTunnelCount() {
        return tunnels.size();
    }

    @Override
    public Iterator<Tunnel> iterator() {
        return tunnels.iterator();
    }

    public List<Tunnel> getTunnels() {
        return tunnels;
    }

    /**
     * Retrieves a tunnel.
     *
     * @param i tunnel index
     *
     * @return tunnel with given index
     */
    public Tunnel getTunnel(int i) {
        if (i < tunnels.size()) {
            return tunnels.get(i);
        } else {
            return null;
        }
    }

    /**
     * Retrieves a tunnel by its id.
     *
     * @param id
     *
     * @return
     */
    public Tunnel getTunnelById(int id) {
        return tunnels.stream()
                .filter(t -> t.getId() == id)
                .findAny()
                .orElse(null);
    }

    /**
     * Retrieves a tunnel by its name.
     *
     * @param id
     *
     * @return
     */
    public Tunnel getTunnelByName(String name) {
        return tunnels.stream()
                .filter(t -> t.getName().equals(name))
                .findAny()
                .orElse(null);
    }

    public List<TunnelSnapshot> getTunnelsSnapshotsBySnapId(int snapId) {
        List<TunnelSnapshot> snaps = new ArrayList<>();

        for (Tunnel tunnel : tunnels) {
            TunnelSnapshot ts = tunnel.getTunnelSnapshotById(snapId);

            if (ts != null) {
                snaps.add(ts);
            }
        }

        return snaps;
    }

    /**
     * Add new tunnel.
     *
     * @param tunnel resulting tunnel to be added
     */
    public void addTunnel(Tunnel tunnel) {
        tunnel.setTunnelResult(this);
        tunnels.add(tunnel);
    }

    /**
     *
     */
    public void sortByTunnelId() {
        Collections.sort(tunnels,
                (t1, t2) -> Integer.compare(t1.getPriority(), t2.getPriority()));
    }

    public Tunnel getTunnelByPriority(int priority) {
        return tunnels.stream()
                .filter(t -> t.getPriority() == priority)
                .findAny()
                .orElse(null);
    }

    /**
     * Adds given tunnels amont the result's tunnels.
     *
     * @param tunnels
     */
    public void addTunnels(List<Tunnel> tunnels) {
        for (Tunnel tunnel : tunnels) {
            addTunnel(tunnel);
        }
    }

    /**
     * Merge snapshots in one tunnel into one large snapshot.
     */
//    public void merge() {
//        for (Tunnel tunnel : this.tunnels) {
//            tunnel.mergeTunnels();
//        }
//    }
    @Override
    public String toString() {
        return name;
    }

    @Override
    public int hashCode() {
        int hash = 5;
        hash = 89 * hash + this.id;
        return hash;
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == null) {
            return false;
        }
        if (getClass() != obj.getClass()) {
            return false;
        }
        final TunnelResult other = (TunnelResult) obj;

        return this.id == other.id;
    }

    public boolean isComputedFromStatic() {
        for (Tunnel tunnel : tunnels) {
            int lastFrameId = -1;
            for (TunnelSnapshot ts : tunnel.getTunnelSnapshots()) {
                if (lastFrameId < 0) {
                    lastFrameId = ts.getSnapshotId();
                }

                if (ts.getSnapshotId() != lastFrameId) {
                    return false;
                }
            }
        }
        return true;
    }

    @Override
    public int compareTo(TunnelResult o) {
        return Integer.compare(id, o.id);
    }

    public Structure getStructure() {
        if (tunnels.isEmpty()) {
            return null;
        } else {
            return tunnels.get(0).getStructure();
        }
    }

}
