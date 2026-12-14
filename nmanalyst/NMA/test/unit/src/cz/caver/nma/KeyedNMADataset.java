package cz.caver.nma;

import cz.caver.visualization.properties.PropertyValue_OLD;

/**
 * An NMADataset whose matrix keys are the item's own sphere row and mode number, for tests that hold no structure or
 * tunnel. Its adds are the dataset's own: an item whose id the dataset already holds is refused in
 * DefaultDataset.addDataItem, before the matrix keys are read.
 */
class KeyedNMADataset extends NMADataset {

    @Override
    public PropertyValue_OLD getRowKey(NMADataItem item) {
        return new PropertyValue_OLD(item.getSphereId());
    }

    @Override
    public PropertyValue_OLD getColumnKey(NMADataItem item) {
        return new PropertyValue_OLD(item.getMode().getNumber());
    }
}
