package cz.caver.nma;

import com.caversoft.structure.Structure;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.properties.NMAPropertyID;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.PropertyController_OLD;
import cz.caver.visualization.properties.PropertyValue_OLD;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 *
 * @author pierreb
 */
public class NMACombinationDataset extends NMADataset {

    public NMACombinationDataset() {
        super();
    }

    @Override
    public GenericProperty getXProperty() {
        return PropertyController_OLD.getDefault().getProperty(NMAPropertyID.PHASE);
    }

    @Override
    public GenericProperty getYProperty() {
        return PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_ID);
    }

    @Override
    public GenericProperty getZProperty() {
        NMAController controller = NMAController.getDefault();
        return controller.getSelGenericPropCombinedByStruct(controller.getSelectedStructure());
    }

    @Override
    public IDataItem_OLD getColumnKeyDataItem(PropertyValue_OLD value) {
        Structure structure = NMAController.getDefault().getSelectedStructure();
        if (structure == null){
            return super.getColumnKeyDataItem(value);
        }
        
        for (NMACombination modeComb : NMAController.getNMACombinationListByStruct(structure)) {
            List<Integer> returnList = new ArrayList<>();
            Iterator<NMA> it2 = modeComb.getNmaSet().iterator();
            Iterator<Float> it3 = modeComb.getPhases().iterator();
            while (it2.hasNext() && it3.hasNext()) {
                if (Math.signum(it3.next()) == -1) {
                    returnList.add(-1 * (it2.next().getNumber() + 1));
                } else {
                    returnList.add(it2.next().getNumber() + 1);
                }
            }
            if (String.format("%s", returnList.toString()).equals(value.stringValue())) {
                return modeComb;
            }
        }
        return super.getColumnKeyDataItem(value); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public IDataItem_OLD getRowKeyDataItem(PropertyValue_OLD value) {

        // LOG
        return super.getRowKeyDataItem(value);
    }

    @Override
    public NMADataItem getPair(PropertyValue_OLD rowKey, PropertyValue_OLD columnKey) {
        return super.getPair(rowKey, columnKey); //To change body of generated methods, choose Tools | Templates.
    }

}
