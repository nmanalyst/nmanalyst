package cz.caver.renderer;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;

/**
 * Types for selection rendering. <<enumeration>>
 */
@WorkspaceType(uuid = SelectionRenderingType.UUID)
public enum SelectionRenderingType implements RenderingType {

    @XStreamAlias("SELECTION_DOTS") SELECTION_DOTS,
    //@XStreamAlias("SELECTION_BOUNDING_BOX") SELECTION_BOUNDING_BOX,
    @XStreamAlias("SELECTION_STICKS") SELECTION_STICKS,
    @XStreamAlias("SELECTION_BSTICKS") SELECTION_BSTICKS,
    @XStreamAlias("SELECTION_BSTICKS_PATCH") SELECTION_BSTICKS_PATCH,
    @XStreamAlias("SELECTION_VDW") SELECTION_VDW,
    @XStreamAlias("SELECTION_VDW_PATCH") SELECTION_VDW_PATCH,
    @XStreamAlias("SELECTION_SURFACE") SELECTION_SURFACE,
    //@XStreamAlias("SELECTION_LABELS") SELECTION_LABELS,
    @XStreamAlias("SELECTION_RESIDUE_LABELS") SELECTION_RESIDUE_LABELS;
    
    public static final String UUID = "70626f08-51d3-480f-a580-5f71586a9dd1";
}
