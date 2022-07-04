package cz.caver.nma;

import cz.caver.nma.model.NMA;
import cz.caver.nma.properties.NMAPropertyID;
import cz.caver.visualization.dataitem.DefaultStringDataItem;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.matrix.DefaultMatrixDataset;
import cz.caver.visualization.matrix.IMatrixDataset;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.PropertyController_OLD;
import cz.caver.visualization.properties.PropertyValue_OLD;
import java.util.AbstractMap;
import java.util.AbstractMap.SimpleEntry;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.vecmath.Vector4f;
import lombok.NonNull;
import org.jfree.data.DomainOrder;
import org.jfree.data.xy.XYZDataset;
import org.openide.util.Lookup;

/**
 *
 * @author pierreb
 */
public class NMADataset extends DefaultMatrixDataset<NMADataItem> implements XYZDataset, IMatrixDataset<NMADataItem> {

    private Map<AbstractMap.SimpleEntry<List<NMA>, Double>, NMADataItem> lookup = new HashMap<>();
    private Map<AbstractMap.SimpleEntry<List<NMA>, Vector4f>, NMADataItem> lookupSphere = new HashMap<>();

    private HashMap<String, DefaultStringDataItem> rowItems = new HashMap<>();

    private final NMAController nmaController = Lookup.getDefault().lookup(NMAController.class);
    /**
     * Constructs an empty dataset.
     */
    public NMADataset() {
        this(new ArrayList<NMADataItem>());
    }

    @Override
    public boolean addDataItem(NMADataItem item, boolean updateAndNotify) {
        boolean result = super.addDataItem(item, updateAndNotify);
        if (NMAController.getDefault().getBoolSR()) {
            SimpleEntry<List<NMA>, Vector4f> test = new SimpleEntry(item.getMode(), item.getSphere());
            if (!lookupSphere.containsKey(test)) {
                // add new
                lookupSphere.put(test, item);
            }
        } else {
            SimpleEntry<List<NMA>, Double> test = new SimpleEntry(item.getMode(), item.getAmplitude());
            if (!lookup.containsKey(test)) {
                // add new
                lookup.put(test, item);
            }
        }
        return result;
    }

    /**
     * Constructs a new dataset from a specified collection of data items.
     *
     * @param data the collection of data items that will be stored in this
     * dataset
     *
     * @throws IllegalArgumentException if {@code data} is {@code null}
     */
    public NMADataset(@NonNull Collection<NMADataItem> data) throws IllegalArgumentException {
        super(data);
//        nmaController.registerListener(this);
    }

    public NMADataItem getDataItem(List<NMA> mode, double amplitude) {
        SimpleEntry<List<NMA>, Double> test = new SimpleEntry(mode, amplitude);
        return lookup.get(test);
    }

    public NMADataItem getDataItem(List<NMA> mode, Vector4f sphere) {
        SimpleEntry<List<NMA>, Vector4f> test = new SimpleEntry(mode, sphere);
        return lookupSphere.get(test);
    }

    @Override
    public DomainOrder getDomainOrder() {
        return DomainOrder.ASCENDING;
    }

    @Override
    public int getItemCount(int series) {
        return this.size();
    }

    @Override
    public Number getX(int series, int item) {
        return getXValue(series, item);
    }

    @Override
    public Number getY(int series, int item) {
        return getYValue(series, item);
    }

    @Override
    public Number getZ(int series, int item) {
        return getZValue(series, item);
    }

    @Override
    public double getXValue(int series, int item) {
        return getDataItem(item).mode.getInternalId();
    }

    @Override
    public double getYValue(int series, int item) {
        if (NMAController.getDefault().getBoolSR()) {
            return NMAController.getDefault().getActiveTunnelByStruct(nmaController.getSelectedStructure()).getTunnelSnapshotById(0).getSpheres().indexOf(getDataItem(item).sphere);
        } else {
            return getDataItem(item).amplitude;
        }
    }

    @Override
    public double getZValue(int series, int item) {
        return getDataItem(item).getPropertyValue(nmaController.getSelGenericPropByStruct(nmaController.getSelectedStructure())).doubleValue();
    }

    @Override
    public int getSeriesCount() {
        return 1;
    }

