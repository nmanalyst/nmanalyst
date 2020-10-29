package cz.caver.visualization;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;

/**
 * The default implementation of the {@link IDataType} interface providing
 * default identifiers for visualization types.
 * <p>
 * The {@code MULTIPLE} type is supposed to be used for generic
 * {@link VisualizationEventListener} instances that can receive notification
 * for multiple visualization types at the same time.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@WorkspaceType(uuid = "836537a6-b1b0-4cf3-b0fc-4feb4241e8bf")
public enum DefaultVisType implements IDataType {
    @XStreamAlias("MULTIPLE")
    MULTIPLE
}
