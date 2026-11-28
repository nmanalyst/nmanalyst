package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import cz.caver.nma.CorrelationComputationManager;
import cz.caver.nma.NMAController;
import cz.caver.nma.gui.GUIState;
import cz.caver.nma.gui.correlation.CorrelationDataset;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.nma.model.ModeTrajectory;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAResult;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileReader;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import java.util.zip.GZIPInputStream;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.modules.InstalledFileLocator;
import org.openide.util.Lookup;
import static org.junit.Assert.assertNotNull;

/**
 * Real structures through the application's own reader and normal-mode code, for the tests of the network's nodes: the
 * files, the edited copies, the chain selection as the NMA window sets it, and the computations. The module system is
 * not booted; what stands in for the platform is what {@link RoundTrip} installs, a quiet render manager and a locator of
 * the residues' mass files.
 */
final class NetworkFixture {

    /** The real mass files, where the installed application has them under its cluster. */
    public static final class SourceTreeLocator extends InstalledFileLocator {

        @Override
        public File locate(String relativePath, String codeNameBase, boolean localized) {
            File file = new File(suite(), "NMA/release/" + relativePath);
            return file.exists() ? file : null;
        }
    }

    static NMAController nma;

    private NetworkFixture() {
    }

    static void install(Class<?>... more) throws Exception {
        List<Class<?>> services = new ArrayList<>(Arrays.asList(more));
        services.add(SourceTreeLocator.class);
        RoundTrip.install(services.toArray(new Class<?>[0]));
        nma = Lookup.getDefault().lookup(NMAController.class);
        assertNotNull(nma);
        Field theUnsafe = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        Field renderManager = NMAController.class.getDeclaredField("renderManager");
        renderManager.setAccessible(true);
        renderManager.set(nma, ((sun.misc.Unsafe) theUnsafe.get(null)).allocateInstance(KeptCorrelationFileSaveTest.QuietRenderManager.class));
        // what the preload's thread leaves, from the same files
        Field cache = NMAController.class.getDeclaredField("RESIDUE_MASS_CACHE");
        cache.setAccessible(true);
        @SuppressWarnings("unchecked")
        Map<String, Double> masses = (Map<String, Double>) cache.get(null);
        for (File child : new File(suite(), "NMA/release/data/residues").listFiles()) {
            try (BufferedReader in = new BufferedReader(new FileReader(child))) {
                for (String line; (line = in.readLine()) != null;) {
                    if (line.startsWith("mass")) {
                        masses.put(child.getName(), Double.parseDouble(line.replaceAll("[^0-9?!\\.]", "")));
                        break;
                    }
                }
            }
        }
        Field loaded = NMAController.class.getDeclaredField("MASS_DATA_LOADED");
        loaded.setAccessible(true);
        ((AtomicBoolean) loaded.get(null)).set(true);
    }

    /**
     * Installs as {@link #install} does, coloring as the application does (TestWorkspace.colourAsTheApplicationDoes):
     * NMAController then holds the tunnel coloring it looks up when built (NMAController 1812), as in the application,
     * and a load's restore step runs to its end. For the tests whose load restores a mode selection.
     */
    static void installColouring(Class<?>... more) throws Exception {
        TestWorkspace.colourAsTheApplicationDoes();
        install(more);
        Field held = NMAController.class.getDeclaredField("tunnelColorController");
        held.setAccessible(true);
        if (held.get(nma) == null) {
            // the services' lookup keeps one NMAController for the whole test JVM: built by an earlier class's session,
            // before any coloring could be built, it holds none; it gets the one its constructor finds in the application
            colouringBefore = null;
            colouringSet = true;
            held.set(nma, Lookup.getDefault().lookup(com.caversoft.tunnel.color.TunnelColorController.class));
        }
        assertNotNull("NMAController holds no tunnel coloring", held.get(nma));
    }

    /** What installColouring gave NMAController, taken back at uninstall so that later classes run as before. */
    private static Object colouringBefore;
    private static boolean colouringSet;

