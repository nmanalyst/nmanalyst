package com.caversoft.tunnel.model;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Storable counterpart of a {@link Tunnel}.
 * <p>
 * Versions:
 * <ul>
 *   <li>11.1.2018 13:15 - removed fields {@code ColorProfile colorProfile} and
 *     {@code Color color} (no migration needed).
 *   </li>
 *   <li>27.8.2026 - added field {@code boolean snapshotsFromTrajectorySweep}.
 *     Older workspaces carry no such node, so XStream leaves the primitive at
 *     {@code false}, which is the correct meaning for a tunnel that was never
 *     swept (no migration needed).
 *   </li>
 * </ul>
 *
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@WorkspaceType(uuid = "4b4f60d0-6b64-4670-8465-61405edacb0e",
        fieldOrder = { "priority", "id", "name", "tunnelSnapshots", "includedItems", "mergedTunnelsPriorities",
            "snapshotsFromTrajectorySweep" })
public class StorableTunnel {
    
    @XStreamAlias("priority")
    public int priority;
    
    @XStreamAlias("id")
    public int id;
    
    @XStreamAlias("name")
    public String name;
    
    @XStreamAlias("tunnelSnapshots")
    public List<StorableTunnelSnapshot> tunnelSnapshots;
    
    @XStreamAlias("includedItems")
    public Set<String> includedItems;
    
    @XStreamAlias("mergedTunnelsPriorities")
    public List<Integer> mergedTunnelsPriorities;

    /**
     * True when the tunnel's snapshots were produced by an NMA trajectory
     * sweep. Persisted so a reloaded swept tunnel re-saves its geometry without
     * having to recompute it.
     */
    @XStreamAlias("snapshotsFromTrajectorySweep")
    public boolean snapshotsFromTrajectorySweep;

    public StorableTunnel() {
        // for deserialization
    }

    public StorableTunnel(Tunnel tunnel) {
        priority = tunnel.getPriority();
        name = tunnel.getName();
        tunnelSnapshots = new ArrayList<>();
        includedItems = tunnel.getIncludedItems();
        mergedTunnelsPriorities = tunnel.getMergedTunnelsPriorities();
        id = tunnel.getId();
        snapshotsFromTrajectorySweep = tunnel.isSnapshotsFromTrajectorySweep();
    }
    
}
