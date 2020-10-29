package com.caversoft.tunnel.controller;

/**
 *
 * @author radrr
 */
public interface TunnelGraphSelectionListener {

    void tunnelAddedToGraph(TunnelEvent evt);

    void tunnelRemovedFromGraph(TunnelEvent evt);
}
