package cz.caver.nma.properties;

import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataItem;
import cz.caver.nma.model.NMA;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;
import java.util.LinkedHashMap;

/**
 * The NMA mode property.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class NormalModeRankProperty extends QuantitativeProperty_OLD<NMADataItem> {

    /**
     * Constructs a NMA mode property.
     */
    public NormalModeRankProperty() {
        super(new com.caversoft.color.Color(255, 237, 160), new com.caversoft.color.Color(240, 59, 32));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double computeValue(NMADataItem item) {

        LinkedHashMap<NMA, Double> map = null;
        if (NMAController.getDefault().isSortingByAverageOverlap()) {
            map = NMAController.getDefault().getReturnSortedMapByStruct(NMAController.getDefault().getSelectedStructure());
        } else {
            map = NMAController.getDefault().getReturnSortedMapSingleModeMapByStruct(NMAController.getDefault().getSelectedStructure());
        }

        if (item.getMode() != null && map != null) {
            return NMAController.getDefault().getReturnSortedMapByStruct(NMAController.getDefault().getSelectedStructure()).get(item.getMode());
        }
        return 0;
    }

}
