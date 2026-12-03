package cz.caver.nma.workspace;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.SwingUtilities;
import org.junit.Test;
import org.openide.windows.TopComponent;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * (apply 223's review, R4) FluctuationWindows closes a window on the screen's thread: when that thread is blocked (the
 * very symptom the class guards against, a panel's timer waiting for a fluctuation computation), the close fails within
 * its limit and says why, instead of hanging the class's clean-up. The screen's thread is let go at the end.
 */
public class FluctuationWindowsTest {

    @Test
    public void aBlockedScreensThreadFailsTheCloseInsteadOfHangingIt() throws Exception {
        AtomicReference<TopComponent> window = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> window.set(new TopComponent()));
        CountDownLatch blocked = new CountDownLatch(1);
        CountDownLatch letGo = new CountDownLatch(1);
        SwingUtilities.invokeLater(() -> {
            blocked.countDown();
            try {
                letGo.await(60, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        assertTrue("the screen's thread is blocked", blocked.await(10, TimeUnit.SECONDS));
        AtomicReference<Throwable> thrown = new AtomicReference<>();
        Thread closer = new Thread(() -> {
            try {
                FluctuationWindows.close(window.get(), 500);
            } catch (Throwable t) {
                thrown.set(t);
            }
        }, "fluctuation-window-closer");
        boolean ended;
        try {
            closer.start();
            closer.join(5_000);
            ended = !closer.isAlive();
        } finally {
            letGo.countDown();
        }
        closer.join(10_000);
        SwingUtilities.invokeAndWait(() -> {
        });
        assertTrue("the close ended within 5 s of a blocked screen's thread", ended);
        assertNotNull("the close failed and said why", thrown.get());
        assertTrue(String.valueOf(thrown.get()), String.valueOf(thrown.get().getMessage()).contains("blocked"));
    }
}
