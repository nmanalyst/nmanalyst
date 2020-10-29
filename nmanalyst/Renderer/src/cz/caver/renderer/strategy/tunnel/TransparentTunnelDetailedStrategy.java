package cz.caver.renderer.strategy.tunnel;

import cz.caver.controller.algorithm.lsms.LevelSetSurfaceMode;
import cz.caver.renderer.util.levelsetsurf.DetailedTunnelIDAnalyzer;
import cz.caver.renderer.util.levelsetsurf.LSMSurfaceManager;

/**
 * Strategy for rendering detailed channel's surface. It does exactly the same
 * thing as channel surface strategy, but calculates the surface using other
 * data and call's the LSMS algorithm in slightly modified "TUNNEL" mode.
 *
 * @author Matúš
 */
public class TransparentTunnelDetailedStrategy extends TransparentTunnelSurfaceStrategy {

    public TransparentTunnelDetailedStrategy(int subdivision, int smoothness, boolean outerSurface) {
        super(outerSurface);
        surfaceManager = new LSMSurfaceManager<>(LevelSetSurfaceMode.TUNNEL, subdivision, smoothness, subdivision / 3);
        surfaceManager.setAdapter(new DetailedTunnelIDAnalyzer());
    }
    
}
