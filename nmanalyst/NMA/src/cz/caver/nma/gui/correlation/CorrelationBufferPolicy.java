package cz.caver.nma.gui.correlation;

import java.awt.GraphicsConfiguration;
import java.awt.Transparency;
import java.awt.image.BufferedImage;

/**
 * The rules governing the offscreen buffer the correlation matrix renders into:
 * which {@link GraphicsConfiguration} to build it from, how to build it when
 * there is none, and how often to report a failure.
 *
 * <p>WHY IT LIVES HERE RATHER THAN ON NMAController OR THE RENDERING MANAGER.
 * These are the subtle parts of the buffer mechanism and are worth having under
 * test, but loading NMAController outside the running application drags in the
 * platform (its static initialiser pulls com.caversoft.log.LogController through
 * MetaInfServicesLookup, which fails and prints a stack trace into a PASSING
 * run), and constructing a CorrelationRenderingManager starts a scheduled
 * executor. This class depends on nothing but java.awt, so
 * {@code CorrelationBufferPolicyTest} loads nothing else and needs no display.</p>
 *
 * <p>WHAT WENT WRONG. The matrix crashed with a NullPointerException on
 * {@code gc.createCompatibleImage(...)} because the old resolver in
 * {@code NMAController.getGraphicsConfiguration()} guarded the wrong object: it
 * checked that the NMA window OBJECT existed, then returned
 * {@code window.getGraphicsConfiguration()} without checking THAT.
 * {@code Component.getGraphicsConfiguration()} returns its own configuration,
 * else its parent's, else null — so a component with no realized parent yields
 * null. NMATopComponent is registered PERSISTENCE_ALWAYS with
 * openAtStartup=false in the "settings" mode, so it stays findable while closed
 * and lives in a different docking mode from the correlation view. Closing the
 * NMA tab while the matrix stayed open — routine in a long session — handed that
 * null straight to the image call. The screen-device fallback was only reached
 * when the window was MISSING, which is the case that essentially never
 * happens.</p>
 *
 * @author pierreb
 */
public final class CorrelationBufferPolicy {

    /** Where the buffer's {@link GraphicsConfiguration} comes from. See {@link #chooseGcSource}. */
    public enum GcSource {
        /**
         * The Graphics2D currently being painted into. Outranks every window
         * lookup: it describes the device the matrix is actually being drawn on,
         * and during a real paint it cannot be null. This is the source the
         * vendored JFreeChart ChartPanel uses for its own buffer.
         */
        PAINT_GRAPHICS,
        /** The NMA window's configuration. */
        NMA_WINDOW,
        /** The correlation window's configuration — the view actually on screen. */
        CORRELATION_WINDOW,
        /** The default screen device, when no window can supply one. */
        DEFAULT_SCREEN,
        /** Nothing usable; build a device-independent buffer instead. */
        NONE
    }

    /**
     * Picks the first source that can actually supply a configuration.
     *
     * <p>Every parameter says whether that source is USABLE, not whether it
     * exists. That distinction is the whole bug: the old code committed to the
     * NMA window on existence alone and returned its null.</p>
     *
     * <p>{@code headless} gates only the default screen device, because
     * {@code GraphicsEnvironment.getDefaultScreenDevice()} throws
     * HeadlessException — reaching for it there would replace one crash with
     * another. A configuration already in hand stays usable when headless, which
     * is what figure export relies on: SVGGraphics2D supplies an
     * SVGGraphicsConfiguration that needs no display.</p>
     */
    public static GcSource chooseGcSource(boolean paintGcUsable, boolean nmaWindowGcUsable,
            boolean correlationWindowGcUsable, boolean headless) {
        if (paintGcUsable) {
            return GcSource.PAINT_GRAPHICS;
        }
        if (nmaWindowGcUsable) {
            return GcSource.NMA_WINDOW;
        }
        if (correlationWindowGcUsable) {
            return GcSource.CORRELATION_WINDOW;
        }
        if (!headless) {
            return GcSource.DEFAULT_SCREEN;
        }
        return GcSource.NONE;
    }

    /**
     * Builds the buffer, tolerating the absence of a configuration.
     *
     * <p>The null branch is the safety net under {@link #chooseGcSource}: even if
     * every source above fails, the render proceeds rather than throwing into the
     * paint. TYPE_INT_ARGB needs no display and always carries alpha, which the
     * caller's {@code AlphaComposite.Clear} fill requires. It is not
     * screen-optimised, so it blits more slowly than a compatible image — an
     * acceptable price on a path that only runs when there is no screen to be
     * optimised for.</p>
     */
    static BufferedImage createBuffer(GraphicsConfiguration gc, int size) {
        if (gc != null) {
            return gc.createCompatibleImage(size, size, Transparency.TRANSLUCENT);
        }
        return new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
    }

    /**
     * Whether a repeated rendering failure should be reported again.
     *
     * <p>A failing paint is repainted as fast as the event queue allows, so an
     * ungated report writes one message per frame. The first failure always
     * speaks ({@code lastReportMs} of zero means nothing has been said yet); after
     * that the problem is repeated once per interval, so it stays visible without
     * burying the log.</p>
     */
    static boolean shouldReport(long nowMs, long lastReportMs, long intervalMs) {
        return lastReportMs <= 0L || nowMs - lastReportMs >= intervalMs;
    }

    private CorrelationBufferPolicy() {
    }
}
