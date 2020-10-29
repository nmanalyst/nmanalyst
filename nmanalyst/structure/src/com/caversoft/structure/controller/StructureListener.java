package com.caversoft.structure.controller;

/**
 * Interface representing a component which is able to listen and react to
 * controllable structure events.
 */
public interface StructureListener {

    /**
     * Represents a reaction on a controllable structure addition.
     *
     * @param e event that carries added controllable structure
     */
    void structureAdded(StructureEvent e);

    /**
     * Represents a reaction on a controllable structure removal.
     *
     * @param e event that carries removed controllable structure
     */
    void structureRemoved(StructureEvent e);

    /**
     * Represents a reaction on a controllable structure change.
     *
     * @param e event that carries changed controllable structure
     */
    void structureChanged(StructureEvent e);
}
