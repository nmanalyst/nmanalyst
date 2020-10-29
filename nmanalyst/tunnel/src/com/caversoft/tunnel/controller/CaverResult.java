package com.caversoft.tunnel.controller;

import com.caversoft.tunnel.model.TunnelResult;

/**
 * TODO comment
 */
public class CaverResult {
    
    private TunnelResult tunnelResult;
    private boolean surroundingResiduesComputed;

    public CaverResult(TunnelResult tunnelResult, boolean surroundingResiduesComputed) {
        this.tunnelResult = tunnelResult;
        this.surroundingResiduesComputed = surroundingResiduesComputed;
    }

    public TunnelResult getTunnelResult() {
        return tunnelResult;
    }

    public boolean isSurroundingResiduesComputed() {
        return surroundingResiduesComputed;
    }
    
}
