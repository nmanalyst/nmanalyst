package cz.caver.nma.gui;

import javax.swing.JSlider;

/**
 * Writes both thumbs of the two-thumb mode-range slider in ONE operation.
 * <p>
 * WHY. {@code RangeSlider.setLowerValue} keeps the upper thumb where it is and clamps the new lower
 * value to it, and {@code setUpperValue} does the same to the lower thumb. Writing "lower, then
 * upper" therefore leaves the wrong range whenever the new range lies wholly to the right of the old
 * one: from 11 to 11, asking for 33 to 36 first clamps the lower value to 11 and ends at 11 to 36,
 * with the spinners (written separately) reading 33 and 36. "Upper, then lower" has the mirror
 * fault to the left. One {@code setRangeProperties} call sets value and extent together, so neither
 * clamp can act, and it fires a single change event.
 */
public final class ModeRangeSliderWriter {

    private ModeRangeSliderWriter() {
    }

    /**
     * Sets the slider to {@code lower} to {@code upper}, both inclusive, in one write. Values outside
     * the slider's own minimum and maximum are clamped to them (never the other way round: the
     * minimum and maximum are not changed), and an upper value below the lower one is raised to it.
     *
     * @param slider the two-thumb slider (its model's value is the lower thumb, value plus extent
     * the upper thumb)
     * @param lower the wanted lower value
     * @param upper the wanted upper value
     */
    public static void setRange(JSlider slider, int lower, int upper) {
        int min = slider.getMinimum();
        int max = slider.getMaximum();
        int newLower = Math.min(Math.max(min, lower), max);
        int newUpper = Math.min(Math.max(newLower, upper), max);
        slider.getModel().setRangeProperties(newLower, newUpper - newLower, min, max,
                slider.getValueIsAdjusting());
    }
}
