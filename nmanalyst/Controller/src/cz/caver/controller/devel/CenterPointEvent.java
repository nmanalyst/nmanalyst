package cz.caver.controller.devel;

import com.caversoft.sites.Site;
import java.util.EventObject;
import javax.vecmath.Vector3f;

/** Representation of an event related to a binding site. */
public class CenterPointEvent extends EventObject {

    /** Binding site, to which the occured event relates. */
    private Vector3f centerPoint;

    public CenterPointEvent(Object source, Vector3f bindingSite) {
        super(source);
        this.centerPoint = bindingSite;
    }

    public Vector3f getCenterPoint() {
        return this.centerPoint;
    }
}
