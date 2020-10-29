package cz.caver.controller.gizmo;

/**
 * Interface representing a component which is able to listen gizmo
 * changes.
 */
public interface GizmoEventListener {

    /**
     * Represents a reaction on change of a gizmo.
     *
     * @param e event
     */
    public void gizmoChanged(GizmoEvent e);
}
