package cz.caver.nma.workspace;

import cz.caver.nma.gui.NMATopComponent;
import java.lang.reflect.Field;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import static org.junit.Assert.assertTrue;

/**
 * The NMA window's mode list adds or removes a mode with the list's own key: Cmd+click on macOS, Ctrl+click elsewhere
 * (Option, the charts' key, does nothing there). Its tooltip names that key. Lines start with "MODELIST|".
 */
public class ModeListTooltipTest {

    private static NMATopComponent window;

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
        AtomicReference<Object> made = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                made.set(new NMATopComponent());
            } catch (Throwable t) {
                made.set(t);
            }
        });
        if (made.get() instanceof Throwable) {
            throw new AssertionError("the NMA window could not be made", (Throwable) made.get());
        }
        window = (NMATopComponent) made.get();
    }

    @AfterClass
    public static void uninstall() throws Exception {
        try {
            BatchEndWindowTrajectoryTest.retire(window);
        } finally {
            NetworkFixture.uninstall();
        }
    }

    @Test
    public void theModeListTooltipNamesTheListsOwnKey() throws Exception {
        Field f = NMATopComponent.class.getDeclaredField("testListSel");
        f.setAccessible(true);
        AtomicReference<String> tip = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                tip.set(((JComponent) f.get(window)).getToolTipText());
            } catch (IllegalAccessException e) {
                tip.set("unreadable: " + e);
            }
        });
        boolean mac = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("mac");
        String key = mac ? "Cmd+click" : "Ctrl+click";
        System.out.println("MODELIST|os " + System.getProperty("os.name") + "|tooltip: " + tip.get());
        assertTrue("the mode list's tooltip names " + key + ": " + tip.get(), tip.get() != null && tip.get().contains(key));
        assertTrue("the mode list's tooltip names no Option: " + tip.get(), !tip.get().contains("Option"));
    }
}
