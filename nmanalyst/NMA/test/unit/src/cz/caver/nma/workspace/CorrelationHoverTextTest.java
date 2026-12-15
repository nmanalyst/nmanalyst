package cz.caver.nma.workspace;

import cz.caver.nma.gui.correlation.CorrelationPlot;
import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.SwingUtilities;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

/**
 * The Correlation window's hover text names the selection key the matrix's gesture uses (SelectionGesture): Option on
 * macOS, Ctrl elsewhere. Read from a correlation plot with the host's os.name and with another platform's.
 */
public class CorrelationHoverTextTest {

    private static CorrelationPlot plot;

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
        AtomicReference<CorrelationPlot> made = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> made.set(new CorrelationPlot(null)));
        plot = made.get();
    }

    @AfterClass
    public static void uninstall() throws Exception {
        try {
            if (plot != null) {
                NetworkFixture.nma.removeListener(plot);
            }
        } finally {
            NetworkFixture.uninstall();
        }
    }

    private static String hover(String osName) throws Exception {
        String host = System.getProperty("os.name");
        Method text = null;
        for (Class<?> k = CorrelationPlot.class; text == null && k != null; k = k.getSuperclass()) {
            try {
                text = k.getDeclaredMethod("getToolTipText");
            } catch (NoSuchMethodException up) {
                // the superclass's, as the plot inherits it
            }
        }
        text.setAccessible(true);
        try {
            System.setProperty("os.name", osName);
            return (String) text.invoke(plot);
        } finally {
            System.setProperty("os.name", host);
        }
    }

    @Test
    public void hoverTextNamesTheHostsKey() throws Exception {
        String mac = hover("Mac OS X");
        String windows = hover("Windows 10");
        String linux = hover("Linux");
        System.out.println("HOVER|Mac OS X: " + mac + "|Windows 10: " + windows + "|Linux: " + linux);
        assertEquals("on macOS", "Selection: Option + Left Mouse Button", mac);
        assertEquals("on Windows", "Selection: Ctrl + Left Mouse Button", windows);
        assertEquals("on Linux", "Selection: Ctrl + Left Mouse Button", linux);
    }
}
