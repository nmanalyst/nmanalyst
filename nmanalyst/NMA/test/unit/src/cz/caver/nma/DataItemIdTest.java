package cz.caver.nma;

import cz.caver.nma.model.NMA;
import java.util.AbstractMap.SimpleEntry;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import javax.vecmath.Vector4f;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

/**
 * A data item's id is unique among the items of a session, whatever their mode and sphere, and an item keeps its id.
 * A dataset refuses an item whose id it already holds (DefaultDataset.addDataItem), so an id taken from the object's
 * identity hash, which repeats about once in 90 loads of a 6,944-item SNMV chart, made the chart's workspace load
 * drop an item now and then.
 */
public class DataItemIdTest {

    private static final int MANY = 200_000;

    private static NMADataItem item(NMA mode, Vector4f sphere, int row) {
        NMADataItem item = new NMADataItem(0.0, new HashMap<>(), 5.0, sphere, new HashMap<>(), new HashMap<>());
        item.setMode(mode);
        item.setComputedSphereIdentity(row, 60);
        item.setSphereO(new SimpleEntry<>(sphere, 0.1));
        return item;
    }

    /** 200,000 items added one at a time, as the SNMV workspace load adds them, are all held. */
    @Test
    public void manyItemsAddedOneAtATimeAreAllHeld() throws Exception {
        NMADataset dataset = new KeyedNMADataset();
        NMA mode = new NMA(1, 7, null);
        int refused = 0;
        for (int i = 0; i < MANY; i++) {
            if (!dataset.addDataItemWithoutLookup(item(mode, new Vector4f(i, 0f, 0f, 1f), i))) {
                refused++;
            }
        }
        assertEquals("items held after " + MANY + " adds, " + refused + " refused for an id already held",
                MANY, dataset.getDataItems().size());
    }

    /** Items made with the same mode and sphere have different ids: two, and 200,000 of them. */
    @Test
    public void itemsOfOneModeAndSphereHaveDifferentIds() throws Exception {
        NMA mode = new NMA(1, 7, null);
        Vector4f sphere = new Vector4f(1f, 2f, 3f, 1.5f);
        assertNotEquals(item(mode, sphere, 3).getDataItemID(), item(mode, sphere, 3).getDataItemID());
        Set<String> ids = new HashSet<>();
        int repeated = 0;
        for (int i = 0; i < MANY; i++) {
            if (!ids.add(item(mode, sphere, 3).getDataItemID())) {
                repeated++;
            }
        }
        assertEquals("ids repeated among " + MANY + " items of one mode and sphere", 0, repeated);
    }

    /** An item's id does not change when its mode and its sphere row are set. */
    @Test
    public void anItemKeepsItsIdWhenItsModeAndSphereAreSet() throws Exception {
        NMADataItem item = item(new NMA(1, 7, null), new Vector4f(1f, 2f, 3f, 1.5f), 3);
        String id = item.getDataItemID();
        item.setMode(new NMA(2, 8, null));
        item.setComputedSphereIdentity(9, 61);
        assertEquals(id, item.getDataItemID());
        assertEquals(id, item.getDataItemID());
    }
}
