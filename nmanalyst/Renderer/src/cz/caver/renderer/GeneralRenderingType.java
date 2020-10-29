package cz.caver.renderer;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;

/**
 * The various types for general rendering strategies. <<enumeration>>
 *
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@WorkspaceType(uuid = "ba41c3ea-8309-11e5-8bcf-feff819cdc9f")
public enum GeneralRenderingType implements RenderingType {

    @XStreamAlias("GENERAL_WINDOWTEXT")
    GENERAL_WINDOWTEXT,
    @XStreamAlias("GENERAL_MEASUREMENT")
    GENERAL_MEASUREMENT,
}
