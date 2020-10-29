package cz.caver.visualization.tunnel.properties;

import com.caversoft.tunnel.util.TunnelUtils;
import cz.caver.visualization.dataitem.interfaces.ITunnelDataItem;
import cz.caver.visualization.properties.CategoricalProperty_OLD;

/**
 * The definition of a tunnel ID property for {@link ITunnelDataItem}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class TunnelIDProperty extends CategoricalProperty_OLD<ITunnelDataItem> {

    /**
     * Constructs a new residue ranking property with default values.
     */
    public TunnelIDProperty() {
        this.priority = 0; // higher priority the better but default is Integer.MIN_VALUE and we want always sort by tunnel ID first
    }

    /**
     * {@inheritDoc}
     * <p>
     * The tunnel ID is simply obtained from the data item.
     */
    @Override
    public String computeValue(ITunnelDataItem dataItem) {
        String value = String.valueOf(dataItem.getTunnel().getName());
        if (!getPossibleValues().contains(value)) {
            addValue(value, TunnelUtils.getColor(dataItem.getTunnel()));
        }
        return value;
    }
}
