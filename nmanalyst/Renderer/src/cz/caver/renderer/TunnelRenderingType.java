package cz.caver.renderer;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;

/**
 * Types for tunnel rendering. <<enumeration>>
 */
@WorkspaceType(uuid = "302bcd17-409c-479c-99c3-0ac65cbefe6f")
public enum TunnelRenderingType implements RenderingType {

    @XStreamAlias("TUNNEL_DOTS") TUNNEL_DOTS,
    @XStreamAlias("TUNNEL_CENTERLINE") TUNNEL_CENTERLINE,
    @XStreamAlias("TUNNEL_CLUSTER_CENTERLINE") TUNNEL_CLUSTER_CENTERLINE,
    @XStreamAlias("TUNNEL_SPHERES") TUNNEL_SPHERES,
    @XStreamAlias("TUNNEL_DETAILED_SURFACE") TUNNEL_DETAILED_SURFACE,
    @XStreamAlias("TUNNEL_HIGHLIGHT") TUNNEL_HIGHLIGHT,
    /* old strategies */
    @XStreamAlias("TUNNEL_TEST_SPHERES") TUNNEL_TEST_SPHERES,
    @XStreamAlias("TUNNEL_POINTS") TUNNEL_POINTS,
    @XStreamAlias("TUNNEL_SURFACE") TUNNEL_SURFACE,
    @XStreamAlias("TUNNEL_SUBDIVISION_SURFACE") TUNNEL_SUBDIVISION_SURFACE,
    @XStreamAlias("TUNNEL_REDUCED_SURFACE") TUNNEL_REDUCED_SURFACE,
}
