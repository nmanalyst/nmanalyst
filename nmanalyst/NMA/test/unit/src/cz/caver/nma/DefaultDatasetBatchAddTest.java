package cz.caver.nma;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Residue;
import cz.caver.nma.gui.correlation.CorrelationDataItem;
import cz.caver.nma.gui.correlation.CorrelationDataset;
import cz.caver.visualization.data.molecule.ResidueDataItem;
import cz.caver.visualization.dataitem.DefaultDataItem_OLD;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.dataset.DatasetEventListener;
import cz.caver.visualization.dataset.DefaultDataset;
import cz.caver.visualization.dataset.IDataset;
import cz.visitlab.visualization.properties.PropertyID;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * DefaultDataset.addDataItems puts a batch into the dataset's list in one call, after the items are checked one by
 * one, instead of one add per item (its list is copy-on-write, so each add copied every item it held). What the
 * dataset then holds and tells its listeners is what adding the items one by one gives: the items in their order,
 * found by their ids, the visible and selected ones, the dataset listening to each, and one event that carries the
 * added items, fired once all of them are in. A correlation item's id is its pair's, so a million pairs all get in.
 */
public class DefaultDatasetBatchAddTest {

    /** An item of a given id, visible and selected as given. */
    private static final class Item extends DefaultDataItem_OLD {

        private final String id;

        Item(String id, boolean visible, boolean selected) {
            this.id = id;
            setVisibility(visible);
            setSelection(selected);
        }

        @Override
        public String getDataItemID() {
            return id;
        }
    }

    /** The ids of the items each added-items event carried, and the dataset's size when it was fired. */
    private static final class Recorder implements DatasetEventListener {

        final List<List<String>> added = new ArrayList<>();
        final List<Integer> sizes = new ArrayList<>();

        @Override
        public void onDatasetModified(IDataset<? extends IDataItem_OLD> dataset,
                Collection<? extends IDataItem_OLD> items, boolean removed) {
            if (!removed) {
                added.add(ids(items));
                sizes.add(((DefaultDataset<?>) dataset).size());
            }
        }

        @Override
        public void onDatasetItemsVisibilityModified(IDataset<? extends IDataItem_OLD> dataset,
                Collection<? extends IDataItem_OLD> items) {
        }

        @Override
        public void onDatasetItemsSelectionModified(IDataset<? extends IDataItem_OLD> dataset,
                Collection<? extends IDataItem_OLD> items) {
        }
    }

    @BeforeClass
    public static void installServices() throws Exception {
        CorrelationPairsFixture.install();
    }

    @AfterClass
    public static void removeTheHome() {
        CorrelationPairsFixture.uninstall();
    }

    private static List<Item> items(int from, int to) {
        List<Item> items = new ArrayList<>();
        for (int k = from; k < to; k++) {
            items.add(new Item("item" + k, k % 3 != 0, k % 4 == 0));
        }
        return items;
    }

    private static List<String> ids(Collection<? extends IDataItem_OLD> items) {
        List<String> ids = new ArrayList<>();
        for (IDataItem_OLD item : items) {
            ids.add(item.getDataItemID());
        }
        return ids;
    }

    private static Set<String> sortedIds(Collection<? extends IDataItem_OLD> items) {
        return new TreeSet<>(ids(items));
    }

    @Test
    public void aBatchHoldsWhatAddingTheItemsOneByOneHolds() {
        List<Item> batch = items(0, 40);
        DefaultDataset<Item> batched = new DefaultDataset<>();
        Recorder recorder = new Recorder();
        batched.registerListener(recorder);
        batched.addDataItems(batch);

        DefaultDataset<Item> oneByOne = new DefaultDataset<>();
        for (Item item : items(0, 40)) {
            oneByOne.addDataItem(item, false);
        }

        assertEquals(ids(batch), ids(batched.getDataItems()));
        assertEquals(ids(oneByOne.getDataItems()), ids(batched.getDataItems()));
        for (Item item : batch) {
            assertSame(item, batched.getDataItem(item.getDataItemID()));
            assertTrue(item.getListeners().contains(batched));
        }
        assertEquals(sortedIds(oneByOne.getVisibleItems()), sortedIds(batched.getVisibleItems()));
        assertEquals(sortedIds(oneByOne.getSelectedItems()), sortedIds(batched.getSelectedItems()));
        assertEquals(26, batched.getVisibleItems().size());
        assertEquals(10, batched.getSelectedItems().size());
        assertEquals(Collections.singletonList(ids(batch)), recorder.added);
        assertEquals(Collections.singletonList(40), recorder.sizes);
    }

