package cz.caver.nma.gui;

import cz.caver.gui.rangeslider.RangeSlider;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import org.junit.Test;

/**
 * The write order on the REAL {@link RangeSlider}, headless (a Swing slider needs no display).
 * {@code RangeSlider.setLowerValue} keeps the upper thumb where it is and clamps to it, so two
 * separate writes leave the wrong range whenever the new range lies wholly to one side of the old.
 */
public class ModeRangeSliderWriterTest {

    private static RangeSlider sliderAt(int lower, int upper) {
        RangeSlider slider = new RangeSlider();
        slider.setMinimum(7);
        slider.setMaximum(106);
        ModeRangeSliderWriter.setRange(slider, lower, upper);
        assertEquals(lower, slider.getLowerValue());
        assertEquals(upper, slider.getUpperValue());
        return slider;
    }

    @Test
    public void movingRightFromElevenElevenToThirtyThreeThirtySixReadsThirtyThreeAndThirtySix() {
        RangeSlider slider = sliderAt(11, 11);

        ModeRangeSliderWriter.setRange(slider, 33, 36);

        assertEquals(33, slider.getLowerValue());
        assertEquals(36, slider.getUpperValue());
    }

    @Test
    public void movingLeftReadsTheNewRangeToo() {
        RangeSlider slider = sliderAt(33, 36);

        ModeRangeSliderWriter.setRange(slider, 11, 11);

        assertEquals(11, slider.getLowerValue());
        assertEquals(11, slider.getUpperValue());
    }

    @Test
    public void aRangeInsideTheOldOneAndAWiderOneAreSetToo() {
        RangeSlider slider = sliderAt(7, 106);

        ModeRangeSliderWriter.setRange(slider, 30, 70);
        assertEquals(30, slider.getLowerValue());
        assertEquals(70, slider.getUpperValue());

        ModeRangeSliderWriter.setRange(slider, 7, 106);
        assertEquals(7, slider.getLowerValue());
        assertEquals(106, slider.getUpperValue());
    }

    @Test
    public void oneWriteFiresOneChangeEvent() {
        RangeSlider slider = sliderAt(11, 11);
        final int[] events = {0};
        slider.addChangeListener(e -> events[0]++);

        ModeRangeSliderWriter.setRange(slider, 33, 36);

        assertEquals("both thumbs move in one model write", 1, events[0]);
    }

    @Test
    public void valuesOutsideTheSlidersOwnBoundsAreClampedToThem() {
        RangeSlider slider = sliderAt(11, 20);

        ModeRangeSliderWriter.setRange(slider, 0, 500);

        assertEquals(7, slider.getLowerValue());
        assertEquals(106, slider.getUpperValue());
        assertEquals("the slider's own bounds are never changed", 7, slider.getMinimum());
        assertEquals(106, slider.getMaximum());
    }

    @Test
    public void anUpperValueBelowTheLowerOneIsRaisedToIt() {
        RangeSlider slider = sliderAt(11, 20);

        ModeRangeSliderWriter.setRange(slider, 40, 30);

        assertEquals(40, slider.getLowerValue());
        assertEquals(40, slider.getUpperValue());
    }

    /**
     * Why the class exists: the same move written the old way, lower value then upper value, does
     * NOT read 33 and 36. This documents the clamp; if RangeSlider ever stops clamping, this test
     * fails and the class can go.
     */
    @Test
    public void writingLowerThenUpperLeavesTheWrongThumbWhenMovingRight() {
        RangeSlider slider = sliderAt(11, 11);

        slider.setLowerValue(33);
        slider.setUpperValue(36);

        assertNotEquals("lower then upper cannot move the pair to the right", 33, slider.getLowerValue());
        assertEquals(36, slider.getUpperValue());
    }
}
