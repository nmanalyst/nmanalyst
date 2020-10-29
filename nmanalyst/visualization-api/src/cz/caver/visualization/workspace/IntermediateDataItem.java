package cz.caver.visualization.workspace;

import java.util.HashMap;
import java.util.Map;
import cz.caver.visualization.properties.CategoricalProperty_OLD;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;

public class IntermediateDataItem {

    public Map<GenericProperty, String> properties = new HashMap<>();
    public Map<String, String> extra = new HashMap<>();

    public double getValue(QuantitativeProperty_OLD<IDataItem_OLD> property) {
        if (!properties.containsKey(property)) {
            throw new IllegalStateException("The intermediate data item representation does not contain the given property ('" + property.getName() + "')");
        }
        return Double.parseDouble(properties.get(property));
    }

    public String getValue(CategoricalProperty_OLD<IDataItem_OLD> property) {
        if (!properties.containsKey(property)) {
            throw new IllegalStateException("The intermediate data item representation does not contain the given property ('" + property.getName() + "')");
        }
        return properties.get(property);
    }

}
