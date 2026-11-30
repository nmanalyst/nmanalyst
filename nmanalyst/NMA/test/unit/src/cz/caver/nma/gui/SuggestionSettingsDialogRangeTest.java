package cz.caver.nma.gui;

import cz.caver.nma.computation.SphereRange;
import cz.caver.nma.computation.SuggestionSettings;
import java.lang.reflect.Field;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.AbstractButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import org.junit.After;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * The Suggest dialog's "Tunnel spheres": the whole tunnel by default; From and To, in the chart's sphere numbers, only
 * when the box is unchecked; a range outside the tunnel or out of order is refused in the dialog with a message and
 * nothing is confirmed; a fitting range is given to the settings. The dialog is built and pressed on the screen's
 * thread, never shown, so no window waits for an answer.
 */
public class SuggestionSettingsDialogRangeTest {

    private SuggestionSettingsDialog dialog;

    @After
    public void dispose() throws Exception {
        if (dialog != null) {
            SuggestionSettingsDialog d = dialog;
            SwingUtilities.invokeAndWait(d::dispose);
            dialog = null;
        }
    }

    @Test
    public void theWholeTunnelIsTheDefaultAndRunsAsBefore() throws Exception {
        dialog = open(null, 56);
        assertTrue("whole tunnel checked", onEdt(() -> box().isSelected()));
        assertFalse("From disabled", onEdt(() -> from().isEnabled()));
        assertFalse("To disabled", onEdt(() -> to().isEnabled()));
        assertEquals("Tunnel tun_cl_025_1: spheres 0 to 55, as the chart's rows number them.", onEdt(() -> info().getText()));
        press("buttonRun");
        assertTrue("confirmed", dialog.isConfirmed());
        SuggestionSettings s = result();
        assertNull("no range", s.getSphereRange());
        assertEquals(SuggestionSettings.fullSidechain().toString(), s.toString());
    }

    @Test
    public void aFittingRangeIsGivenToTheSettings() throws Exception {
        dialog = open(null, 56);
        press("checkWholeTunnel");
        assertTrue("From enabled", onEdt(() -> from().isEnabled()));
        assertTrue("To enabled", onEdt(() -> to().isEnabled()));
        type(from(), "38");
        type(to(), "55");
        press("buttonRun");
        assertTrue("confirmed", dialog.isConfirmed());
        assertEquals(SphereRange.of(38, 55), result().getSphereRange());
        assertEquals(SuggestionSettings.AlgorithmMode.FULL_SIDECHAIN, result().getAlgorithmMode());
        assertEquals("", onEdt(() -> refusal().getText()));
    }

    @Test
    public void aRangeOutsideTheTunnelOrOutOfOrderIsRefusedInTheDialog() throws Exception {
        dialog = open(null, 56);
        press("checkWholeTunnel");
        String[][] cases = {
            {"38", "56", "Sphere 56 is outside this tunnel, whose spheres are 0 to 55."},
            {"40", "38", "From sphere 40 is after To sphere 38."},
            {"x", "55", "From sphere must be a whole number from 0 to 55."},
            {"38", "", "To sphere must be a whole number from 0 to 55."}};
        for (String[] c : cases) {
            type(from(), c[0]);
            type(to(), c[1]);
            press("buttonRun");
            assertFalse("nothing confirmed for " + c[0] + " to " + c[1], dialog.isConfirmed());
            assertNull("no settings for " + c[0] + " to " + c[1], result());
            String shown = onEdt(() -> refusal().getText());
            assertTrue("the message for " + c[0] + " to " + c[1] + " reads " + shown, shown.contains(c[2]));
        }
    }

    @Test
    public void aRememberedRangeIsOfferedAndCheckedAgainstThisTunnel() throws Exception {
        SuggestionSettings remembered = new SuggestionSettings.Builder().sphereRange(SphereRange.of(38, 55)).build();
        dialog = open(remembered, 56);
        assertFalse("box unchecked", onEdt(() -> box().isSelected()));
        assertEquals("38", onEdt(() -> from().getText()));
        assertEquals("55", onEdt(() -> to().getText()));
        dispose();
        // a shorter tunnel: the same numbers, refused at Run, never stretched or cut
        dialog = open(remembered, 30);
        assertEquals("55", onEdt(() -> to().getText()));
        press("buttonRun");
        assertFalse(dialog.isConfirmed());
        assertTrue(onEdt(() -> refusal().getText()).contains("Sphere 38 is outside this tunnel, whose spheres are 0 to 29."));
    }

    @Test
    public void resetGivesTheWholeTunnel() throws Exception {
        dialog = open(new SuggestionSettings.Builder().sphereRange(SphereRange.of(38, 55)).build(), 56);
        press("buttonResetDefaults");
        assertTrue("whole tunnel checked", onEdt(() -> box().isSelected()));
        assertFalse("From disabled", onEdt(() -> from().isEnabled()));
        press("buttonRun");
        assertTrue(dialog.isConfirmed());
        assertNull(result().getSphereRange());
    }

    @Test
    public void withNoKnownSpheresOnlyTheWholeTunnelIsOffered() throws Exception {
        dialog = open(null, -1);
        assertTrue(onEdt(() -> box().isSelected()));
        assertFalse(onEdt(() -> box().isEnabled()));
        assertFalse(onEdt(() -> from().isEnabled()));
        assertEquals("The tunnel's spheres are not known: the whole tunnel is ranked.", onEdt(() -> info().getText()));
        press("buttonRun");
        assertNull(result().getSphereRange());
    }

    // ---------------------------------------------------------------- the dialog, on the screen's thread

    private static SuggestionSettingsDialog open(SuggestionSettings initial, int sphereCount) throws Exception {
        AtomicReference<SuggestionSettingsDialog> d = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> d.set(new SuggestionSettingsDialog(null, initial, "tun_cl_025_1", sphereCount)));
        return d.get();
    }

    private JCheckBox box() throws Exception {
        return (JCheckBox) field("checkWholeTunnel");
    }

    private JTextField from() throws Exception {
        return (JTextField) field("fieldFromSphere");
    }

    private JTextField to() throws Exception {
        return (JTextField) field("fieldToSphere");
    }

    private JLabel info() throws Exception {
        return (JLabel) field("labelSphereRangeInfo");
    }

    private JLabel refusal() throws Exception {
        return (JLabel) field("labelSphereRangeRefusal");
    }

    private SuggestionSettings result() throws Exception {
        return (SuggestionSettings) field("result");
    }

    private Object field(String name) throws Exception {
        Field f = SuggestionSettingsDialog.class.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(dialog);
    }

    private void press(String button) throws Exception {
        AbstractButton b = (AbstractButton) field(button);
        SwingUtilities.invokeAndWait(b::doClick);
    }

    private static void type(JTextField field, String text) throws Exception {
        SwingUtilities.invokeAndWait(() -> field.setText(text));
    }

    private static <T> T onEdt(Callable<T> read) throws Exception {
        AtomicReference<T> out = new AtomicReference<>();
        AtomicReference<Exception> failed = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                out.set(read.call());
            } catch (Exception e) {
                failed.set(e);
            }
        });
        if (failed.get() != null) {
            throw failed.get();
        }
        return out.get();
    }
}
