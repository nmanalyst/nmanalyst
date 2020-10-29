package cz.caver.visualization.dataitem;

import cz.caver.visualization.dataitem.interfaces.IStringDataItem;

/**
 * The default implementation of {@link IStringDataItem} interface using {@link DefaultDataItem_OLD}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class DefaultStringDataItem extends DefaultDataItem_OLD implements IStringDataItem {

    /**
     * The data item value.
     */
    private String value;

     /**
     * Constructs a new string data item with the specified value.
     *
     * @param value the data item value
     */
    public DefaultStringDataItem(double value) {
        this(String.valueOf(value));
    }
    
    /**
     * Constructs a new string data item with the specified value.
     *
     * @param value the data item value
     */
    public DefaultStringDataItem(String value) {
        this.value = value;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getName() {
        return value;
    }

}
