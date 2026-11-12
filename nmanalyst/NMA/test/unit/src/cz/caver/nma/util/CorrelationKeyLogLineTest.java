package cz.caver.nma.util;

import com.caversoft.log.Log;
import com.caversoft.log.LogController;
import com.caversoft.log.SeverityLevel;
import java.io.File;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Pattern;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * The correlation cache's key: two chain lists of one file give two keys, and the key is the structure's name, the
 * file content's whole SHA-256 and the sorted chains, as before. The line that logs a new key is written under the
 * cache's own class name and shows the hash's first 12 hexadecimal digits only, so a log never holds a 64-digit hash.
 */
public class CorrelationKeyLogLineTest {

    /** Keeps every message of the application's log with the name it was written under. */
    public static class CapturingLog extends LogController {

        public List<String> lines;

        @Override
        public void log(String source, SeverityLevel level, String msg) {
            lines.add(source + "|" + level + "|" + msg);
        }
    }

    private static final String NAME = "keylogtest";
    private static final Pattern LONG_HEX = Pattern.compile("[0-9a-f]{13,}");

    private static CapturingLog log;
    private static Object before;
    private static File file;

    @BeforeClass
    public static void captureTheLog() throws Exception {
        Field uf = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        uf.setAccessible(true);
        log = (CapturingLog) ((sun.misc.Unsafe) uf.get(null)).allocateInstance(CapturingLog.class);
        log.lines = new CopyOnWriteArrayList<>();
        Field level = LogController.class.getDeclaredField("level");
        level.setAccessible(true);
        level.set(log, SeverityLevel.ALL);
        Field held = Log.class.getDeclaredField("logController");
        held.setAccessible(true);
        before = held.get(null);
        held.set(null, log);
        File dir = Files.createTempDirectory(new File(System.getProperty("user.home")).toPath(), "correlation-key-line").toFile();
        file = new File(dir, NAME + ".dat");
        Files.write(file.toPath(), "a structure file of this test's own\n".getBytes(StandardCharsets.US_ASCII));
    }

    @AfterClass
    public static void putTheLogBack() throws Exception {
        Field held = Log.class.getDeclaredField("logController");
        held.setAccessible(true);
        held.set(null, before);
    }

    @Test
    public void twoChainListsOfOneFileGiveTwoKeys() throws Exception {
        String hash = CorrelationPathCache.contentHashOf(file);
        String a = CorrelationPathCache.generateCacheKey(file, NAME, Arrays.asList("A"));
        String ab = CorrelationPathCache.generateCacheKey(file, NAME, Arrays.asList("A", "B"));
        String ba = CorrelationPathCache.generateCacheKey(file, NAME, Arrays.asList("B", "A"));
        assertNotEquals("two chain lists of one file gave one key", a, ab);
        assertEquals("one chain list in another order gave another key", ab, ba);
        assertEquals("the key is not the name, the whole hash and the chain", NAME + "_" + hash + "_A", a);
        assertEquals("the key is not the name, the whole hash and the chains", NAME + "_" + hash + "_A_B", ab);
    }

    @Test
    public void theKeysLineIsWrittenUnderTheCachesNameWithTwelveDigits() throws Exception {
        int from = log.lines.size();
        String hash = CorrelationPathCache.contentHashOf(file);
        CorrelationPathCache.generateCacheKey(file, NAME, Arrays.asList("A"));
        List<String> lines = new ArrayList<>();
        for (String l : log.lines.subList(from, log.lines.size())) {
            if (l.contains("Generated cache key")) {
                lines.add(l);
            }
        }
        System.out.println("KEYLINE|" + lines);
        assertEquals("not one line for the new key: " + lines, 1, lines.size());
        String line = lines.get(0);
        assertTrue("the line is not written under the cache's own class name: " + line,
                line.startsWith("[" + CorrelationPathCache.class.getName() + "]|"));
        assertFalse("the line holds more than 12 digits of the hash: " + line, LONG_HEX.matcher(line).find());
        assertTrue("the line does not show the hash's first 12 digits: " + line, line.contains(hash.substring(0, 12)));
    }
}
