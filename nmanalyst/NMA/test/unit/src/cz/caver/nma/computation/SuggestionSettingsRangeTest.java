package cz.caver.nma.computation;

import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * The Suggest's settings carry the sphere range: none is the whole tunnel, and settings without one read as before,
 * character for character; a range is carried and named in the settings' text (the two log lines that print it).
 */
public class SuggestionSettingsRangeTest {

    @Test
    public void settingsWithoutARangeAreTheWholeTunnelAndReadAsBefore() {
        assertNull(SuggestionSettings.defaults().getSphereRange());
        assertNull(SuggestionSettings.fullSidechain().getSphereRange());
        assertNull(SuggestionSettings.calphaOnly().getSphereRange());
        assertEquals("SuggestionSettings[mode=FULL_SIDECHAIN]", SuggestionSettings.fullSidechain().toString());
        assertEquals("SuggestionSettings[mode=CALPHA_ONLY]", SuggestionSettings.calphaOnly().toString());
        String automatic = new SuggestionSettings.Builder().algorithmMode(SuggestionSettings.AlgorithmMode.AUTOMATIC)
                .build().toString();
        assertEquals(String.format("SuggestionSettings[mode=AUTOMATIC, cumulative=%.0f%%, "
                + "sphereCoverage=%.0f%%, suspicious=%.2f, reliability=%.2f]", 80.0, 50.0, 0.20, 0.85), automatic);
        assertFalse(automatic.contains("spheres"));
        assertNull("a null range is the whole tunnel", new SuggestionSettings.Builder().sphereRange(null).build().getSphereRange());
    }

    @Test
    public void aRangeIsCarriedAndNamed() {
        SphereRange r = SphereRange.of(38, 55);
        SuggestionSettings full = new SuggestionSettings.Builder()
                .algorithmMode(SuggestionSettings.AlgorithmMode.FULL_SIDECHAIN).sphereRange(r).build();
        assertEquals(r, full.getSphereRange());
        assertEquals("SuggestionSettings[mode=FULL_SIDECHAIN, spheres=38 to 55]", full.toString());
        SuggestionSettings calpha = new SuggestionSettings.Builder()
                .algorithmMode(SuggestionSettings.AlgorithmMode.CALPHA_ONLY).sphereRange(r).build();
        assertEquals("SuggestionSettings[mode=CALPHA_ONLY, spheres=38 to 55]", calpha.toString());
        String automatic = new SuggestionSettings.Builder().algorithmMode(SuggestionSettings.AlgorithmMode.AUTOMATIC)
                .sphereRange(r).build().toString();
        assertTrue(automatic, automatic.startsWith("SuggestionSettings[mode=AUTOMATIC, cumulative="));
        assertTrue(automatic, automatic.endsWith(", spheres=38 to 55]"));
    }
}
