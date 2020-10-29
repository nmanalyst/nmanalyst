package cz.caver.tunnelgraph.types;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class GraphTypeItem {

    private GraphType type;
    private String label;

    public GraphTypeItem(GraphType type, String label) {
        this.type = type;
        this.label = label;
    }

    public GraphType getType() {
        return this.type;
    }

    public String getLabel() {
        return this.label;
    }

    @Override
    public String toString() {
        return this.getLabel();
    }
    
}
