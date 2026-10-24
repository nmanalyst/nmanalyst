package cz.caver.nma;

import com.caversoft.core.utilities.HardwareUtils;
import cz.caver.gui.utilities.HeapNotificationManager;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Field;
import java.util.Locale;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * The first-start memory dialog and the heap setting of Options, General.
 * <p>
 * The total memory is the Java virtual machine's on every operating system. It was read with {@code awk} from
 * {@code /proc/meminfo}, which macOS does not have, and with {@code Wmic.exe} on Windows, which recent Windows may
 * lack; Options, General then showed "N/A", and its Change... dialog could offer 0 MB only.
 * <p>
 * The dialog's text names the application's own computations: NMAnalyst computes no tunnels.
 *
 * @author pierreb
 */
public class HeapMemoryTest {

    /** The total memory equals what the Java virtual machine reports, and is known. */
    @Test
    public void theTotalMemoryIsTheJavaVirtualMachines() throws Exception {
        long reported = ((com.sun.management.OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean())
                .getTotalPhysicalMemorySize();

        assertTrue("the Java virtual machine reports no total memory", reported > 0);
        assertEquals(reported, HardwareUtils.getTotalMemory());
    }

    /** The dialog's text names neither CAVER nor tunnels, and still shows the heap size. */
    @Test
    public void theDialogNamesNeitherCaverNorTunnels() throws Exception {
        Field field = HeapNotificationManager.class.getDeclaredField("NOTIFICATION");
        field.setAccessible(true);
        String text = (String) field.get(null);

        assertFalse(text, text.contains("CAVER"));
        assertFalse(text, text.toLowerCase(Locale.ROOT).contains("tunnel"));
        assertTrue(text, text.contains("the OutOfMemoryError failure with large structures or many normal modes."));
        assertTrue(text, text.contains("default maximum memory setting (%d MB)"));
    }
}