    static void uninstall() throws Exception {
        if (colouringSet) {
            Field held = NMAController.class.getDeclaredField("tunnelColorController");
            held.setAccessible(true);
            held.set(nma, colouringBefore);
            colouringSet = false;
        }
        // a real correlation computation leaves its chart's dataset in the CORRELATION slot (onCorrelationsComputed,
        // ensureCleanDataset): the next class starts without it
        nma.setDataset(cz.caver.nma.NMADataType.CORRELATION, null);
        RoundTrip.clearSession();
        RoundTrip.uninstall();
    }

    /** The suite's folder: the working directory or one above it. */
    static File suite() {
        for (File dir = new File(System.getProperty("user.dir")).getAbsoluteFile(); dir != null; dir = dir.getParentFile()) {
            if (new File(dir, "NMA/test/unit/data/structures").isDirectory()) {
                return dir;
            }
        }
        throw new AssertionError("no NMA/test/unit/data/structures at or above " + System.getProperty("user.dir"));
    }

    // ---------------------------------------------------------------- the files

    /** Raw 4TPO as deposited: HIS A 0 with C and O only, the substrate TRP A 505, HEM 501, waters, alternate locations. */
    static File raw4tpo() throws IOException {
        return gunzipped("4TPO");
    }

    static File bl8() throws IOException {
        return gunzipped("1BL8");
    }

    static File t3r() throws IOException {
        return gunzipped("1t3r");
    }

    static File z8o() throws IOException {
        return gunzipped("1z8o_A");
    }

    static File outp() {
        return new File(suite(), "NMA/test/txte_case_study/data/reference/output(1)_4tpo-2-2.pdb");
    }

    static File cqw() {
        return new File(suite(), "loader/test/unit/src/com/caversoft/loader/testdata/1cqw.pdb");
    }

    static File cqz() {
        return new File(suite(), "loader/test/unit/src/com/caversoft/loader/testdata/1cqz.pdb");
    }

    static File conformer(String name) {
        return new File(suite(), "NMA/test/txte_case_study/data/conformers/" + name + ".pdb");
    }

    private static File gunzipped(String name) throws IOException {
        File out = new File(RoundTrip.folder("pdb"), name + ".pdb");
        if (!out.isFile()) {
            try (GZIPInputStream in = new GZIPInputStream(new FileInputStream(new File(suite(), "NMA/test/unit/data/structures/" + name + ".pdb.gz")))) {
                Files.copy(in, out.toPath());
            }
        }
        return out;
    }

    static int sequenceNumber(String line) {
        return Integer.parseInt(line.substring(22, 26).trim());
    }

    /** A copy of a PDB file with its lines changed. Coordinates are never changed. */
    static File edited(File from, String name, UnaryOperator<List<String>> change) throws IOException {
        File out = new File(RoundTrip.folder("pdb"), name + ".pdb");
        Files.write(out.toPath(), change.apply(Files.readAllLines(from.toPath(), StandardCharsets.ISO_8859_1)), StandardCharsets.ISO_8859_1);
        return out;
    }

    /** outp with MET 88 as a selenomethionine: HETATM records, SD as SE, as a crystal structure has it. */
    static File outpWithMse() throws IOException {
        return edited(outp(), "outp_mse", lines -> lines.stream().map(l -> {
            if (l.startsWith("ATOM") && sequenceNumber(l) == 88) {
                String h = "HETATM" + l.substring(6, 17) + "MSE" + l.substring(20);
                return h.substring(12, 16).trim().equals("SD") ? h.substring(0, 12) + " SE " + h.substring(16, 76) + "SE" + h.substring(78) : h;
            }
            return l;
        }).collect(Collectors.toList()));
    }

