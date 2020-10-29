package cz.caver.visualization.newAPI.renderer.shape.selectors;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;
import cz.caver.visualization.newAPI.renderer.shape.ISelectorShapeID;

/**
 * The enum that identifies the basic selector shapes.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@WorkspaceType(uuid = "00c62349-7b61-40dc-81b7-2110901b9469")
public enum SelectorShapeID implements ISelectorShapeID {
    @XStreamAlias("RECTANGLE")
    RECTANGLE,
}
