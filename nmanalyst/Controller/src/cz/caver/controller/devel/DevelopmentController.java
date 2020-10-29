package cz.caver.controller.devel;

import java.util.ArrayList;
import java.util.List;
import javax.vecmath.Vector3f;
import org.openide.util.lookup.ServiceProvider;

/**
 * Manages currently used binding site and performs tunnel computation.
 */
@ServiceProvider(service = DevelopmentController.class)
public class DevelopmentController {

    
    private Vector3f centerPointPosition = new Vector3f();
    private List<CenterPointEventListener> centerPointsEventListeners = new ArrayList<>();
    
    public DevelopmentController() {
       
    }

    public void setCenterPointPosition(Vector3f position) {
        this.centerPointPosition = position;
        
        for(CenterPointEventListener listener : this.centerPointsEventListeners) {
            listener.centerPointChanged(new CenterPointEvent(this, position));
        }
    }
    
    public Vector3f getCenterPointPosition() {
        return this.centerPointPosition;
    }
    
    public void addCenterPositionChangedListener(CenterPointEventListener el) {
        centerPointsEventListeners.add(el);
    }
}