    /** outp with residue 100 renumbered 99A, as in a Kabat-numbered loop: the reader merges it into ARG 99. */
    static File outpWithInsertionCode() throws IOException {
        return edited(outp(), "outp_ins", lines -> lines.stream().map(l
                -> l.startsWith("ATOM") && sequenceNumber(l) == 100 ? l.substring(0, 22) + "  99A" + l.substring(27) : l).collect(Collectors.toList()));
    }

    /** Raw 4TPO without HIS A 0, whose two atoms are all it has: the same CA atoms. */
    static File raw4tpoWithoutHis0() throws IOException {
        return edited(raw4tpo(), "4tpo_nohis", lines -> lines.stream().filter(l
                -> !(l.startsWith("ATOM") && l.charAt(21) == 'A' && sequenceNumber(l) == 0)).collect(Collectors.toList()));
    }

    /** 1CQW without the CA of ILE A 115. */
    static File cqwWithoutACa() throws IOException {
        return edited(cqw(), "1cqw_noca", lines -> lines.stream().filter(l
                -> !(l.startsWith("ATOM") && l.charAt(21) == 'A' && sequenceNumber(l) == 115 && l.substring(12, 16).trim().equals("CA"))).collect(Collectors.toList()));
    }

    /** 1T3R without the CA of ILE B 50. */
    static File t3rWithoutACaInB() throws IOException {
        return edited(t3r(), "1t3r_noca_b", lines -> lines.stream().filter(l
                -> !(l.startsWith("ATOM") && l.charAt(21) == 'B' && sequenceNumber(l) == 50 && l.substring(12, 16).trim().equals("CA"))).collect(Collectors.toList()));
    }

    /** A copy of a PDB file holding only the chain's records. */
    static File onlyChain(File from, String name, char chain) throws IOException {
        return edited(from, name, lines -> lines.stream().filter(l
                -> !(l.startsWith("ATOM") || l.startsWith("HETATM") || l.startsWith("TER")) || (l.length() > 21 && l.charAt(21) == chain)).collect(Collectors.toList()));
    }

    // ---------------------------------------------------------------- the session

    /**
     * Reads the file into the session under the name, with the chains chosen for the computation as the NMA window sets
     * them: every chain of the structure listed, the given ones selected; no chain given means all of them.
     */
    static Structure open(File pdb, String name, String... chosen) throws Exception {
        Structure structure = RoundTrip.open(pdb, name);
        return choose(structure, chosen);
    }

    static void chooseAllChains(Structure structure) throws Exception {
        choose(structure);
    }

    static Structure choose(Structure structure, String... chosen) throws Exception {
        nma.getIsStructAlternateMap().put(structure, structure.getAllAtoms().size() != structure.getAtoms().size());
        List<String> all = structure.getChains().stream().map(Chain::getIdentifier).collect(Collectors.toList());
        Field lists = NMAController.class.getDeclaredField("activeChainCompSelListByStruct");
        lists.setAccessible(true);
        @SuppressWarnings("unchecked")
        Map<Structure, List<String>> byStructure = (Map<Structure, List<String>>) lists.get(nma);
        byStructure.put(structure, new ArrayList<>(all));
        Set<Integer> indices = new HashSet<>();
        for (int i = 0; i < all.size(); i++) {
            if (chosen.length == 0 || Arrays.asList(chosen).contains(all.get(i))) {
                indices.add(i);
            }
        }
        nma.setActiveSelectedChainCompSelListIndicesByStruct(structure, indices, false);
        nma.setGuiStateByStruct(new GUIState(), structure);
        return structure;
    }

    /** Takes a structure out of the session, with its heavy results, as the application's removal does. */
    static void close(Structure structure) throws Exception {
        latest().remove(structure);
        // on the screen's thread, waiting for its end, as StructureController tells its listeners in the application
        cz.caver.nma.OnScreen.run(() -> nma.structureRemoved(new com.caversoft.structure.controller.StructureEvent(RoundTrip.structures, structure)));
        RoundTrip.isolate();
        javax.swing.SwingUtilities.invokeAndWait(() -> RoundTrip.structures.removeStructure(structure));
    }

