package com.caversoft.tunnel.gui;

import com.caversoft.structure.controller.StorableStructure;
import com.caversoft.tunnel.model.StorableTunnelResult;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;
import cz.caver.workspace.gui.PanelType;

/**
 * Class representing saved panel.
 *
 * @author <author15@nmanalyst.invalid>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@WorkspaceType(uuid = "5c18c2a9-9a27-4659-82a3-b9f428045141", fieldOrder = { "type", "structure", "tunnelResult" })
public class StorablePanel {
    
    @XStreamAlias("type")
    private PanelType type;
    
    @XStreamAlias("structure")
    private StorableStructure structure;
    
    @XStreamAlias("tunnelResult")
    private StorableTunnelResult tunnelResult;
    
    public StorablePanel() {
        // For deserialization
    }
    
    public StorablePanel(PanelType type, StorableStructure structure, StorableTunnelResult tunnelResult) {
        this.type = type;
        this.structure = structure;
        this.tunnelResult = tunnelResult;
    }

    public PanelType getType() {
        return type;
    }

    public StorableStructure getStructure() {
        return structure;
    }

    public StorableTunnelResult getTunnelResult() {
        return tunnelResult;
    }
    
}
