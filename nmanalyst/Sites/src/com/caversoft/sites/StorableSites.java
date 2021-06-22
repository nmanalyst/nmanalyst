package com.caversoft.sites;

import com.caversoft.structure.controller.StorableStructure;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import com.thoughtworks.xstream.io.HierarchicalStreamReader;
import com.thoughtworks.xstream.io.HierarchicalStreamWriter;
import cz.caver.workspace.Migration;
import cz.caver.workspace.Migrations;
import cz.caver.workspace.annotation.WorkspaceMigration;
import cz.caver.workspace.annotation.WorkspaceType;
import cz.caver.workspace.migration.ExtendedMigrationContext;
import cz.caver.workspace.migration.MigrationContext;
import cz.caver.workspace.migration.MigrationException;
import cz.caver.workspace.migration.NodeInfo;
import cz.caver.workspace.migration.NodeReader;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Stores data about sites loaded for structures for workspace purposes.
 * <p>
 * Versions:
 * <ul>
 *   <li>25.2.14 00:00 - changed {@code Map<String, ...> sites} to
 *     {@code Map<StorableStructure, ...> sites} and {@code lastUsedSites} in
 *     the same manner.
 *   </li>
 *   <li>10.1.18 22:20 - added {@code Map<StorableStructure, Boolean> sitesLoaded}
 *     field.
 *   </li>
 * </ul>
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author Adam Jurčík <author06@nmanalyst.invalid>
 */
@WorkspaceType(uuid = StorableSites.UUID, fieldOrder = { "sites", "lastUsedSites", "sitesLoaded" })
public class StorableSites {
    
    public static final String UUID = "9e5e3c77-7cef-4960-9aef-bc6b74380bb7";
    
    /**
     * Known binding sites of loaded structures.
     */
    @XStreamAlias("sites")
    public Map<StorableStructure, List<StorableSite>> sites;
    /**
     * Last used sites.
     */
    @XStreamAlias("lastUsedSites")
    public Map<StorableStructure, StorableSite> lastUsedSites;
    /**
     * Whether sites were loaded for structures. This field will be deserialized
     * as an empty map for workspaces prior to 10.1.18 22:20.
     */
    @XStreamAlias("sitesLoaded")
    public Map<StorableStructure, Boolean> sitesLoaded = Collections.emptyMap();
    
    /**
     * TODO remove.
     * 
     * @param source
     * @param destination
     * @param context
     * 
     * @throws MigrationException 
     */
    @WorkspaceMigration(timestamp = "25.2.2014", typeUUID = UUID)
    private static void migrateKeys(HierarchicalStreamReader source, HierarchicalStreamWriter destination,
            MigrationContext context) throws MigrationException {
        
        ExtendedMigrationContext emc = (ExtendedMigrationContext) context;
        
        // get all storable structures
        Map<String, Long> structures = new HashMap<>();
        List<NodeInfo> structureNodes = emc.getNodes(java.util.UUID.fromString(StorableStructure.UUID));
        for (NodeInfo node : structureNodes) {
            NodeReader reader = emc.getNodeAsReader(node);
            if (!reader.skipToChild("name")) {
                throw new MigrationException("Cannot find field \"name\" in type StorableStructure");
            }
            String structureName = reader.getValue();
            structures.put(structureName, node.getId());
        }
        
        // start StorableSiteController object node
        destination.startNode(source.getNodeName());
        emc.copyAttributes(source, destination);
        
        // migrate sites field
        Migrations.migrateMapKeys(source, destination, context, new Migration() {
            @Override
            public void migrate(HierarchicalStreamReader source, HierarchicalStreamWriter destination,
                    MigrationContext mc) throws MigrationException {
                Long id = structures.get(source.getValue());
                if (id == null) {
                    throw new MigrationException("Cannot find structure with name " + source.getValue());
                }
                destination.startNode("com.caversoft.structure.controller.StorableStructure");
                destination.addAttribute("reference", Long.toString(id));
                destination.endNode();
            }
        });
        
        // migrate lastUsedSites field
        Migrations.migrateMapKeys(source, destination, context, new Migration() {
            @Override
            public void migrate(HierarchicalStreamReader source, HierarchicalStreamWriter destination,
                    MigrationContext mc) throws MigrationException {
                Long id = structures.get(source.getValue());
                if (id == null) {
                    throw new MigrationException("Cannot find structure with name " + source.getValue());
                }
                destination.startNode("com.caversoft.structure.controller.StorableStructure");
                destination.addAttribute("reference", Long.toString(id));
                destination.endNode();
            }
        });
        
        // end StorableSiteController object node
        destination.endNode();
    }
    
}
