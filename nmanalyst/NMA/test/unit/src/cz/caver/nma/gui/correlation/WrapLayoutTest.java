package cz.caver.nma.gui.correlation;

import java.awt.Dimension;
import java.util.Arrays;
import java.util.Collections;
import static org.junit.Assert.assertEquals;
import org.junit.Test;

/**
 * Unit tests for the row packing behind {@link WrapLayout}.
 * <p>
 * WHY IT EXISTS. The correlation panel's control row was a {@code GroupLayout} sequential group,
 * so its minimum width was the sum of every control plus its fixed gaps — around 700px — and the
 * whole window could not be narrowed below that. A wrapping row lets the controls reflow while the
 * window is dragged, which drops the minimum width to that of the widest single control.
 * <p>
 * {@code FlowLayout} already wraps when it paints, but reports a preferred size as though
 * everything sat on one line, so the container it lives in reserves a single row's height and the
 * wrapped rows are simply clipped. The point of this class is to report the size the wrapped rows
 * actually need, which is what this arithmetic computes — pure, so it is tested without a toolkit.
 */
public class WrapLayoutTest {

    private static Dimension size(int w, int h) {
        return new Dimension(w, h);
    }

    @Test
    public void nothingToLayOutIsEmpty() {
        assertEquals(size(0, 0),
                WrapLayout.wrappedSize(Collections.<Dimension>emptyList(), 500, 10, 5));
    }

    @Test
    public void oneChildOccupiesItsOwnSize() {
        assertEquals(size(120, 30),
                WrapLayout.wrappedSize(Collections.singletonList(size(120, 30)), 500, 10, 5));
    }

    @Test
    public void childrenThatFitStayOnOneRowSeparatedByTheGap() {
        Dimension packed = WrapLayout.wrappedSize(
                Arrays.asList(size(100, 30), size(80, 20)), 500, 10, 5);

        assertEquals("100 + hgap 10 + 80", 190, packed.width);
        assertEquals("the taller child sets the row height", 30, packed.height);
    }

    @Test
    public void childrenThatDoNotFitWrapOntoAnotherRow() {
        Dimension packed = WrapLayout.wrappedSize(
                Arrays.asList(size(100, 30), size(80, 20)), 150, 10, 5);

        assertEquals("the widest row wins", 100, packed.width);
        assertEquals("30 + vgap 5 + 20", 55, packed.height);
    }

    @Test
    public void rowsFillBeforeWrapping() {
        // 100 + 10 + 80 = 190 fits in 200; the third child would make it 300.
        Dimension packed = WrapLayout.wrappedSize(
                Arrays.asList(size(100, 30), size(80, 20), size(100, 40)), 200, 10, 5);

        assertEquals(190, packed.width);
        assertEquals("row one is 30 tall, row two 40, plus the gap", 75, packed.height);
    }

    /**
     * A control wider than the window must still be laid out rather than looping or vanishing —
     * this is the case that decides the panel's real minimum width.
     */
    @Test
    public void aChildWiderThanTheAvailableWidthKeepsItsOwnRow() {
        Dimension packed = WrapLayout.wrappedSize(
                Arrays.asList(size(300, 30), size(80, 20)), 100, 10, 5);

        assertEquals(300, packed.width);
        assertEquals(55, packed.height);
    }

    @Test
    public void everyChildOnItsOwnRowWhenNothingFitsTogether() {
        Dimension packed = WrapLayout.wrappedSize(
                Arrays.asList(size(90, 10), size(90, 10), size(90, 10)), 90, 10, 5);

        assertEquals(90, packed.width);
        assertEquals("three rows of 10 with two 5px gaps", 40, packed.height);
    }
}