    static List<String> chosenChains(Structure structure) {
        return new ArrayList<>(nma.getActiveChainCompSelectionByStruct(structure));
    }

    /** The network's nodes as the application lists them for the chosen chains. */
    static List<Atom> nodes(Structure structure) {
        return nma.getStructureCAlphaAtomsByChainString(chosenChains(structure), nma.getStructureAllAtoms(structure));
    }

    static List<Residue> nodeResidues(Structure structure) {
        return new ArrayList<>(new LinkedHashSet<>(nodes(structure).stream().map(Atom::getResidue).collect(Collectors.toList())));
    }

    /** Chain:number, the residue's name left out: what a saved row and the tests name a residue by. */
    static String id(Residue r) {
        return r.getChain().getIdentifier() + ":" + r.getIdentifier() + r.getSequenceNumber();
    }

    static List<String> ids(Collection<Residue> residues) {
        return residues.stream().map(NetworkFixture::id).collect(Collectors.toList());
    }

    static List<String> sortedIds(Collection<Residue> residues) {
        return residues.stream().sorted().map(NetworkFixture::id).collect(Collectors.toList());
    }

    @SuppressWarnings("unchecked")
    static Map<Structure, NMAResult> latest() throws Exception {
        Field f = NMAController.class.getDeclaredField("latestCompletedNMAResultMap");
        f.setAccessible(true);
        return (Map<Structure, NMAResult>) f.get(nma);
    }

    /** The real computation, made the structure's latest result, with its real masses as the application then loads them. */
    static NMAResult modes(Structure structure) throws Exception {
        NMAResult result = nma.compNormalModes(structure);
        latest().put(structure, result);
        if (result.getNMAs().getResidueMassHashMap().isEmpty()) {
            result.getNMAs().loadMassesDataFromFile();
        }
        nma.setTempComputedForChainListByStruct(structure, chosenChains(structure));
        return result;
    }

    /** The real correlation computation of the result's modes for the chains, without its publish. */
    static CorrelationDataset correlations(NMAResult result, List<String> chains) throws Exception {
        Class<?> reporterClass = Class.forName(NMAController.class.getName() + "$CorrelationProgressReporter");
        Constructor<?> newReporter = reporterClass.getDeclaredConstructor(Structure.class, ProgressHandle.class, CorrelationComputationManager.class);
        newReporter.setAccessible(true);
        ProgressHandle handle = ProgressHandleFactory.createHandle("correlations of " + result.getStructure().getName());
        handle.start(100);
        Object reporter = newReporter.newInstance(result.getStructure(), handle, new CorrelationComputationManager());
        Method compCorrs = NMAController.class.getMethod("compCorrs", NMAResult.class, List.class, reporterClass);
        CorrelationDataset dataset;
        try {
            dataset = (CorrelationDataset) compCorrs.invoke(nma, result, chains, reporter);
        } catch (java.lang.reflect.InvocationTargetException wrapped) {
            // the computation's own exception, so that a failure names its cause
            if (wrapped.getCause() instanceof Exception) {
                throw (Exception) wrapped.getCause();
            }
            throw wrapped;
        }
        handle.finish();
        return dataset;
    }

    // ---------------------------------------------------------------- frames and tunnels

    /** A structure with its modes and what its frames need. */
    static final class Prepared {

        final Structure structure;
        final NMAResult result;
        final List<Chain> chains;
        final List<Atom> nodes;
        final ModeTrajectory trajectory;

        Prepared(File pdb, String name, Tunnel tunnel, String... chosen) throws Exception {
            structure = open(pdb, name, chosen);
            result = modes(structure);
            List<String> names = chosenChains(structure);
            chains = structure.getChains().stream().filter(c -> names.contains(c.getIdentifier())).collect(Collectors.toList());
            nma.getInitialPositionMapByStruct(structure, 0);
            trajectory = new ModeTrajectory.Builder(structure, tunnel).chains(chains).amplitude(5f).build();
            nodes = nma.getStructureCAlphaAtomsByChain(structure, chains, nma.getStructureAllAtoms(structure));
        }

