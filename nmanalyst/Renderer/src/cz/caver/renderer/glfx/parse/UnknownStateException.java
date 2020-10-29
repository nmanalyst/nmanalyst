package cz.caver.renderer.glfx.parse;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class UnknownStateException extends Exception {

    public UnknownStateException(Element.Identifier name) {
        super("unknown state " + name.getString());
    }
    
}
