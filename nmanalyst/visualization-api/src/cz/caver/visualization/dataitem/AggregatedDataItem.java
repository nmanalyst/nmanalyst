package cz.caver.visualization.dataitem;

import java.util.HashMap;
import java.util.Map;
import cz.caver.visualization.properties.CategoricalProperty_OLD;
import cz.caver.visualization.properties.PropertyController_OLD;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.visitlab.visualization.data.aggregation.EAggregationMethod;
import static cz.visitlab.visualization.data.aggregation.EAggregationMethod.MEAN;
import cz.visitlab.visualization.properties.PropertyID;

/**
 * The data item representing several merged data items that can be rendered at once. The class is internally using a dataset.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @param <T> the type of data item stored in this data set
 */
public class AggregatedDataItem<T extends DefaultDataItem_OLD> extends DatasetDataItem<T> {

    /**
     * The aggregation method for this dataset.
     */
    EAggregationMethod aggregationMethod = EAggregationMethod.MEAN; // currently only this one is supported
    private boolean merged = false;

    /**
     * Constructs an empty data item that is not merging anything yet.
     */
    public AggregatedDataItem() {
        super(PropertyID.NUMBER_OF_MERGED_ITEMS);
    }

    /**
     * {@inheritDoc}
     * <p>
     * The color is computed as an average color from all merged items.
     * <p>
     * TODO: Currently using linear interpolation in RBG
     *
     * @throws IllegalArgumentException if {@code propertyID} or {@code dataset} is {@code null}
     * @throws UnsupportedOperationException if (@code property) is not instance of either {@link QuantitativeProperty} or {@link CategoricalProperty}
     */
    /*@Override
    public Color getColor(IPropertyID propertyID, AbstractVisDataset<? extends IDataItem> dataset) throws IllegalArgumentException, UnsupportedOperationException {
        CodeUtils.checkNull(propertyID, "propertyID");
        CodeUtils.checkNull(dataset, "dataset");

        float r = 0, g = 0, b = 0, s = 0;
        for (T item : getDataItems()) {
            Color color = item.getColor(propertyID, dataset);
            r += color.getR();
            g += color.getG();
            b += color.getB();
            s++;
        }

        return new Color(r / s, g / s, b / s);
    }*/
    /**
     * {@inheritDoc}
     * <p>
     * TODO detailed description
     */
    @Override
    public boolean addDataItem(T item, boolean updateAndNotify) {
        boolean result = super.addDataItem(item, updateAndNotify);
        for (QuantitativeProperty_OLD<IDataItem_OLD> property : item.getQuantitativeProperties()) {
            this.quantitativeProperties.put(property, null);
        }
        for (CategoricalProperty_OLD<IDataItem_OLD> property : item.getCategoricalProperties()) {
            this.categoricalProperties.put(property, null);
        }
        return result;
    }

    /**
     * {@inheritDoc}
     * <p>
     * TODO detailed description
     */
    @Override
    public double getPropertyValue(QuantitativeProperty_OLD<IDataItem_OLD> property) {
        if (PropertyController_OLD.getDefault().getIdentifier(property) == PropertyID.NUMBER_OF_MERGED_ITEMS) {
            return super.getPropertyValue(property);
        }

        switch (this.aggregationMethod) {
            case MEAN:
                double value = 0;
                for (T item : getDataItems()) {
                    value = item.getPropertyValue(property);
                }
                return value / size();
        }
        throw new UnsupportedOperationException("Aggregation method not yet implemented!");
    }

    /**
     * {@inheritDoc}
     * <p>
     * TODO detailed description
     */
    @Override
    public String getPropertyValue(CategoricalProperty_OLD<IDataItem_OLD> property) throws IllegalArgumentException {
        if (PropertyController_OLD.getDefault().getIdentifier(property) == PropertyID.NUMBER_OF_MERGED_ITEMS) {
            return super.getPropertyValue(property);
        }

        switch (this.aggregationMethod) {
            case MEAN:
                Map<String, Integer> counts = new HashMap<>();
                for (T item : getDataItems()) {
                    String value = item.getPropertyValue(property);
                    counts.put(value, counts.containsKey(value) ? counts.get(value) + 1 : 1);
                }
                if (counts.size() == 1) {
                    return counts.keySet().iterator().next();
                }
                return counts.keySet().toString();
        }
        throw new UnsupportedOperationException("Aggregation method not yet implemented!");
    }

    /**
     * {@inheritDoc}
     * <p>
     * This method also forwards the call to all merged data items.
     *
     * @return {@code true} if the visibility flag of this data item or any of the merged data items was modified
     */
    @Override
    public boolean setVisibility(boolean visible) {
        boolean result = super.setVisibility(visible);

        for (T item : getDataItems()) {
            result = item.setVisibility(visible) || result;
        }

        return result;
    }

    /**
     * {@inheritDoc}
     * <p>
     * This method also forwards the call to all merged data items.
     *
     * @return {@code true} if the selected flag of this data item or any of the merged data items was modified
     */
    @Override
    public boolean setSelection(boolean selected) {
        boolean result = super.setSelection(selected);

        for (T item : getDataItems()) {
            result = item.setSelection(selected) || result;
        }

        return result;
    }

    /**
     * {@inheritDoc}
     * <p>
     * This method also forwards the call to all merged data items.
     *
     * @return {@code true} if the selected flag of this data item or any of the merged data items was modified
     */
    @Override
    public boolean setSelected(boolean selected, boolean suppressSelectionEvents) {
        boolean result = super.setSelected(selected, suppressSelectionEvents);

        for (T item : getDataItems()) {
            result = item.setSelected(selected, suppressSelectionEvents) || result;
        }

        return result;
    }

    /**
     * {@inheritDoc}
     * <p>
     * This method also forwards the call to all merged data items.
     */
    @Override
    public void toggleSelect() {
        super.toggleSelect();

        for (T item : getDataItems()) {
            item.toggleSelect();
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * TODO detailed description
     */
    @Override
    public String getToolTipText() {
        StringBuilder sb = new StringBuilder("Merged Items: <BR>");
        for (T item : getDataItems()) {
            sb.append("#").append(item.getDataItemID()).append("<BR>");
        }
        sb.setLength(sb.length() - 1);

        sb.append("<HR>").append(super.getToolTipText());

        return sb.toString();
    }

    /**
     * Returns a current value of the {@code merged} flag. If {@code true} the data item should be depicted ungrouped.
     *
     * @return the current value of merged flag
     */
    public boolean isMerged() {
        return merged;
    }

    /**
     * Sets a new value for the {@code merged} flag - {@code true} means that the data item should be visualized ungrouped.
     *
     * @param merged the new value of the merged flag to be set
     */
    public void setIsMerged(boolean merged) {
        this.merged = merged;
    }

}
