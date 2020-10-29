package cz.caver.visualization.matrix;

import cz.caver.visualization.properties.PropertyValue_OLD;
import java.util.List;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.dataset.IDataset;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;

/**
 * Any dataset implementing this interface can be visualized using a matrix.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @param <T> the type of data items stored in this dataset
 */
public interface IMatrixDataset<T extends IDataItem_OLD> extends IDataset<T> {

    List<PropertyValue_OLD> getRowKeys();
    PropertyValue_OLD getRowKey(T item);
    IDataItem_OLD getRowKeyDataItem(PropertyValue_OLD value);
    
    
    List<PropertyValue_OLD> getColumnKeys();
    PropertyValue_OLD getColumnKey(T item);
    IDataItem_OLD getColumnKeyDataItem(PropertyValue_OLD value);
    
    GenericProperty getXProperty();
    GenericProperty getYProperty();
    GenericProperty getZProperty();
    
    T getPair(PropertyValue_OLD rowKey, PropertyValue_OLD columnKey);
}
