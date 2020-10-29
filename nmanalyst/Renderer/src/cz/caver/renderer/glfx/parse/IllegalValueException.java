package cz.caver.renderer.glfx.parse;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class IllegalValueException extends Exception {

    public IllegalValueException(StateElement.Type type, ValueElement value) {
        super("value " + value + " is illegal for state " + type.getName());
    }
    
    public IllegalValueException(StateElement.Type type, ValueElement.Vector value) {
        super("value " + value + " is illegal for state " + type.getName());
    }
    
    public IllegalValueException(StateElement.Type type, ValueElement.Structure value) {
        super("value " + value + " is illegal for state " + type.getName());
    }
    
}