        /** The frame of one mode at the coefficient, as the trajectory's loop builds it. */
        Map<Atom, Vector3f> frame(int modeNumber, float coefficient) throws Exception {
            return frame(new int[]{modeNumber}, new float[]{coefficient});
        }

        Map<Atom, Vector3f> frame(int[] modeNumbers, float[] coefficients) throws Exception {
            List<NMA> modes = new ArrayList<>();
            List<Float> c = new ArrayList<>();
            for (int i = 0; i < modeNumbers.length; i++) {
                modes.add(mode(result, modeNumbers[i]));
                c.add(coefficients[i]);
            }
            Map<Atom, Vector3f> ca = trajectory.computeSnapshot(nodes, modes, c);
            return trajectory.rebuildSCKabsch(ca, nodes, ModeTrajectory.getTrajectoryNeighborSpan());
        }

        Map<Atom, Vector3f> caOnly(int modeNumber, float coefficient) throws Exception {
            return trajectory.computeSnapshot(nodes, new ArrayList<>(Arrays.asList(mode(result, modeNumber))), new ArrayList<>(Arrays.asList(coefficient)));
        }
    }

    /** A tunnel of the given spheres, as a run gives one, belonging to the structure. */
    static Tunnel tunnel(Structure structure, String name, List<Vector4f> spheres) {
        TunnelSnapshot snapshot = new TunnelSnapshot(1, 0);
        for (Vector4f sphere : spheres) {
            snapshot.addSphere(sphere);
        }
        Tunnel tunnel = new Tunnel(1) {
            @Override
            public Structure getStructure() {
                return structure;
            }
        };
        tunnel.setName(name);
        tunnel.addTunnelSnapshot(snapshot);
        return tunnel;
    }

    // ---------------------------------------------------------------- the rule, as the tests read it

    private static Atom named(Residue r, String name) {
        for (Atom a : r.getAtoms()) {
            if (a.getName().equals(name)) {
                return a;
            }
        }
        return null;
    }

    private static boolean peptideBond(Residue first, Residue second) {
        Atom c = named(first, "C");
        Atom n = named(second, "N");
        if (c == null || n == null) {
            return false;
        }
        javax.vecmath.Vector3f d = new javax.vecmath.Vector3f(c.getPosition(0));
        d.sub(n.getPosition(0));
        return d.length() < 1.8f;
    }

    /** The node rule without its chain: a residue of the polymer, with a CA, named as an amino acid. */
    static boolean isPolymerResidueWithCa(Residue r) {
        Atom ca = named(r, "CA");
        if (!r.isAminoAcid() || ca == null || !ca.isCarbon()) {
            return false;
        }
        if (r.getAtoms().stream().anyMatch(a -> !a.isHetero())) {
            return true;
        }
        List<Residue> list = r.getChain().getResidues();
        int i = list.indexOf(r);
        return (i > 0 && peptideBond(list.get(i - 1), r)) || (i + 1 < list.size() && peptideBond(r, list.get(i + 1)));
    }

    /** The nodes the rule gives for the structure's chosen chains, in residue order. */
    static List<Residue> ruleResidues(Structure s) {
        List<String> chains = chosenChains(s);
        return s.getResidues().stream().filter(r -> chains.contains(r.getChain().getIdentifier()) && isPolymerResidueWithCa(r))
                .sorted().collect(Collectors.toList());
    }

    // ---------------------------------------------------------------- hashes

    static String sha256(String text) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) {
                sb.append(String.format(Locale.ROOT, "%02x", b));
            }
            return sb.toString();
        } catch (java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    /** The modes with the given 1-based numbers. */
    static NMA mode(NMAResult result, int number) {
        return result.getNMAs().getNMAList().get(number - 1);
    }
}
