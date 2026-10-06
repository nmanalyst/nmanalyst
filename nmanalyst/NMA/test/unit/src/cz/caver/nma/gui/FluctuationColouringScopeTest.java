package cz.caver.nma.gui;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * After a normal-mode computation the fluctuation colouring is switched on for every structure the computation covers
 * that is still active: for one structure, and for each of two. A structure deactivated in the meantime is left alone.
 */
public class FluctuationColouringScopeTest {

    private final Object first = new Object();
    private final Object second = new Object();
    private final Object third = new Object();

    @Test
    public void aSoleActiveStructureIsColoured() {
        assertTrue(FluctuationColouringScope.covers(Collections.singleton(first), first));
    }

    @Test
    public void eachOfTwoActiveStructuresIsColoured() {
        HashSet<Object> active = new HashSet<>(Arrays.asList(first, second));
        assertTrue("with two structures active the first was left uncoloured", FluctuationColouringScope.covers(active, first));
        assertTrue("with two structures active the second was left uncoloured", FluctuationColouringScope.covers(active, second));
    }

    @Test
    public void aStructureNoLongerActiveIsLeftAlone() {
        assertFalse(FluctuationColouringScope.covers(new HashSet<>(Arrays.asList(first, second)), third));
        assertFalse(FluctuationColouringScope.covers(Collections.singleton(second), first));
    }

    @Test
    public void nothingIsColouredWhenNoStructureIsActive() {
        assertFalse(FluctuationColouringScope.covers(null, first));
        assertFalse(FluctuationColouringScope.covers(Collections.emptySet(), first));
        assertFalse(FluctuationColouringScope.covers(Collections.singleton(first), null));
    }
}
