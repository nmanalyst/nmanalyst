package cz.caver.visualization.newAPI.properties;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.visualization.newAPI.properties.IPropertyID;
import cz.caver.workspace.annotation.WorkspaceType;

/**
 * The enum that identifies the list of special properties identifiers. Handle these identifiers with care as the
 * properties may not even be registered.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@WorkspaceType(uuid = "d7b11212-a803-46f5-a211-21241f45add3")
public enum SpecialPropertyID implements IPropertyID {
    @XStreamAlias("NONE")
    NONE,
    @XStreamAlias("ID")
    ID,
    @XStreamAlias("CLASS")
    CLASS,
}
