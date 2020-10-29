package cz.caver.renderer.pick;

/**
 * TODO redesign, comment
 * 
 * @author <a href="author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class PickResult {
    
    public static final int NOTHING = 0;
    public static final int ATOM = 1;
    public static final int TUNNEL = 2;
    
    private int type = NOTHING;
    private Object item;
    private int index = -1;

    public int getType() {
        return type;
    }

    void setType(int type) {
        this.type = type;
    }
    
    public Object getItem() {
        return item;
    }
    
    void setItem(Object item) {
        this.item = item;
    }

    public int getIndex() {
        return index;
    }
    
    void setIndex(int index) {
        this.index = index;
    }
    
}
