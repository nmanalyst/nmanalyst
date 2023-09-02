package cz.caver.nma.properties;

import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataItem;
import cz.caver.nma.model.NMA;
import java.util.LinkedHashMap;
import org.openide.util.Lookup;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;

public class NormalModeRankProperty extends QuantitativeProperty_OLD<NMADataItem> {

    private NMAController nmaController;

    public NormalModeRankProperty() {
        super(new com.caversoft.color.Color(255, 237, 160), new com.caversoft.color.Color(240, 59, 32));
    }

    // In NormalModeRankProperty.java
    private NMAController getNMAController() {
        if (nmaController == null) {
            nmaController = Lookup.getDefault().lookup(NMAController.class);
        }
        return nmaController;
    }
// And replace all 'nmaController' usage with 'getNMAController()'.

    @Override
    public double computeValue(NMADataItem item) {
        LinkedHashMap<NMA, Double> map = getSortedMap();
        if (itemHasMode(item, map)) {
            return map.get(item.getMode());
        }
        return 0;
    }

    private LinkedHashMap<NMA, Double> getSortedMap() {
        return getNMAController().isSortingByAverageOverlap()
                ? getNMAController().getReturnSortedMapByStruct(getNMAController().getSelectedStructure())
                : getNMAController().getReturnSortedMapSingleModeMapByStruct(getNMAController().getSelectedStructure());
    }

    private boolean itemHasMode(NMADataItem item, LinkedHashMap<NMA, Double> map) {
        return item.getMode() != null && map != null && map.containsKey(item.getMode());
    }
}
