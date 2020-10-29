package cz.caver.nma.properties;

import cz.caver.nma.NMADataItem;
import cz.caver.nma.model.NMA;
import cz.caver.visualization.properties.CategoricalProperty_OLD;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * The NMA mode property.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class ModePhaseProperty extends CategoricalProperty_OLD<NMADataItem> {

    /**
     * Constructs a NMA mode property.
     */
    public ModePhaseProperty() {
        super();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String computeValue(NMADataItem item) {
        List<Integer> returnList = new ArrayList<>();
        Iterator<NMA> it2 = item.getModeCombination().getNmalist().iterator();
        Iterator<Float> it3 = item.getModeCombination().getPhases().iterator();
        while (it2.hasNext() && it3.hasNext()) {
            if (Math.signum(it3.next()) == -1) {
                returnList.add(-1 * (it2.next().getNumber() + 1));
            } else {
                returnList.add(it2.next().getNumber() + 1);
            }
        }
        return returnList.toString();
    }

}
