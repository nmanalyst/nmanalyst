package com.caversoft.tunnel.controller;

import com.caversoft.structure.controller.StorableStructure;
import com.caversoft.tunnel.model.StorableTunnel;
import com.caversoft.tunnel.model.StorableTunnelResult;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import com.thoughtworks.xstream.io.HierarchicalStreamReader;
import com.thoughtworks.xstream.io.HierarchicalStreamWriter;
import cz.caver.workspace.Migration;
import cz.caver.workspace.Migrations;
import cz.caver.workspace.annotation.WorkspaceMigration;
import cz.caver.workspace.annotation.WorkspaceType;
import cz.caver.workspace.migration.ExtendedMigrationContext;
import cz.caver.workspace.migration.NodeReader;
import cz.caver.workspace.migration.MigrationContext;
import cz.caver.workspace.migration.MigrationException;
import cz.caver.workspace.migration.NodeInfo;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 *
 * @author Martin Bezdeka <author15@nmanalyst.invalid>
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@WorkspaceType(uuid = StorableTunnels.UUID,
        fieldOrder = { "tunnels", "caverConfig", "activeTunnels" })
public class StorableTunnels {

    public static final String UUID = "5716ff10-da26-49e6-96cd-b20e88636613";
    
    /**
     * All computed tunnels.
     */
    @XStreamAlias("tunnels")
    public Map<StorableStructure, List<StorableTunnelResult>> tunnels;
    /**
     * String containing complete caver computation config.
     */
    @XStreamAlias("caverConfig")
    public String caverConfig;
    /**
     * All active tunnels.
     */
    @XStreamAlias("activeTunnels")
    public Set<StorableTunnel> activeTunnels;
    
    /**
     * Migration which converts type of tunnels field from Map<String, List<TunnelResult>>
     * to Map<StorableStructure, List<TunnelResult>>.
     * @param source
     * @param destination 
     */
    @WorkspaceMigration(timestamp = "17.2.2014", typeUUID = StorableTunnels.UUID)
    protected static void migrateTo1(HierarchicalStreamReader source, HierarchicalStreamWriter destination, MigrationContext context)
            throws MigrationException {
        ExtendedMigrationContext emc = (ExtendedMigrationContext) context;
        // Migrate tunnels
        final Map<String, Long> structures = new HashMap<>();
        List<NodeInfo> structureNodes = emc.getNodes(java.util.UUID.fromString(StorableStructure.UUID));
        for (NodeInfo node : structureNodes) {
            NodeReader reader = emc.getNodeAsReader(node);
            if (!reader.skipToChild("name")) {
                throw new MigrationException("Cannot find field \"name\" in type StorableStructure");
            }
            String structureName = reader.getValue();
            structures.put(structureName, node.getId());
        }
        // Start node
        destination.startNode(source.getNodeName());
        emc.copyAttributes(source, destination);
        // Migrate keys of "tunnels" map
        Migrations.migrateMapKeys(source, destination, context, new Migration() {
            @Override
            public void migrate(HierarchicalStreamReader source, HierarchicalStreamWriter destination, MigrationContext mc) throws MigrationException {
                Long id = structures.get(source.getValue());
                if (id == null) {
                    throw new MigrationException("Cannot find structure with name " + source.getValue());
                }
                destination.startNode("com.caversoft.structure.controller.StorableStructure");
                destination.addAttribute("reference", Long.toString(id));
                destination.endNode();
            }
        });
        // Copy other children
        emc.copyChildren(source, destination);
        destination.endNode();
    }
    
}
