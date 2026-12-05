package cz.caver.nma.computation;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.After;
import org.junit.Test;

import static org.junit.Assert.assertTrue;

/**
 * (apply 233's review, R3) SafePoints.clear, a test's end, lets every held worker go: also one already held at a safe
 * point, which pass took out of the waiting holds when it reached it. Before, clear released only the holds no worker
 * had reached, so a worker held when its test ended stayed held. A worker held at a point ends within two seconds of
 * clear. The class releases its own hold at its end, whatever the result.
 */
public class SafePointsClearReleasesHeldWorkerTest {

    private static final String POINT = "test.clear-releases-held";
    private static final String SUBJECT = "safe-points-clear";

    private SafePoints.Hold hold;

    @After
    public void releaseTheHold() {
        if (hold != null) {
            hold.release();
        }
        SafePoints.clear();
    }

    @Test
    public void aWorkerHeldAtASafePointEndsWithinTwoSecondsOfClear() throws Exception {
        hold = SafePoints.hold(POINT, SUBJECT);
        CountDownLatch ended = new CountDownLatch(1);
        Thread worker = new Thread(() -> {
            SafePoints.pass(POINT, SUBJECT);
            ended.countDown();
        }, "safe-point-worker");
        worker.setDaemon(true); // a worker left held cannot outlive the class's JVM
        worker.start();
        assertTrue("the worker reached the safe point", hold.awaitReached(30));

        SafePoints.clear();

        assertTrue("a worker held at a safe point ends within two seconds of clear", ended.await(2, TimeUnit.SECONDS));
        worker.join(2_000);
    }
}