    @Override
    public Comparable getSeriesKey(int series) {
        return series;
    }

    @Override
    public int indexOf(Comparable seriesKey) {
        return (int) seriesKey;
    }

    @Override
    public GenericProperty getXProperty() {
        return PropertyController_OLD.getDefault().getProperty(NMAPropertyID.MODE);
    }

    @Override
    public GenericProperty getYProperty() {
        if (NMAController.getDefault().getBoolSR()) {
            return PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_ID);
        } else {
            return PropertyController_OLD.getDefault().getProperty(NMAPropertyID.AMPLITUDE);
        }
    }

    @Override
    public GenericProperty getZProperty() {
        return nmaController.getSelGenericPropByStruct(nmaController.getSelectedStructure());
    }

    @Override
    public IDataItem_OLD getRowKeyDataItem(PropertyValue_OLD value) {
        if (!rowItems.containsKey(value.stringValue())) {
            rowItems.put(value.stringValue(), new DefaultStringDataItem(value.stringValue()));
        }
        return rowItems.get(value.stringValue());
    }

    @Override
    public IDataItem_OLD getColumnKeyDataItem(PropertyValue_OLD value) {
        if (value.stringValue().contains("Mode#")) {
            for (NMA mode : NMAController.getNmaListByStruct(NMAController.getDefault().getSelectedStructure())) {
                if (String.format("%s", mode.getName()).equals(value.stringValue())) {
                    return mode;
                }
            }
        } else if (NMAController.getNmaListByStruct(nmaController.getSelectedStructure()) != null){
            for (NMA mode : NMAController.getNmaListByStruct(nmaController.getSelectedStructure())) {
                if (Double.valueOf(Double.parseDouble(String.format("%s", mode.getName()).replace("Mode#", ""))- 1d)
                        .equals(value.doubleValue())) {
                    return mode;
                }
            }
        }
        return super.getColumnKeyDataItem(value);
    }

    @Override
    public List<PropertyValue_OLD> getColumnKeys() {
        Set<PropertyValue_OLD> values = new HashSet<>();
        for (NMADataItem item : getVisibleItems()) {
            values.add(getColumnKey(item));
        }

        // coded radio button.
        boolean order = NMAController.getDefault().isSorting();

        List<PropertyValue_OLD> result = new ArrayList(values);
        result.sort(new Comparator<PropertyValue_OLD>() {
            @Override
            public int compare(PropertyValue_OLD prop1, PropertyValue_OLD prop2) {

                LinkedHashMap<NMA, Double> map = null;
                if (NMAController.getDefault().isSortingByAverageOverlap()) {
                    map = NMAController.getDefault().getReturnSortedMapByStruct(NMAController.getDefault().getSelectedStructure());
                } else {
                    map = NMAController.getDefault().getReturnSortedMapSingleModeMapByStruct(NMAController.getDefault().getSelectedStructure());
                }

                if (order && map != null && getColumnKeyDataItem(prop1) instanceof NMA && getColumnKeyDataItem(prop2) instanceof NMA) {
                    NMA nma1 = (NMA) getColumnKeyDataItem(prop1);
                    NMA nma2 = (NMA) getColumnKeyDataItem(prop2);

                    double v1 = Double.POSITIVE_INFINITY;
                    double v2 = Double.POSITIVE_INFINITY;
                    if (map.containsKey(nma1)) {
                        v1 = Math.abs(map.get(nma1));
                    }
                    if (map.containsKey(nma2)) {
                        v2 = Math.abs(map.get(nma2));
                    }

                    return Double.compare(v2, v1);
                } else {
                    if (prop1.stringValue().contains("Mode#") && prop2.stringValue().contains("Mode#")) {
                        // we use mode numbers if we can
                        String value1 = prop1.stringValue().replace("Mode#", "");
                        String value2 = prop2.stringValue().replace("Mode#", "");
                        return Integer.valueOf(value1).compareTo(Integer.valueOf(value2));
                    } else {
                        // otherwise we use the whole string (for combinations)
                        return prop1.doubleValue().compareTo(prop2.doubleValue());
                    }
                }
            }

        });

        return result;
    }

}
