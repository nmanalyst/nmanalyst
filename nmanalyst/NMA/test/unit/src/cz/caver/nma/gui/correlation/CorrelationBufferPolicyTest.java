package cz.caver.nma.gui.correlation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import cz.caver.nma.gui.correlation.CorrelationBufferPolicy.GcSource;
import java.awt.image.BufferedImage;
import org.junit.Test;

/**
 * Unit test for the correlation buffer rules.
 *
 * <p>WHY THIS EXISTS. The correlation matrix crashed with a
 * {@code NullPointerException} at
 * {@code CorrelationRenderingManager.createCompatibleBuffer}, on
 * {@code gc.createCompatibleImage(...)}, because
 * {@code NMAController.getGraphicsConfiguration()} guarded the wrong object: it
 * checked that the NMA window OBJECT existed and then returned
 * {@code window.getGraphicsConfiguration()} without checking THAT.
 * {@code Component.getGraphicsConfiguration()} returns null for a component with
 * no realized parent, and NMATopComponent is registered PERSISTENCE_ALWAYS /
 * openAtStartup=false in the "settings" mode — so it is findable while closed,
 * and closing the NMA tab while the correlation matrix stays open handed a null
 * straight to the image call.</p>
 *
 * <p>The crash then repeated: the NPE escaped paint uncaught, opened a modal
 * ExceptionDialog, and that dialog's nested event loop repainted the correlation
 * plot into the same NPE.</p>
 *
 * @author pierreb
 */
public class CorrelationBufferPolicyTest {

    /** Availability of a source, named at the call site so the cases stay readable. */
    private static final boolean YES = true;
    private static final boolean NO = false;
    private static final boolean ON_SCREEN = false;
    private static final boolean HEADLESS = true;

    /**
     * The configuration of the Graphics2D being painted into outranks every
     * window lookup: it describes the device the matrix is actually being drawn
     * on, and during a real paint it cannot be null. This is the same source the
     * vendored JFreeChart ChartPanel uses for its own buffer.
     */
    @Test
    public void paintGraphicsOutranksEveryWindowLookup() {
        assertEquals(GcSource.PAINT_GRAPHICS,
                CorrelationBufferPolicy.chooseGcSource(YES, YES, YES, ON_SCREEN));
    }

    /** With no painting Graphics2D to hand, the NMA window is the next best source. */
    @Test
    public void nmaWindowIsUsedWhenThereIsNoPaintingGraphics() {
        assertEquals(GcSource.NMA_WINDOW,
                CorrelationBufferPolicy.chooseGcSource(NO, YES, YES, ON_SCREEN));
    }

    /**
     * THE REGRESSION TEST FOR THE CRASH. An NMA window that cannot supply a
     * configuration must be passed over, not committed to. The old rule returned
     * its null and the render NPE'd one call later.
     */
    @Test
    public void anUnusableNmaWindowFallsThroughInsteadOfYieldingNull() {
        assertEquals("a closed NMA tab must not veto the correlation window, which is on screen",
                GcSource.CORRELATION_WINDOW,
                CorrelationBufferPolicy.chooseGcSource(NO, NO, YES, ON_SCREEN));
    }

    /** No window on screen at all still resolves, via the default screen device. */
    @Test
    public void fallsBackToTheDefaultScreenWhenNoWindowCanSupplyOne() {
        assertEquals(GcSource.DEFAULT_SCREEN,
                CorrelationBufferPolicy.chooseGcSource(NO, NO, NO, ON_SCREEN));
    }

    /**
     * Headless must never reach for the default screen device:
     * {@code GraphicsEnvironment.getDefaultScreenDevice()} throws
     * HeadlessException, which would replace one crash with another.
     */
    @Test
    public void headlessNeverSelectsTheDefaultScreen() {
        assertEquals(GcSource.NONE,
                CorrelationBufferPolicy.chooseGcSource(NO, NO, NO, HEADLESS));
    }

    /**
     * A configuration handed in by the painting Graphics2D is still usable when
     * headless — figure export draws through SVGGraphics2D, whose
     * SVGGraphicsConfiguration needs no display.
     */
    @Test
    public void headlessStillUsesTheConfigurationItWasHandedForExport() {
        assertEquals(GcSource.PAINT_GRAPHICS,
                CorrelationBufferPolicy.chooseGcSource(YES, NO, NO, HEADLESS));
    }

    /**
     * The safety net under everything above: with no configuration at all the
     * buffer must still be built, device-independently, rather than throwing.
     * TYPE_INT_ARGB needs no display and is always translucent.
     */
    @Test
    public void aBufferIsStillBuiltWithNoGraphicsConfiguration() {
        BufferedImage buffer = CorrelationBufferPolicy.createBuffer(null, 64);
        assertNotNull("a null configuration must not stop the buffer being created", buffer);
        assertEquals(64, buffer.getWidth());
        assertEquals(64, buffer.getHeight());
        assertTrue("the correlation buffer is composited with AlphaComposite.Clear,"
                + " so it has to carry an alpha channel", buffer.getColorModel().hasAlpha());
    }

    /** The first failure is always reported; nothing has been said yet. */
    @Test
    public void theFirstFailureIsReported() {
        assertTrue(CorrelationBufferPolicy.shouldReport(1000L, 0L, 5000L));
    }

    /**
     * A repaint storm must not flood the log. A failing paint is repainted as
     * fast as the event queue allows, so without this the log fills with one
     * message per frame.
     */
    @Test
    public void aRepeatInsideTheIntervalIsSuppressed() {
        assertFalse("a second failure 1 s into a 5 s interval must stay quiet",
                CorrelationBufferPolicy.shouldReport(2000L, 1000L, 5000L));
    }

    /** Past the interval the problem is reported again, so it cannot go unnoticed. */
    @Test
    public void aRepeatAfterTheIntervalIsReportedAgain() {
        assertTrue(CorrelationBufferPolicy.shouldReport(7000L, 1000L, 5000L));
    }
}
