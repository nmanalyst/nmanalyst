package cz.caver.visualization.newAPI.properties.values;

/**
 * The definition of a donor and acceptor property values.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class DonnorAcceptorValue extends CategoricalValue {

    /**
     * The default value specifying that an element is a donor.
     */
    public final static DonnorAcceptorValue DONOR = new DonnorAcceptorValue("Donnor");
    /**
     * The default value specifying that an element is an acceptor.
     */
    public final static DonnorAcceptorValue ACCEPTOR = new DonnorAcceptorValue("Acceptor");
    /**
     * The default value specifying that an element is both donor and acceptor.
     */
    public final static DonnorAcceptorValue ACCEPTOR_AND_DONOR = new DonnorAcceptorValue("Acc. & Don.");
    /**
     * The default value specifying that an element is not donor nor acceptor.
     */
    public final static DonnorAcceptorValue NONE = new DonnorAcceptorValue("None");

    /**
     * Constructs a new {@link DonnorAcceptorValue} that represents a specific string value.
     *
     * @param value the value represented by this property value
     */
    public DonnorAcceptorValue(String value) {
        super(value);
    }

}
