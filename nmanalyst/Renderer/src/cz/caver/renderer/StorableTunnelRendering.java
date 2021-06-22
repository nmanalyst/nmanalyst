package cz.caver.renderer;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;
import java.util.Set;

/**
 *
 * @author xbezdeka
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@WorkspaceType(uuid = "3ac13b1c-09cb-4aab-9d8f-c81da4197fa2",
        fieldOrder = {"tunnelRenderingTypes", "visible", "surfaceOpacity"})
public class StorableTunnelRendering {

    @XStreamAlias("channelRenderingTypes") // we keep the old name to avoid writing miggration
    public Set<RenderingType> tunnelRenderingTypes;

    @XStreamAlias("visible")
    public boolean visible;

    @XStreamAlias("surfaceOpacity")
    public float surfaceOpacity;
}
