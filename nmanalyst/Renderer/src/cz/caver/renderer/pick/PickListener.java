package cz.caver.renderer.pick;

/**
 * TODO comment
 * 
 * @author Jan Byška <author01@nmanalyst.invalid>
 */
public interface PickListener {

    void pickModeChanged(PickMode mode);
    
    void itemPicked(PickResult result);
    
}
