package cz.caver.nma.properties;

import com.caversoft.log.Log;
import cz.caver.nma.NMADataItem;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;

/**
 * The NMA amplitude property.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class SphereIdProperty extends QuantitativeProperty_OLD<NMADataItem> {

    private static final Log LOG = new Log(SphereIdProperty.class);

    /**
     * Constructs a NMA amplitude property.
     */
    public SphereIdProperty() {
        super();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double computeValue(NMADataItem item) {
        int cachedId = item.getSphereId();  // No-arg version
        
        if (cachedId >= 0) {
            return (double) cachedId;
        }

        LOG.warn("DIAGNOSTIC: SphereIdProperty falling back to dynamic calculation!");
        if (item.getMode() != null && item.getMode().getStructure() != null) {
            return item.getSphereId(item.getMode().getStructure());
        }

        return -1d;
    }
}
