package cz.caver.nma.batch;

import cz.caver.nma.BuildInfo;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import javax.script.ScriptEngine;
import javax.script.ScriptEngineManager;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.assertEquals;

/**
 * The exports that write provenance carry the build that made them (T24): the sign-scan verification manifest (the
 * triple's and the ladder's) and the chain probe's manifest.
 */
public class BuildInManifestsTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private static String build(File manifest) throws Exception {
        ScriptEngine js = new ScriptEngineManager().getEngineByName("javascript");
        js.put("t", new String(Files.readAllBytes(manifest.toPath()), StandardCharsets.UTF_8));
        return String.valueOf(js.eval("JSON.parse(t).build"));
    }

    @Test
    public void theVerificationManifestCarriesTheBuild() throws Exception {
        File manifest = new File(tmp.getRoot(), "manifest.json");
        SignScanVerificationBatch.writeManifest(manifest, tmp.getRoot(), true, "outp", "tunnel",
                Arrays.asList(7, 8), new ArrayList<>());
        assertEquals(BuildInfo.line(), build(manifest));
    }

    @Test
    public void theChainManifestCarriesTheBuild() throws Exception {
        File manifest = new File(tmp.getRoot(), "chain.json");
        SignScanChainBatch.writeManifest(manifest, tmp.getRoot(), true, new ArrayList<>());
        assertEquals(BuildInfo.line(), build(manifest));
    }
}
