package cz.caver.renderer.glfx.parse;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class InterfaceElement extends Element {
    
    private Identifier name;
    private Block source;

    public InterfaceElement(int line) {
        super(line);
    }

    public Identifier getName() {
        return name;
    }

    public void setName(Identifier name) {
        this.name = name;
    }

    public Block getSource() {
        return source;
    }

    public void setSource(Block source) {
        this.source = source;
    }
    
}
