package com.caversoft.structure.color;

import com.caversoft.color.ColoringGroup;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;
import java.util.EnumSet;
import java.util.Set;

/**
 * Structure coloring groups implemented as an enum.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@WorkspaceType(uuid = StructureColoringGroup.UUID)
public enum StructureColoringGroup implements ColoringGroup {
    
    /**
     * Atoms and bonds representation structure coloring group.
     */
    @XStreamAlias("ATOMS_AND_BONDS")
    ATOMS_AND_BONDS("Atoms & Bonds"),
    /**
     * Cartoon representation structure coloring group.
     */
    @XStreamAlias("CARTOON")
    CARTOON("Cartoon"),
    /**
     * Surface representation structure coloring group.
     */
    @XStreamAlias("SURFACE")
    SURFACE("Surface");
    
    /**
     * Unique type identifier.
     */
    public static final String UUID = "47950674-d50d-11e7-9296-cec278b6b50a";
    /**
     * Set of all structure coloring groups.
     */
    public static final Set<StructureColoringGroup> ALL_COLORING_GROUPS
            = EnumSet.allOf(StructureColoringGroup.class);
    
    private final String name;

    private StructureColoringGroup(String name) {
        this.name = name;
    }
    
    @Override
    public String getName() {
        return name;
    }
    
}
