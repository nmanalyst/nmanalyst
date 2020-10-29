package cz.caver.controller.gizmo;

import java.util.EventObject;

/**
 * Representation of an event related to clip plane.
 */
public class GizmoEvent extends EventObject {

    public Gizmo getGizmo() {
        return (Gizmo)this.source;
    }

    public GizmoEvent(Object source) {
        super(source);
    }    
}
