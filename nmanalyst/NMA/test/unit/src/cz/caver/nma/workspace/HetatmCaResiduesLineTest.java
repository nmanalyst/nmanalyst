package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * A residue written as HETATM with atoms named N, CA and C is no node of the elastic network: a modified residue inside
 * a chain (MSE) or a free amino acid (raw 4TPO's TRP505). Its atoms stay where they are in every frame. When modes are
 * computed through the application's Compute path, one log line and one status line name such residues of the chosen
 * chains, ten at most, and the status line is the one left when the computation has ended. A heme (its CAA to CAD) and a
 * structure without such a residue get no line. Lines start with "HETCA|".
 */
public class HetatmCaResiduesLineTest {

    static final String TEXT = " HETATM residues with a C-alpha are not part of the elastic network and stay fixed: ";

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install();
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.uninstall();
    }

    @Before
    public void noLines() {
        RoundTrip.log.lines.clear();
    }

    /**
     * The modes computed for the file through the Compute path (computeNormalModesAsync), to its callback and a drained
     * screen queue: the log lines that hold the text, every status line set meanwhile, and the status line left at the end.
     */
    static List<List<String>> compute(File pdb, String name) throws Exception {
        Structure s = NetworkFixture.open(pdb, name);
        List<String> status = new java.util.concurrent.CopyOnWriteArrayList<>();
        javax.swing.event.ChangeListener l = e -> status.add(org.openide.awt.StatusDisplayer.getDefault().getStatusText());
        org.openide.awt.StatusDisplayer.getDefault().addChangeListener(l);
        String last;
        try {
            java.util.concurrent.CompletableFuture<Object> published = new java.util.concurrent.CompletableFuture<>();
            NetworkFixture.nma.computeNormalModesAsync(s, published::complete).get(300, java.util.concurrent.TimeUnit.SECONDS);
            published.get(60, java.util.concurrent.TimeUnit.SECONDS);
            javax.swing.SwingUtilities.invokeAndWait(() -> {
            });
            last = org.openide.awt.StatusDisplayer.getDefault().getStatusText();
        } finally {
            org.openide.awt.StatusDisplayer.getDefault().removeChangeListener(l);
            NetworkFixture.close(s);
        }
        List<String> log = new ArrayList<>(RoundTrip.log.lines).stream().filter(x -> x.contains(TEXT)).collect(Collectors.toList());
        List<String> shown = status.stream().filter(x -> x != null && x.contains(TEXT)).collect(Collectors.toList());
        System.out.println("HETCA|" + name + "|log " + log + "|status " + shown + "|left at the end: " + last);
        return Arrays.asList(log, shown, Arrays.asList(String.valueOf(last)));
    }

    static void named(File pdb, String name, String line) throws Exception {
        List<List<String>> found = compute(pdb, name);
        assertEquals(name + ": one log line", 1, found.get(0).size());
        assertTrue(name + ": the log line is " + line + ", not " + found.get(0), found.get(0).get(0).endsWith(line));
        assertEquals(name + ": one status line names them", 1, found.get(1).size());
        assertEquals(name + ": the status line left when the computation has ended", line, found.get(2).get(0));
    }

    @Test
    public void raw4tpoNamesItsFreeTryptophanOnly() throws Exception {
        named(NetworkFixture.raw4tpo(), "hetca_4tpo", "hetca_4tpo: 1" + TEXT + "A:TRP505.");
    }

    @Test
    public void aSelenomethionineInsideTheChainIsNamed() throws Exception {
        named(NetworkFixture.outpWithMse(), "hetca_mse", "hetca_mse: 1" + TEXT + "A:MSE88.");
    }

    @Test
    public void aHemeAndAPlainChainGetNoLine() throws Exception {
        for (Object[] c : new Object[][]{{NetworkFixture.z8o(), "hetca_1z8o"}, {NetworkFixture.outp(), "hetca_outp"}}) {
            List<List<String>> found = compute((File) c[0], (String) c[1]);
            assertEquals(c[1] + ": no log line", new ArrayList<String>(), found.get(0));
            assertEquals(c[1] + ": no status line", new ArrayList<String>(), found.get(1));
        }
    }

    /** Twelve residues of outp written as HETATM MSE: ten named, then the count of the others. */
    @Test
    public void moreThanTenAreCountedAfterTheTenth() throws Exception {
        List<Integer> numbers = Arrays.asList(10, 20, 30, 40, 50, 60, 70, 80, 90, 100, 110, 120);
        File copy = NetworkFixture.edited(NetworkFixture.outp(), "outp_mse12", lines -> lines.stream().map(l
                -> l.startsWith("ATOM") && numbers.contains(NetworkFixture.sequenceNumber(l)) ? "HETATM" + l.substring(6, 17) + "MSE" + l.substring(20) : l)
                .collect(Collectors.toList()));
        String ten = numbers.subList(0, 10).stream().map(n -> "A:MSE" + n).collect(Collectors.joining(", "));
        named(copy, "hetca_12", "hetca_12: 12" + TEXT + ten + " and 2 more.");
    }
}
