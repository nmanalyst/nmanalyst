package cz.caver.nma;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * The sentence the Combine Normal Mode chart shows when it refuses a set of modes for its size names the largest
 * number of modes it takes. That number is {@link NMAController#CNMV_MAX_MODES}, the one the check itself compares
 * with, so the sentence cannot state one limit while the check applies another.
 *
 * <p>No controller instance, no window, no dialog: the sentence is built by a static function.</p>
 *
 * @author pierreb
 */
public class CnmvModeLimitMessageTest {

    /** The number after "a maximum of" is the constant's value. */
    @Test
    public void theSentenceNamesTheLimitTheCheckUses() {
        String message = NMAController.cnmvModeCountMessage();

        Matcher limit = Pattern.compile("a maximum of (\\d+) normal modes are supported").matcher(message);
        assertTrue("the sentence on the largest number of modes: " + message, limit.find());
        assertEquals(NMAController.CNMV_MAX_MODES, Integer.parseInt(limit.group(1)));
    }

    /** The rest of the dialog's text is as it was: the same words around the number. */
    @Test
    public void theWordsAroundTheLimitAreUnchanged() {
        assertEquals("<html><body>Too many or too few selected normal modes:<br />   - So far, combinations from 2 to"
                + " a maximum of " + NMAController.CNMV_MAX_MODES + " normal modes are supported<br />Please, try again."
                + "</body></html>", NMAController.cnmvModeCountMessage());
    }
}
