package cz.caver.controller.selection.color;

import com.caversoft.color.ColoringGroup;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;
import java.util.EnumSet;
import java.util.Set;

/**
 * Selection coloring groups implemented as en enum.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@WorkspaceType(uuid = SelectionColoringGroup.UUID)
public enum SelectionColoringGroup implements ColoringGroup {
    
    /**
     * Atoms and bonds representation selection coloring group.
     */
    @XStreamAlias("ATOMS_AND_BONDS")
    ATOMS_AND_BONDS("Atoms & Bonds"),
    /**
     * Surface representation selection coloring group.
     */
    @XStreamAlias("SURFACE")
    SURFACE("Surface");
    
    /**
     * Unique workspace type ID.
     */
    public static final String UUID = "479509ee-d50d-11e7-9296-cec278b6b50a";
    /**
     * Set of all selection coloring groups.
     */
    public static final Set<SelectionColoringGroup> ALL_COLORING_GROUPS
            = EnumSet.allOf(SelectionColoringGroup.class);
    
    private final String name;

    private SelectionColoringGroup(String name) {
        this.name = name;
    }
    
    @Override
    public String getName() {
        return name;
    }
    
}
