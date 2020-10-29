package com.caversoft.tunnel.controller;

/**
 * Interface representing a component which is able to listen and tunnel events.
 */
public interface TunnelListener {

    /**
     * Represents a reaction on a tunnel computation algorithm output.
     *
     * @param e event
     */
    public void tunnelResultAdded(TunnelEvent e);

    /**
     * Represents a reaction on tunnel computation result removal.
     *
     * @param e event
     */
    public void tunnelResultRemoved(TunnelEvent e);

    /**
     * Represents a reaction on single tunel removal.
     *
     * @param e event
     */
    public void tunnelRemoved(TunnelEvent e);

    /**
     * Represents a reaction on tunnel activity change.
     *
     * @param e event
     */
    public void activeTunnelsChanged(TunnelEvent e);
    
    public void activeTunnelSetsChanged();
    
    /**
     * Reaction when TunnelResult is updated.
     * @param e 
     */
    public void refreshTunnelResultEvent(TunnelEvent e);
}
