package cz.caver.renderer.strategy.deprecated;

import com.caversoft.color.ColorController;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.tunnel.color.TunnelColoringGroup;
import cz.caver.controller.algorithm.lsms.LevelSetSurfaceMode;
import cz.caver.renderer.util.levelsetsurf.DetailedTunnelIDAnalyzer;
import cz.caver.renderer.util.levelsetsurf.LSMSurfaceManager;

/**
 * Strategy for rendering detailed channel's surface. It does exactly the same
 * thing as channel surface strategy, but calculates the surface using other
 * data and call's the LSMS algorithm in slightly modyfied "TUNNEL" mode.
 *
 * @author Matúš
 * 
 * @deprecated Not ported to modern GL yet.
 */
@Deprecated
public class TunnelDetailedStrategy extends TunnelSurfaceStrategy {

    public static final float DIST_RANGE = 7f;
    public static final float MAX_PROBE_SIZE = 0.2f;

    public TunnelDetailedStrategy(int subdivision, int smoothness, final boolean outerSurface) {
        super(outerSurface);
        surfaceManager = new LSMSurfaceManager<>(LevelSetSurfaceMode.TUNNEL, subdivision, smoothness, subdivision / 3);
        surfaceManager.setAdapter(new DetailedTunnelIDAnalyzer());
        registerColorable(TunnelColoringGroup.SURFACE, ColoringGlobalType.TUNNEL);
    }
}
