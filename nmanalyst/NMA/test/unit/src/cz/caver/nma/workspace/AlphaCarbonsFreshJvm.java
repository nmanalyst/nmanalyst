package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Chain;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.nma.model.ModeTrajectory;
import cz.caver.nma.model.NMAResult;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * A fresh JVM in which nothing has drawn the structure: the ranking's workers are the first to ask for
 * Chain.getAlphaCarbons, unless NMA has filled it on the calling thread. Writes the ranking's top twenty, or the failure,
 * into the file named by its argument.
 */
public final class AlphaCarbonsFreshJvm {

    private AlphaCarbonsFreshJvm() {
    }

    public static void main(String[] args) throws Exception {
        String answer;
        try {
            Class.forName(cz.caver.nma.SuiteBootstrapTest.class.getName());
            NetworkFixture.install();
            Structure s = NetworkFixture.open(NetworkFixture.outp(), "outp");
            NMAResult result = NetworkFixture.modes(s);
            List<String> chains = NetworkFixture.chosenChains(s);
            Tunnel tunnel = ReferenceNetData.caseStudyTunnel(s);
            List<Chain> chainObjects = s.getChains().stream().filter(c -> chains.contains(c.getIdentifier())).collect(Collectors.toList());
            NetworkFixture.nma.getInitialPositionMapByStruct(s, 0);
            ModeTrajectory traj = new ModeTrajectory.Builder(s, tunnel).chains(chainObjects).amplitude(5f).build();
            Map<String, String> v = new HashMap<>();
            ReferenceNetData.ranked(s, tunnel, traj, result, chains, v);
            answer = v.get("ranking_top20");
        } catch (Throwable t) {
            answer = "FAILED " + t;
        }
        Files.write(Paths.get(args[0]), answer.getBytes(StandardCharsets.UTF_8));
        System.exit(0);
    }
}
