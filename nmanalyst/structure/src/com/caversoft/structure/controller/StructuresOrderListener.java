package com.caversoft.structure.controller;

/**
 * Interface representing a component which is able to listen and react to
 * a change in structures order.
 */
public interface StructuresOrderListener {
    
    /**
     * Represents a reaction on a controllable structure change.
     *
     * @param e event that carries changed controllable structure
     */
    void structuresOrderChanged(StructuresEvent e);
}
