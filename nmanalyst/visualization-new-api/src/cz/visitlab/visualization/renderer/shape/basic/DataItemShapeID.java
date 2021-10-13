package cz.visitlab.visualization.renderer.shape.basic;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;
import cz.visitlab.visualization.renderer.shape.IDataItemShapeID;

/**
 * The enum that identifies the basic renderable shapes.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@WorkspaceType(uuid = "4ceb938a-602f-42f5-9708-89ab5a88b733")
public enum DataItemShapeID implements IDataItemShapeID {
    @XStreamAlias("NONE")   NONE,
    @XStreamAlias("POINT")   POINT,
    @XStreamAlias("CROSS")   CROSS,
    @XStreamAlias("BLOCK")   BLOCK
}
