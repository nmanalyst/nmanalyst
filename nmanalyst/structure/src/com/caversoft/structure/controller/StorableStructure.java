package com.caversoft.structure.controller;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import com.thoughtworks.xstream.io.HierarchicalStreamReader;
import com.thoughtworks.xstream.io.HierarchicalStreamWriter;
import cz.caver.workspace.annotation.WorkspaceMigration;
import cz.caver.workspace.annotation.WorkspaceType;
import cz.caver.workspace.migration.MigrationContext;
import cz.caver.workspace.migration.MigrationException;
import java.io.File;
import java.util.List;

/**
 * Storable counterpart of a {@link com.caversoft.structure.Structure}.
 * <p>
 * Versions:
 * <ul>
 *   <li>11.1.18 12:20 - removed field {@code float surfaceOpacity}.</li>
 * </ul>
 * 
 * @author Martin Bezděka <author15@nmanalyst.invalid>
 * @author Ondřej Strnad <author07@nmanalyst.invalid>
 * @author Adam Jurčík <author06@nmanalyst.invalid>
 */
@WorkspaceType(uuid = StorableStructure.UUID,
        fieldOrder = { "name", "uuid", "topologyFile", "sources", "curFrame", "active" })
public class StorableStructure {

    public static final String UUID = "c320df62-cc23-41a6-af38-a2fbe3d1d5d5";
    
    @XStreamAlias("name")
    public String name;
    
    @XStreamAlias("uuid")
    public String uuid;
    
    /**
     * Topology.
     * <p>
     * <b>Warning:</b> the node will be missing in the stream for static
     * structures as their {@code topologyFile == null}.
     */
    @XStreamAlias("topologyFile")
    public File topologyFile;
    
    @XStreamAlias("sources")
    public List<File> sources;
    
    @XStreamAlias("curFrame")
    public float curFrame;
    
    @XStreamAlias("active")
    public boolean active;
    
    @WorkspaceMigration(timestamp = "11.1.2018 12:20", typeUUID = StorableStructure.UUID)
    static void removeSurfaceOpacity(HierarchicalStreamReader source, HierarchicalStreamWriter destination,
            MigrationContext mc) throws MigrationException {
        
        // start StorableStructure node and copy attributes
        destination.startNode(source.getNodeName());
        mc.copyAttributes(source, destination);
        
        // copy name field
        mc.copyChild(source, destination);
        
        source.moveDown();
        boolean topology = source.getNodeName().equals("topologyFile");
        // copy either topologyFile field or sources field
        mc.copyNode(source, destination);
        source.moveUp();
        
        if (topology) {
            // copy sources field as topologyFile field was present
            mc.copyChild(source, destination);
        }
        
        // copy curFrame field
        mc.copyChild(source, destination);
        // copy active field
        mc.copyChild(source, destination);
        
        // skip surfaceOpacity field
        source.moveDown();
        source.moveUp();
        
        // end storable structure node
        destination.endNode();
    }
    
}
