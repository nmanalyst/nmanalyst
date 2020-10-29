package com.caversoft.tunnel.color;

import com.caversoft.color.ColoringGroup;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;
import java.util.EnumSet;
import java.util.Set;

/**
 * Tunnel coloring groups implemented as an enum.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@WorkspaceType(uuid = TunnelColoringGroup.UUID)
public enum TunnelColoringGroup implements ColoringGroup {
    
    /**
     * Atoms and bonds representation tunnel coloring group.
     */
    @XStreamAlias("SPHERES_AND_CENTERLINE")
    SPHERES_AND_CENTERLINE("Spheres & Centerline"),
    /**
     * Surface representation tunnel coloring group.
     */
    @XStreamAlias("SURFACE")
    SURFACE("Surface");
    
    /**
     * Unique type identifier.
     */
    public static final String UUID = "479508e0-d50d-11e7-9296-cec278b6b50a";
    /**
     * Set of all tunnel coloring groups.
     */
    public static final Set<TunnelColoringGroup> ALL_COLORING_GROUPS
            = EnumSet.allOf(TunnelColoringGroup.class);
    
    private final String name;

    private TunnelColoringGroup(String name) {
        this.name = name;
    }
    
    @Override
    public String getName() {
        return name;
    }
    
}