    @Test
    public void itemsTheDatasetHoldsAreLeftOut() {
        List<Item> all = items(0, 40);
        DefaultDataset<Item> dataset = new DefaultDataset<>();
        dataset.addDataItems(all.subList(0, 20));
        Recorder recorder = new Recorder();
        dataset.registerListener(recorder);

        List<Item> batch = new ArrayList<>(all);
        batch.add(5, new Item("item7", true, true));
        dataset.addDataItems(batch);

        assertEquals(ids(all), ids(dataset.getDataItems()));
        assertSame(all.get(7), dataset.getDataItem("item7"));
        assertEquals(Collections.singletonList(ids(all.subList(20, 40))), recorder.added);
        assertEquals(Collections.singletonList(40), recorder.sizes);
    }

    @Test
    public void aBatchOfNothingNewChangesNothingAndTellsNobody() {
        List<Item> all = items(0, 10);
        DefaultDataset<Item> dataset = new DefaultDataset<>();
        Recorder recorder = new Recorder();
        dataset.registerListener(recorder);

        dataset.addDataItems(Collections.<Item>emptyList());
        assertEquals(0, dataset.size());
        assertTrue(recorder.added.isEmpty());

        dataset.addDataItems(all);
        dataset.addDataItems(all);
        dataset.addDataItems(Arrays.asList(all.get(3), all.get(1)));
        assertEquals(ids(all), ids(dataset.getDataItems()));
        assertEquals(1, recorder.added.size());
    }

    /**
     * A batch that holds one id twice keeps both items, as the add item by item before it did: the dataset looks an
     * id up among the items it held before the batch, and the id then finds the later item.
     */
    @Test
    public void aBatchThatRepeatsAnIdKeepsBothItems() {
        Item first = new Item("x", true, false);
        Item other = new Item("y", true, false);
        Item second = new Item("x", false, true);
        DefaultDataset<Item> dataset = new DefaultDataset<>();
        Recorder recorder = new Recorder();
        dataset.registerListener(recorder);

        dataset.addDataItems(Arrays.asList(first, other, second));

        assertEquals(Arrays.asList(first, other, second), new ArrayList<>(dataset.getDataItems()));
        assertSame(second, dataset.getDataItem("x"));
        assertEquals(Collections.singletonList(Arrays.asList("x", "y", "x")), recorder.added);
    }

    /** A million pairs of a thousand residues have a million ids, and all of them get into the heat map at once. */
    @Test(timeout = 600_000) // it guards against a hang, not speed
    public void aMillionCorrelationPairsAllGetIn() {
        Structure structure = CorrelationPairsFixture.structure(CorrelationPairsFixture.helix(1000),
                Collections.<Integer>emptySet());
        List<ResidueDataItem> residues = new ArrayList<>();
        for (Residue residue : structure.getResidues()) {
            residues.add(new ResidueDataItem(residue, PropertyID.RESIDUE_SEQUENCE_CHAIN_NUMBER));
        }
        List<CorrelationDataItem> pairs = new ArrayList<>(1_000_000);
        Set<String> ids = new HashSet<>(2_000_000);
        for (ResidueDataItem row : residues) {
            for (ResidueDataItem column : residues) {
                CorrelationDataItem pair = new CorrelationDataItem(row, column, 0.5f);
                pairs.add(pair);
                ids.add(pair.getDataItemID());
            }
        }
        assertEquals(1_000_000, ids.size());

        CorrelationDataset heatMap = new CorrelationDataset();
        heatMap.addDataItems(pairs);

        assertEquals(1_000_000, heatMap.size());
        assertSame(pairs.get(123_456), heatMap.getDataItem(pairs.get(123_456).getDataItemID()));
    }
}
