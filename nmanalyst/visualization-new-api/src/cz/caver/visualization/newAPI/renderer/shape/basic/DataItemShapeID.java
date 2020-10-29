package cz.caver.visualization.newAPI.renderer.shape.basic;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;
import cz.caver.visualization.newAPI.renderer.shape.IDataItemShapeID;

/**
 * The enum that identifies the basic renderable shapes.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@WorkspaceType(uuid = "4ceb938a-602f-42f5-9708-89ab5a88b733")
public enum DataItemShapeID implements IDataItemShapeID {
    @XStreamAlias("POINT")   POINT,
    @XStreamAlias("CROSS")   CROSS,
    @XStreamAlias("BLOCK")   BLOCK
}
