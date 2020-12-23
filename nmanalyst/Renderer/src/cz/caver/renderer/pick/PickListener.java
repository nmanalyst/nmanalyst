package cz.caver.renderer.pick;

/**
 * TODO comment
 * 
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface PickListener {

    void pickModeChanged(PickMode mode);
    
    void itemPicked(PickResult result);
    
}
