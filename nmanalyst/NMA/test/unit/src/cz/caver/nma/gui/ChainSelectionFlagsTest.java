package cz.caver.nma.gui;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Chain;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import javax.swing.DefaultListModel;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.fail;
import org.junit.Test;
import sun.misc.Unsafe;

/**
 * The window's chain selection flags follow the chain list they are filled from. The list can be refilled by another
 * thread while the event thread walks it (NMATopComponent.activeStructuresRemoved refreshes on its caller's thread as
 * well as on the event thread): a list that grows during the walk must never be indexed past the flags.
 */
public class ChainSelectionFlagsTest {

    /** A chain list another thread appends to while it is walked: the first element read adds one more chain. */
    static final class GrowingList extends DefaultListModel<String> {

        private boolean grown;

        @Override
        public String getElementAt(int index) {
            if (!grown) {
                grown = true;
                addElement("C");
            }
            return super.getElementAt(index);
        }
    }

    private static void set(Object target, String name, Object value) throws Exception {
        Field f = NMATopComponent.class.getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }

    @Test
    public void aChainListThatGrowsWhileItIsWalkedIsNeverIndexedPastTheFlags() throws Exception {
        Field theUnsafe = Unsafe.class.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        NMATopComponent window = (NMATopComponent) ((Unsafe) theUnsafe.get(null)).allocateInstance(NMATopComponent.class);

        Structure structure = new Structure();
        for (String id : new String[]{"A", "B"}) {
            Chain chain = new Chain();
            chain.setIdentifier(id);
            chain.setStructure(structure);
            structure.addChain(chain);
        }
        GrowingList list = new GrowingList();
        list.addElement("A");
        list.addElement("B");
        HashMap<Structure, boolean[]> flagsByStructure = new HashMap<>();
        flagsByStructure.put(structure, new boolean[2]);   // the flags of the two chains the list held
        set(window, "chainCompSelListModel", list);
        set(window, "enabledFlagsChainByStruct", flagsByStructure);

        Method update = NMATopComponent.class.getDeclaredMethod("updateChainCompSelListEnabledFlags", HashSet.class, Structure.class);
        update.setAccessible(true);
        try {
            update.invoke(window, new HashSet<>(Collections.singleton(structure)), null);
        } catch (InvocationTargetException thrown) {
            fail("the flags were indexed past their length: " + thrown.getCause());
        }
        // the flags of the list as the method read it: the structure has A and B
        assertArrayEquals(new boolean[]{true, true}, flagsByStructure.get(structure));
    }
}
