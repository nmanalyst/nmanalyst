package cz.caver.tunnelgraph.tunneldata;

import com.caversoft.log.Log;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import org.jfree.data.xy.XYSeriesCollection;

/**
 *
 * @author Libor Vaněk <author23@nmanalyst.invalid>
 */
public class TunnelDataSetCollection {

    private Set<TunnelDataSetCollectionListener> listeners = new HashSet<TunnelDataSetCollectionListener>();
    private List<TunnelDataSet> dataSets = new ArrayList<TunnelDataSet>();
    private final static Log LOGGER = new Log(TunnelDataSetCollection.class.getName());
    private final String collectionKey;

    public TunnelDataSetCollection(String key) {
        this.collectionKey = key;
    }

    public void addDataSet(TunnelDataSet dataSet) {
        dataSets.add(dataSet);
        int id = dataSets.size() - 1;
        LOGGER.info("Dataset '" + dataSet.toString() + "' [" + id + "] added to collection '" + collectionKey + "'.");
        fireDataSetAdded(dataSet, id);
    }

    public void replaceDataSet(TunnelDataSet dataSet, int id) {
        if (id < 0 || id >= dataSets.size()) {
            throw new IndexOutOfBoundsException("Data set index out of bounds.");
        }

        XYSeriesCollection data = dataSet.getSeriesCollection();
        TunnelDataSet oldDataSet = getDataSet(id);
        if (data.getSeriesCount() == oldDataSet.getSeriesCount()) {
            Comparable<?> key;
            Comparable<?> keyOld;
            for (int i = 0; i < oldDataSet.getSeriesCount(); i++) {
                key = data.getSeriesKey(i);
                keyOld = oldDataSet.getSeriesCollection().getSeriesKey(i);
                dataSet.setVisibility(key, oldDataSet.isVisible(keyOld));
            }
        }

        dataSets.remove(id);
        dataSets.add(id, dataSet);
        LOGGER.info("Dataset at index " + id + " replaced by '" + dataSet.toString() + "' in collection '" + collectionKey + "'.");
        fireDataSetChanged(dataSet, id);
    }

    public TunnelDataSet getDataSet(int id) {
        if (id < 0 || id >= dataSets.size()) {
            throw new IndexOutOfBoundsException("Data set index out of bounds.");
        }

        return dataSets.get(id);
    }

    public void removeDataSet(TunnelDataSet dataSet) {
        int index = dataSets.indexOf(dataSet);
        if (index < 0) {
            throw new IndexOutOfBoundsException("Data was not found in the collection.");
        }

        removeDataSet(index);
    }

    public void removeAllDataSets() {
        Iterator<TunnelDataSet> dataSetIter = dataSets.iterator();
        while (dataSetIter.hasNext()) {
            TunnelDataSet datSet = dataSetIter.next();
            dataSetIter.remove();
            fireDataSetRemoved(datSet, 0);
        }
    }

    public void removeDataSet(int id) {
        if (id < 0 || id >= dataSets.size()) {
            throw new IndexOutOfBoundsException("Data set index out of bounds.");
        }

        LOGGER.info("Dataset '" + getDataSet(id).toString() + "' [" + id + "] removed from collection '" + collectionKey + "'.");
        TunnelDataSet dataSet = dataSets.get(id);
        dataSets.remove(id);
        fireDataSetRemoved(dataSet, id);
    }

    public int indexOf(TunnelDataSet dataSet) {
        return dataSets.indexOf(dataSet);
    }

    public int size() {
        return dataSets.size();
    }

    /**
     *
     * @param listener Listener to be add.
     */
    public void addListener(TunnelDataSetCollectionListener listener) {
        if (listener != null) {
            listeners.add(listener);
        }
    }

    /**
     *
     * @param listener Listener to be removed.
     */
    public void removeListener(TunnelDataSetCollectionListener listener) {
        if (listener != null) {
            listeners.remove(listener);
        }
    }

    protected void fireDataSetAdded(TunnelDataSet dataSet, Integer id) {
        TunnelDataSetCollectionEvent evt = new TunnelDataSetCollectionEvent(this, dataSet, id);
        for (TunnelDataSetCollectionListener listener : listeners) {
            listener.tunnelDataSetAdded(evt);
        }
    }

    protected void fireDataSetRemoved(TunnelDataSet dataSet, Integer id) {
        TunnelDataSetCollectionEvent evt = new TunnelDataSetCollectionEvent(this, dataSet, id);
        for (TunnelDataSetCollectionListener listener : listeners) {
            listener.tunnelDataSetRemoved(evt);
        }
    }

    protected void fireDataSetChanged(TunnelDataSet dataSet, Integer id) {
        TunnelDataSetCollectionEvent evt = new TunnelDataSetCollectionEvent(this, dataSet, id);
        for (TunnelDataSetCollectionListener listener : listeners) {
            listener.tunnelDataSetChanged(evt);
        }
    }
}