package cz.caver.workspace;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public enum Priority {
    
    LOW(-1),
    NORMAL(0),
    HIGH(1);
    
    private int value;
    
    private Priority(int value) {
        this.value = value;
    }

    public int getValue() {
        return value;
    }
    
}
