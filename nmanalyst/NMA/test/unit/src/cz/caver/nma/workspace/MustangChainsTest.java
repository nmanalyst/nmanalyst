package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import java.io.File;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Mustang aligns structures of one chain; given a file of more it refuses after it has started, in its own words and
 * with an internal path, and the alignment's result was then read although none was written. Now: with a structure of
 * more than one chain no run starts and the user reads, for 1cqz, "Mustang aligns structures that have one chain. 1cqz
 * has chains A and B and cannot be aligned in this version."; and after a run that failed nothing is read. Mustang is
 * a stand-in here that records that it was started and fails: a #!/bin/sh script, or on Windows a .cmd file. Lines
 * start with "MUSTANGCHAINS|".
 */
public class MustangChainsTest {

    private static File marker;
    private static File standIn;

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
        File folder = RoundTrip.folder("mustang-stand-in");
        marker = new File(folder, "started");
        // one stand-in for each kind of system: Windows starts a .cmd file and cannot start a #!/bin/sh script
        File sh = new File(folder, "mustang-stand-in.sh");
        Files.write(sh.toPath(), ("#!/bin/sh\necho started >> '" + marker.getAbsolutePath() + "'\necho 'stand-in failure' >&2\nexit 1\n")
                .getBytes(StandardCharsets.US_ASCII));
        assertTrue(sh.setExecutable(true));
        File cmd = new File(folder, "mustang-stand-in.cmd");
        Files.write(cmd.toPath(), ("@echo off\r\necho started>>\"" + marker.getAbsolutePath() + "\"\r\necho stand-in failure 1>&2\r\nexit /b 1\r\n")
                .getBytes(StandardCharsets.US_ASCII));
        standIn = System.getProperty("os.name").toLowerCase().startsWith("windows") ? cmd : sh;
        System.out.println("MUSTANGCHAINS|stand-in " + standIn.getName());
        setStandIn(standIn.getAbsolutePath());
    }

    @AfterClass
    public static void uninstall() throws Exception {
        setStandIn(null);
        NetworkFixture.uninstall();
    }

    @After
    public void closeAll() throws Exception {
        for (Structure s : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(s);
        }
        RoundTrip.clearSession();
    }

    static void setStandIn(String path) throws Exception {
        Field f = Class.forName("cz.caver.nma.MustangWrapper").getDeclaredField("executableForTest");
        f.setAccessible(true);
        f.set(null, path);
    }

    static List<String> messagesSince(int from) {
        List<String> all = new ArrayList<>(AsyncTrackingTest.RecordingDialogs.MESSAGES);
        return new ArrayList<>(all.subList(Math.min(from, all.size()), all.size()));
    }

    static List<String> logSince(int from, String fragment) {
        List<String> out = new ArrayList<>();
        List<String> all = new ArrayList<>(RoundTrip.log.lines);
        for (int i = from; i < all.size(); i++) {
            if (all.get(i).contains(fragment)) {
                out.add(all.get(i).length() > 200 ? all.get(i).substring(0, 200) : all.get(i));
            }
        }
        return out;
    }

    /** One alignment request to its end (two minutes at most). */
    static void align(Structure... structures) throws Exception {
        try {
            NetworkFixture.nma.applyMustangMultipleStructureAlignment(Arrays.asList(structures)).get(120, TimeUnit.SECONDS);
        } catch (Exception endedOtherwise) {
            System.out.println("MUSTANGCHAINS|the request ended with " + endedOtherwise);
        }
        ChartStopTest.waitForCharts();
        javax.swing.SwingUtilities.invokeAndWait(() -> {
        });
    }

    @Test
    public void aStructureOfTwoChainsStartsNoRunAndIsNamed() throws Exception {
        Structure cqw = NetworkFixture.open(NetworkFixture.cqw(), "1cqw");
        Structure cqz = NetworkFixture.open(NetworkFixture.cqz(), "1cqz");
        Files.deleteIfExists(marker.toPath());
        int messages = AsyncTrackingTest.RecordingDialogs.MESSAGES.size();
        int log = RoundTrip.log.lines.size();

        align(cqw, cqz);

        List<String> told = messagesSince(messages);
        List<String> parsed = logSince(log, ".rms_rot");
        System.out.println("MUSTANGCHAINS|1cqw, 1cqz|Mustang started " + marker.exists() + "|messages " + told + "|result read " + parsed);
        assertFalse("no Mustang run starts", marker.exists());
        assertEquals("one message", 1, told.size());
        assertTrue("the message names the structure and its chains: " + told,
                told.get(0).contains("Mustang aligns structures that have one chain. 1cqz has chains A and B and cannot be aligned in this version."));
        assertFalse("no failure of a run is reported", told.get(0).contains("Mustang alignment failed"));
        assertEquals("nothing is read", new ArrayList<String>(), parsed);
    }

    @Test
    public void afterARunThatFailedNothingIsRead() throws Exception {
        Structure cqw = NetworkFixture.open(NetworkFixture.cqw(), "1cqw");
        Structure outp = NetworkFixture.open(NetworkFixture.outp(), "outp");
        Files.deleteIfExists(marker.toPath());
        int messages = AsyncTrackingTest.RecordingDialogs.MESSAGES.size();
        int log = RoundTrip.log.lines.size();

        align(cqw, outp);

        List<String> told = messagesSince(messages);
        List<String> parsed = logSince(log, ".rms_rot");
        List<String> notFound = logSince(log, "FileNotFoundException");
        System.out.println("MUSTANGCHAINS|1cqw, outp|Mustang started " + marker.exists() + "|messages " + told + "|result read "
                + parsed + "|not found " + notFound);
        assertTrue("one-chain structures start a run", marker.exists());
        assertTrue("the failure is told", told.stream().anyMatch(m -> m.contains("Mustang alignment failed")));
        assertEquals("no result is read after the failed run", new ArrayList<String>(), notFound);
    }
}
