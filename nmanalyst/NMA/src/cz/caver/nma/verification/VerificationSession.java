package cz.caver.nma.verification;

import com.caversoft.caverapi.caver3.api.Caver3Params;
import com.caversoft.color.gui.ColorableComponent;
import com.caversoft.log.LogController;
import com.caversoft.log.LogListener;
import com.caversoft.sites.Site;
import com.caversoft.sites.SiteController;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.tunnel.color.TunnelColorController;
import com.caversoft.tunnel.color.TunnelColoringGroup;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.controller.TunnelEvent;
import com.caversoft.tunnel.controller.TunnelListener;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.tunnel.model.TunnelSnapshot;
import com.caversoft.tunnel.util.TunnelUtils;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionController;
import cz.caver.gui.tunnel.ResidueTypePanel;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataType;
import cz.caver.nma.SuggestionResult;
import cz.caver.nma.computation.SuggestionSettings;
import cz.caver.nma.gui.CombineNMAPanel;
import cz.caver.nma.gui.CombineNMAPlot;
import cz.caver.nma.gui.CombineNMATopComponent;
import cz.caver.nma.gui.SingleNMAPanel;
import cz.caver.nma.gui.SingleNMATopComponent;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.util.ModeSelectionMarks;
import cz.caver.visualization.dataitem.DefaultStringDataItem;
import cz.caver.workspace.WorkspaceController;
import cz.caver.workspace.WorkspaceStateListener;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import cz.visitlab.gui.molecule.structure.StructurePanel;
import cz.visitlab.gui.molecule.structure.StructureTopComponent;
import cz.visitlab.gui.molecule.tunnel.TunnelResultPanel;
import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Rectangle2D;
import java.beans.PropertyChangeListener;
import java.io.File;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;
import javax.swing.AbstractButton;
import javax.swing.Action;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JSlider;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.openide.LifecycleManager;
import org.openide.awt.StatusDisplayer;
import org.openide.util.Lookup;
import org.openide.util.lookup.Lookups;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;

/**
 * The verification session of round BZ apply 13: apply 12's plan for the final application session, run inside the
 * application by the {@link VerificationSessionHook}, then the application quits without saving.
 * <p>
 * Rules it keeps (round BZ apply 13): it acts through the code a user's action runs (an action object, or a synthetic
 * event dispatched on the event thread to the real component: a button's doClick, a spinner editor's commit, a
 * mouse event); it bypasses only modal dialogs (the file choosers of Load and Save Workspace, the colour chooser,
 * "Reload results?"), by calling the method the dialog's button calls, and notes it each time; it never sets in a
 * controller what a user could only set through a window; what it reads by reflection it only reads, and a class or
 * field it cannot find gives NOT_READ, never PASS. It works on copies of the study workspaces in the output folder,
 * saves only under _BZ12 names there, never over an original, and writes under ~/nmanalyst only the prepared
 * config.txt files of apply 12's plan. It never creates the Tunnel window: it opens it through the user's action only
 * where that action is registered (Pierre's local build) and otherwise skips the tunnel steps. A FAIL does not stop
 * it; a step that depends on a failed one is skipped and logged.
 * <p>
 * The NMA module sees only the public packages of the modules it depends on, so the tunnel panel, its colour swatch
 * and the included-items panel of the Tunnel window (classes of packages that are not public, or with a supertype in
 * a module NMA does not depend on) are reached by reflection, read only, or through the public ColorableComponent.
 */
final class VerificationSession implements Runnable {

    // ---- the study -------------------------------------------------------------------------------------------------

    static final String WS_H = "NMAnalyst_4tpo()_Tunnels_tun-cl-0025_MODES_SNMV_rankingAvgOv_1_noSNMV_H.cws";
    static final String WS_6
            = "NMAnalyst_4TPO_FG-BC-Loops_modes_10_21_-22_-29_-48_-73_tun_cl_002_SNMV_CNMV-amplitude-6_new-build_fixed-sphere-radius_6.cws";
    static final String WS_NOSNMV = "NMAnalyst_4tpo()_Tunnels_tun-cl-0025_MODES_SNMV_rankingAvgOv_1_noSNMV.cws";
    static final String WS_1CQW = "1cqw_roundtrip.cws";
    /** The workspace loaded fresh on 27 September, whose CNMV at 7 then 6 was saved as _6 (the golden's source). */
    static final String WS_4
            = "NMAnalyst_4TPO_FG-BC-Loops_modes_10_21_-22_-29_-48_-73_tun_cl_002_SNMV_CNMV-amplitude-6_new-build_fixed-sphere-radius_4.cws";

    // Tunnels by their result and their name (round BZ apply 15, 3(a); apply 16, 2): every set of the study holds a
    // tun_cl_025_1; the study's is the frozen run's, named by its output folder. The golden's tunnel belongs to the set of
    // separated tunnels of _6 and _4, loaded from a PDB, whose result has no output folder.
    static final TunnelChoice STUDY_TUNNEL = new TunnelChoice("out_20260815230618_outp", "tun_cl_025_1");
    static final TunnelChoice GOLDEN_TUNNEL = TunnelChoice.separated("outp_tun_cl_002_1");

    /** The frozen run's starting point (its config.txt, typed on 15 August), X, Y, Z. */
    static final String[] FROZEN_STARTING_POINT = {"50.137", "20.023", "71.007"};

    static final String NMA_TC = "NMATopComponent";
    static final String SNMV_TC = "SingleNMATopComponent";
    static final String CNMV_TC = "CombineNMATopComponent";
    static final String TUNNEL_TC = "TunnelTopComponent";
    static final String TUNNEL_ACTION = "cz.caver.gui.tunnel.TunnelComputationToggleAction";
    static final String TUNNEL_GRAPH_CONTROLLER = "cz.caver.tunnelgraph.tunnels.TunnelGraphController";
    static final String TUNNEL_PANEL = "cz.visitlab.gui.molecule.tunnel.TunnelPanel";
    static final String DYNAMICS_TC = "DynamicsTopComponent";
    static final String DYNAMICS_ACTION = "cz.caver.gui.structure.dynamics.DynamicsTopComponent";

    // Checked against the session logs (round BZ apply 14, 2(a)): each timeout is at least three times the longest
    // logged duration of its task (load 31 s + 19 s, save 13 s, SNMV at range 106 8 s, Suggest 2 s, CNMV 7 s, tunnel
    // run 15 s). No log times the watcher; it polls every 10 s, so its timeout is three polls.
    private static final long LOAD_TIMEOUT = 150_000L;
    private static final long SAVE_TIMEOUT = 120_000L;
    private static final long WATCHER_TIMEOUT = 30_000L;
    private static final long WINDOW_TIMEOUT = 10_000L;
    private static final long SNMV_TIMEOUT = 60_000L;
    private static final long SUGGEST_TIMEOUT = 30_000L;
    private static final long CNMV_TIMEOUT = 60_000L;
    private static final long TUNNEL_RUN_TIMEOUT = 180_000L;

    private final File out;
    private final String planValue;
    private final SessionPlan plan;
    private final File home = new File(System.getProperty("user.home"));
    private final File workspaceDir = new File(home, "nmanalyst/workspace");
    private final File caverConfig = new File(home, "nmanalyst/caver3/config.txt");
    private final File prepared = new File(home, "bz_scratch/apply12/app");

    private SessionRecorder rec;
    private SessionGuard guard;
    private final Map<String, File> originals = new LinkedHashMap<>();
    private final Map<String, File> copies = new LinkedHashMap<>();
    private final Map<String, String> shaBefore = new LinkedHashMap<>();

    /** Lines of the application log the session needs, with their order number (a log observer only enqueues). */
    private final ConcurrentLinkedQueue<String[]> logLines = new ConcurrentLinkedQueue<>();
    private final AtomicLong logSeq = new AtomicLong();
    private static final List<String> LOG_MARKERS = Arrays.asList(
            "Default (gray)", "Cannot find original PDB", "Using FALLBACK PDB", "Found original PDB for placeholder",
            "Attempting to load base structure for placeholder", "Workspace loading process fully completed",
            "Workspace successfully loaded from", "COMPOSITION_SUGGESTION computation cleanup triggered",
            "Displaying suggestion results for tunnel", "draw() entering main render path",
            "compute: clustering threshold for this run", "clusters using clustering_threshold",
            "Sphere header found via spatial index", "CNMV selection click", "RANK_DUMP rank=",
            "Creating thread pool with", "Cached SNMV dataset", "CNMV amplitude scaling", "propertyName=clusteringThreshold",
            "propertyName=includedResidueTypes", "propertyName=excludedResidues", "propertyName=excludedAtoms",
            "Starting to load Single NMA file", "Successfully applied trajectory data");

    /**
     * @param planValue the value of {@link SessionPlan#PROPERTY}: which plan to run (the full one when null)
     */
    VerificationSession(File out, String planValue) {
        this.out = out;
        this.planValue = planValue;
        this.plan = SessionPlan.from(planValue);
    }

    // ================================================================================================================
    // The run
    // ================================================================================================================

    @Override
    public void run() {
        List<String> header = new ArrayList<>();
        try {
            if (!out.isDirectory() && !out.mkdirs()) {
                return;
            }
            rec = new SessionRecorder(out);
            header.add("Output folder: " + out.getAbsolutePath());
            header.add("Plan: " + (plan == null ? "none (" + SessionPlan.PROPERTY + "=" + planValue + " names no plan)" : plan.label()));
            header.add("Started: " + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date()));
            rec.step("0", "preparation");
            if (plan == null) {
                rec.note(SessionPlan.PROPERTY + "=" + planValue + " names no plan: nothing is run");
                return;
            }
            rec.note("plan " + plan.label());
            prepare(header);
            watchLog();
            waitForWorkspaceModule();
            switch (plan) {
                case G1:
                    planGolden(WS_6, GOLDEN_TUNNEL, false);
                    break;
                case G1B:
                    planGolden(WS_6, GOLDEN_TUNNEL, true);
                    break;
                case G2:
                    planGolden(WS_4, GOLDEN_TUNNEL, false);
                    break;
                case S1:
                    planStudySnmv();
                    break;
                default:
                    runFullPlan();
                    break;
            }
        } catch (Throwable t) {
            if (rec != null) {
                rec.note("the session stopped on an unexpected error: " + t);
            }
        } finally {
            finish(header);
        }
    }

    /** The full plan (plan F): round BZ apply 12's session, steps 1 to 8. */
    private void runFullPlan() throws Exception {
        boolean tunnel = step1Start();
        boolean h = step2LoadH(tunnel);
        boolean six = step3Load6(tunnel);
        step4Cnmv(six);
        step5NoSnmv();
        step6Load1cqw();
        step7Optional();
        step8TunnelRuns(tunnel, h);
    }

    /** Plans G1, G1b and G2: one workspace loaded alone, its golden candidate computed and saved. */
    private void planGolden(String workspace, TunnelChoice golden, boolean frameToReference) throws Exception {
        rec.step("4", "the golden candidate from the copy of " + workspace + " loaded alone"
                + (frameToReference ? ", the displayed frame first set to the reference snapshot" : ""));
        if (!load("4", workspace)) {
            rec.skip("4-after", "the golden candidate", "the load failed");
            return;
        }
        goldenCandidate(workspace, golden, frameToReference, false);
    }

    /** Plan S1: the copy of _noSNMV loaded alone, the study's SNMV computed and saved, then Suggest. */
    private void planStudySnmv() throws Exception {
        rec.step("5", "the study's SNMV from the copy of _noSNMV loaded alone, saved, then Suggest");
        if (!load("5", WS_NOSNMV)) {
            rec.skip("5-after", "the SNMV and Suggest", "the _noSNMV load failed");
            return;
        }
        studySnmv(false);
    }

    // ---- preparation -------------------------------------------------------------------------------------------------

    private void prepare(List<String> header) throws Exception {
        File copyDir = new File(out, "workspaces");
        if (!copyDir.isDirectory() && !copyDir.mkdirs()) {
            throw new IllegalStateException("cannot create " + copyDir);
        }
        for (String name : Arrays.asList(WS_H, WS_6, WS_NOSNMV, WS_1CQW, WS_4)) {
            File original = new File(workspaceDir, name);
            originals.put(name, original);
            String sha = SessionGuard.sha256(original);
            shaBefore.put(name, sha);
            header.add("Original " + name + " sha256 before: " + sha);
            if (!original.isFile()) {
                rec.check(new SessionCheck("0", "original_present:" + name, true, false, SessionCheck.Verdict.FAIL, null));
                continue;
            }
            // round BZ apply 13, 2(g): a copy resolves every file as the original does (nothing in a load depends on
            // the .cws folder), so the session loads copies in its output folder
            File copy = new File(copyDir, name);
            if (!copy.isFile()) {
                Files.copy(original.toPath(), copy.toPath(), StandardCopyOption.COPY_ATTRIBUTES);
            }
            copies.put(name, copy);
            rec.check(SessionCheck.compare("0", "copy_sha256:" + name, sha, SessionGuard.sha256(copy)));
        }
        List<File> protectedFiles = new ArrayList<>(originals.values());
        protectedFiles.addAll(copies.values());
        guard = new SessionGuard(out, protectedFiles);
        rec.note("tunnel window registered in this build: " + (tunnelAction() != null));
    }

    private void finish(List<String> header) {
        try {
            if (rec == null) {
                return;
            }
            rec.step("9", "originals unchanged, summary, quit");
            for (Map.Entry<String, File> e : originals.entrySet()) {
                String after = SessionGuard.sha256(e.getValue());
                header.add("Original " + e.getKey() + " sha256 after: " + after);
                rec.check(SessionCheck.compare("9", "original_sha256_unchanged:" + e.getKey(), shaBefore.get(e.getKey()), after));
            }
            header.add("Finished: " + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date()));
            rec.summary(header);
        } catch (Throwable t) {
            // the summary is best effort; the quit below must still happen
        }
        quitWithoutSaving();
    }

    // ---- step 1 ----------------------------------------------------------------------------------------------------

    private boolean step1Start() throws Exception {
        rec.step("1", "start (apply 10 A, after a start; apply 8e step 11 needs the NMA window closed at start-up)");
        rec.check(SessionCheck.compare("1", "nma_window_open_at_start", false, openedTc(NMA_TC) != null));
        rec.check(SessionCheck.compare("1", "tunnel_window_open_at_start", false, openedTc(TUNNEL_TC) != null));
        if (tunnelAction() == null) {
            rec.skip("1-tunnel", "Tunnel window steps",
                    "the Tunnel window is not registered in this build (the tracked tree keeps it unregistered)");
            return false;
        }
        if (!setTunnelWindowOpen(true)) {
            rec.check(new SessionCheck("1", "tunnel_window_opened", true, false, SessionCheck.Verdict.FAIL, null));
            return false;
        }
        readTunnelSpinner("1", "3.5");
        png("1", "tunnel_window", openedTc(TUNNEL_TC));
        return true;
    }

    // ---- step 2 ----------------------------------------------------------------------------------------------------

    private boolean step2LoadH(boolean tunnel) throws Exception {
        rec.step("2", "load _H with the Tunnel window open (apply 10 A; apply 11 check 1, load 1; apply 8e step 11)");
        long mark = logSeq.get();
        boolean loaded = load("2", WS_H);
        if (!loaded) {
            rec.skip("2-after", "readings after the _H load", "the _H load failed");
            return false;
        }
        if (tunnel) {
            waitForTunnelSpinner("2", "2.5");
            readTunnelSpinner("2", "2.5");
            png("2", "tunnel_window", openedTc(TUNNEL_TC));
        }
        recordLogCount("2", "log_propertyChange_clusteringThreshold", "propertyName=clusteringThreshold", mark);
        // apply 8e step 11: the NMA window, closed at start-up, opened after the load
        if (openWindowByName("Normal Mode Analysis", NMA_TC)) {
            TopComponent nma = openedTc(NMA_TC);
            AtomicReference<String> label = new AtomicReference<>();
            SessionUi.waitFor(() -> {
                SessionUi.Read r = SessionUi.read(nma, "maxModeSlider1");
                label.set(r.found() ? ((JLabel) r.value).getText() : null);
                return "1221".equals(label.get());
            }, WINDOW_TIMEOUT);
            SessionUi.Read r = SessionUi.onEdt(() -> SessionUi.read(nma, "maxModeSlider1"));
            if (!r.found()) {
                rec.check(SessionCheck.notRead("2", "nma_slider_right_label", "1221", r.missing));
            } else {
                rec.check(SessionCheck.compare("2", "nma_slider_right_label", "1221", label.get()));
            }
            png("2", "nma_window", nma);
        } else {
            rec.check(new SessionCheck("2", "nma_window_opened", true, false, SessionCheck.Verdict.FAIL, null));
        }
        panelCounts("2");
        return true;
    }

    // ---- step 3 ----------------------------------------------------------------------------------------------------

    private boolean step3Load6(boolean tunnel) throws Exception {
        rec.step("3", "close the Tunnel window, load _6, open the Tunnel window (apply 10 A again; apply 11 check 1, load 2)");
        if (tunnel) {
            rec.check(SessionCheck.compare("3", "tunnel_window_closed_before_load", true, setTunnelWindowOpen(false)));
        }
        long mark = logSeq.get();
        boolean loaded = load("3", WS_6);
        if (!loaded) {
            return false;
        }
        recordLogCount("3", "log_cannot_find_original_pdb_at_6_load", "Cannot find original PDB", mark);
        if (tunnel) {
            // the watcher reloads config.txt while the window is closed; the window, opened afterwards, shows it
            SessionUi.waitFor(() -> caverParams() != null && caverParams().getClusteringThreshold() == 3.5, WATCHER_TIMEOUT);
            rec.check(SessionCheck.compare("3", "tunnel_window_opened_after_load", true, setTunnelWindowOpen(true)));
            readTunnelSpinner("3", "3.5");
            png("3", "tunnel_window", openedTc(TUNNEL_TC));
        }
        panelCounts("3");
        return true;
    }

    // ---- step 4 ----------------------------------------------------------------------------------------------------

    private void step4Cnmv(boolean six) throws Exception {
        rec.step("4", "the golden candidate on _6 (apply 9 checks 3 and 4; apply 11 check 1, a swatch in the second workspace)");
        if (!six) {
            rec.skip("4", "the golden candidate on _6", "the _6 load failed");
            return;
        }
        goldenCandidate(WS_6, GOLDEN_TUNNEL, false, true);
    }

    /**
     * The golden candidate on a loaded workspace: the CNMV at 7 then 6 on its golden tunnel (chosen by folder and name),
     * each compute preceded by the record of what the chart will read, then saved under a _BZ12 name. With
     * frameToReference the displayed frame is first set to the reference snapshot; with full (plan F) the CNMV header
     * click and a swatch recolour follow.
     */
    private void goldenCandidate(String workspace, TunnelChoice golden, boolean frameToReference, boolean full) throws Exception {
        Structure outp = selectedStructure();
        if (outp == null) {
            rec.check(new SessionCheck("4", "one_active_structure", "outp", null, SessionCheck.Verdict.FAIL, null));
            rec.skip("4-cnmv", "CNMV computes", "no single active structure");
            return;
        }
        NMAController nmac = NMAController.getDefault();
        List<Integer> modes = SessionUi.onEdt(() -> {
            NMACombination c = nmac.getActiveCombinationByStruct(outp);
            List<Integer> n = new ArrayList<>();
            if (c != null) {
                for (NMA m : c.getNmaSet()) {
                    n.add(m.getNumber() + 1);
                }
            }
            Collections.sort(n);
            return n;
        });
        rec.check(SessionCheck.compare("4", "cnmv_active_modes", "[10,_21,_22,_29,_48,_73]", modes));
        Tunnel active = activateTunnel("4", outp, golden);
        if (active == null) {
            rec.skip("4-cnmv", "CNMV computes", "the golden tunnel " + golden + " is not the active one");
            return;
        }
        if (!openWindowByName("Combine Normal Mode Analysis", CNMV_TC)) {
            rec.check(new SessionCheck("4", "cnmv_window_opened", true, false, SessionCheck.Verdict.FAIL, null));
            rec.skip("4-cnmv", "CNMV computes", "the CNMV window did not open");
            return;
        }
        CombineNMATopComponent cnmv = (CombineNMATopComponent) openedTc(CNMV_TC);
        SessionUi.onEdt(cnmv::requestVisible);
        SessionUi.Read wall = SessionUi.onEdt(() -> SessionUi.read(cnmv, "includeRigidWallMotionCheckBox"));
        if (!wall.found()) {
            rec.check(SessionCheck.notRead("4", "wall_sway_box_ticked", false, wall.missing));
        } else {
            rec.check(SessionCheck.compare("4", "wall_sway_box_ticked", false,
                    SessionUi.onEdt(() -> ((JCheckBox) wall.value).isSelected())));
        }
        rec.check(SessionCheck.compare("4", "wall_sway_in_controller", false,
                SessionUi.onEdt(nmac::isOverlapIncludeRigidWallMotion)));
        if (frameToReference && !displayedFrameToReference("4", outp, active)) {
            rec.skip("4-cnmv", "CNMV computes", "the displayed frame could not be set to the reference snapshot");
            return;
        }
        boolean ok;
        if (WS_4.equals(workspace)) {
            // as on 27 September (round BZ apply 15, 2(a)): the SNMV window opened and its screening amplitude set to
            // 7.0 before the CNMV at 7, then to 6.0 before the CNMV at 6
            ok = setScreeningAmplitude(14, "7.00") && showAndCompute(cnmv, 14, "7.0", outp, active)
                    && setScreeningAmplitude(12, "6.00") && showAndCompute(cnmv, 12, "6.0", outp, active);
        } else {
            ok = cnmvCompute(cnmv, 14, "7.0", outp, active) && cnmvCompute(cnmv, 12, "6.0", outp, active);
        }
        png("4", "cnmv_window", cnmv);
        if (!ok) {
            rec.skip("4-save", "save " + stripCws(workspace) + "_BZ12", "a CNMV compute failed");
        } else {
            save("4", new File(out, stripCws(workspace) + "_BZ12.cws"), "the golden candidate (apply 9 check 3)");
        }
        if (full) {
            cnmvHeaderClick(cnmv, active);
            // a swatch of a tunnel that is not active: on an active one the colour goes to every active tunnel
            swatchRecolour("4", outp, t -> !TunnelController.getDefault().isActive(t), new com.caversoft.color.Color(1f, 0.5f, 0f));
        }
    }

    /** Brings the CNMV window's tab to the front, as a click on the tab does, then computes. */
    private boolean showAndCompute(CombineNMATopComponent cnmv, int sliderValue, String label, Structure structure,
            Tunnel tunnel) throws Exception {
        SessionUi.onEdt(cnmv::requestVisible);
        return cnmvCompute(cnmv, sliderValue, label, structure, tunnel);
    }

    private boolean cnmvCompute(CombineNMATopComponent cnmv, int sliderValue, String label, Structure structure, Tunnel tunnel)
            throws Exception {
        String step = "4";
        SessionUi.Read slider = SessionUi.onEdt(() -> SessionUi.read(cnmv, "chartAmplitudeSlider"));
        SessionUi.Read valueLabel = SessionUi.onEdt(() -> SessionUi.read(cnmv, "chartAmplitudeValueLabel"));
        SessionUi.Read button = SessionUi.onEdt(() -> SessionUi.read(cnmv, "compositionButton"));
        if (!slider.found() || !valueLabel.found() || !button.found()) {
            rec.check(SessionCheck.notRead(step, "cnmv_widgets_" + label, "found",
                    slider.found() ? (valueLabel.found() ? button.missing : valueLabel.missing) : slider.missing));
            return false;
        }
        // the slider's own setter, which a drag or a key step on the slider ends in
        SessionUi.onEdt(() -> ((JSlider) slider.value).setValue(sliderValue));
        rec.check(SessionCheck.compare(step, "cnmv_amplitude_label", label, SessionUi.onEdt(() -> ((JLabel) valueLabel.value).getText())));
        NMAController nmac = NMAController.getDefault();
        Object before = SessionUi.onEdt(() -> nmac.getIDataset(NMADataType.COMBINE));
        AbstractButton compute = (AbstractButton) button.value;
        SessionUi.waitFor(compute::isEnabled, WINDOW_TIMEOUT);
        recordChartInputs(step, "cnmv_" + label, structure, tunnel);
        SwingUtilities.invokeLater(compute::doClick);
        // done when a new dataset is shown, whatever its size: a wrong size reads as its value, not as a timeout
        boolean done = SessionUi.waitFor(() -> {
            Object now = nmac.getIDataset(NMADataType.COMBINE);
            return now != null && now != before && datasetSize(now) > 0 && compute.isEnabled();
        }, CNMV_TIMEOUT);
        Object now = SessionUi.onEdt(() -> nmac.getIDataset(NMADataType.COMBINE));
        rec.check(SessionCheck.compare(step, "cnmv_dataset_items_amplitude_" + label, 4096, done ? datasetSize(now) : "timeout"));
        return done && datasetSize(now) == 4096;
    }

    private void cnmvHeaderClick(CombineNMATopComponent cnmv, Tunnel tunnel) throws Exception {
        String step = "4";
        AtomicReference<DefaultStringDataItem> clicked = new AtomicReference<>();
        AtomicReference<String> gesture = new AtomicReference<>();
        String problem = SessionUi.onEdt(() -> {
            CombineNMAPanel panel = cnmv.getCombineNMAPanel1();
            if (panel == null || panel.getChart() == null || !(panel.getChart().getPlot() instanceof CombineNMAPlot)) {
                return "no CNMV chart";
            }
            SessionUi.Read mask = SessionUi.read(panel, "selectionMask");
            if (!mask.found() || !(mask.value instanceof Integer)) {
                return "NOT_READ " + (mask.found() ? "selectionMask is not an int" : mask.missing);
            }
            gesture.set(gestureName((Integer) mask.value));
            Map<DefaultStringDataItem, Rectangle2D> rows = ((CombineNMAPlot) panel.getChart().getPlot()).getRowHeaderBounds();
            synchronized (rows) {
                for (Map.Entry<DefaultStringDataItem, Rectangle2D> e : rows.entrySet()) {
                    if (e.getKey().isSelected()) {
                        continue;
                    }
                    Rectangle2D r = e.getValue();
                    int x = (int) Math.floor(r.getCenterX());
                    int y = (int) Math.floor(r.getCenterY());
                    if (!r.contains(x, y)) {
                        continue;
                    }
                    clicked.set(e.getKey());
                    click(panel, x, y, SessionUi.downMaskOf((Integer) mask.value));
                    return null;
                }
            }
            return "no unselected sphere row header with bounds (the chart was not drawn)";
        });
        afterHeaderClick(step, "cnmv", problem, clicked.get(), gesture.get(), tunnel, cnmv);
    }

    // ---- step 5 ----------------------------------------------------------------------------------------------------

    private boolean step5NoSnmv() throws Exception {
        rec.step("5", "load _noSNMV; SNMV, save, Suggest, header click, mode-list click (apply 9 checks 1, 2, 4; apply 11 checks 1, 3)");
        if (!load("5", WS_NOSNMV)) {
            rec.skip("5-after", "SNMV, Suggest and clicks", "the _noSNMV load failed");
            return false;
        }
        panelCounts("5");
        return studySnmv(true);
    }

    /**
     * The study's SNMV on the loaded _noSNMV: its tunnel (tun_cl_025_1 of the frozen run's folder) made active if it is
     * not, the SNMV at mode range 106 and amplitude 5.0, saved under a _BZ12 name, then Suggest in Full side-chain mode;
     * with full (plan F) the SNMV header click and the mode-list click follow.
     */
    private boolean studySnmv(boolean full) throws Exception {
        Structure outp = selectedStructure();
        if (outp == null) {
            rec.skip("5-after", "SNMV, Suggest and clicks", "no single active structure");
            return false;
        }
        if (!openWindowByName("Single Normal Mode Analysis", SNMV_TC)) {
            rec.check(new SessionCheck("5", "snmv_window_opened", true, false, SessionCheck.Verdict.FAIL, null));
            rec.skip("5-after", "SNMV, Suggest and clicks", "the SNMV window did not open");
            return false;
        }
        SingleNMATopComponent snmv = (SingleNMATopComponent) openedTc(SNMV_TC);
        SessionUi.onEdt(snmv::requestVisible);
        Tunnel tunnel = activateTunnel("5", outp, STUDY_TUNNEL);
        boolean snmvOk = tunnel != null && snmvCompute(snmv, outp, tunnel);
        png("5", "snmv_window", snmv);
        if (snmvOk) {
            save("5", new File(out, stripCws(WS_NOSNMV) + "_BZ12.cws"), "run H's SNMV recomputed (apply 9 check 1)");
            suggest(snmv, outp);
            if (full) {
                snmvHeaderClick(snmv, tunnel);
            }
        } else {
            rec.skip("5-dependent", "save, Suggest and the SNMV header click", "the SNMV compute failed");
        }
        if (full) {
            modeListClick(outp);
        }
        return true;
    }

    private boolean snmvCompute(SingleNMATopComponent snmv, Structure outp, Tunnel tunnel) throws Exception {
        String step = "5";
        NMAController nmac = NMAController.getDefault();
        SessionUi.Read spinner = SessionUi.onEdt(() -> SessionUi.read(snmv, "modeRangeSpinner"));
        SessionUi.Read slider = SessionUi.onEdt(() -> SessionUi.read(snmv, "amplitudeSlider2"));
        SessionUi.Read ampLabel = SessionUi.onEdt(() -> SessionUi.read(snmv, "amplitudeLabel2"));
        SessionUi.Read button = SessionUi.onEdt(() -> SessionUi.read(snmv, "spheresButton"));
        SessionUi.Read forLabel = SessionUi.onEdt(() -> SessionUi.read(snmv, "computedForLabel"));
        for (SessionUi.Read r : Arrays.asList(spinner, slider, ampLabel, button)) {
            if (!r.found()) {
                rec.check(SessionCheck.notRead(step, "snmv_widgets", "found", r.missing));
                return false;
            }
        }
        JSpinner range = (JSpinner) spinner.value;
        Object max = SessionUi.onEdt(() -> ((SpinnerNumberModel) range.getModel()).getMaximum());
        rec.check(new SessionCheck(step, "snmv_mode_range_maximum", ">=106", max,
                max instanceof Number && ((Number) max).intValue() >= 106 ? SessionCheck.Verdict.PASS : SessionCheck.Verdict.FAIL, null));
        try {
            SessionUi.typeIntoSpinner(range, "106");
        } catch (Exception ex) {
            rec.note("typing 106 into the SNMV mode range was refused: " + ex);
        }
        rec.check(SessionCheck.compare(step, "snmv_mode_range", 106, SessionUi.onEdt(range::getValue)));
        // the slider's own setter, which a drag or a key step ends in; 5.0 is 10 half units
        SessionUi.onEdt(() -> ((JSlider) slider.value).setValue(10));
        rec.check(SessionCheck.compare(step, "snmv_amplitude_label", "5.00", SessionUi.onEdt(() -> ((JLabel) ampLabel.value).getText())));
        AbstractButton compute = (AbstractButton) button.value;
        SessionUi.waitFor(compute::isEnabled, WINDOW_TIMEOUT);
        Object before = SessionUi.onEdt(() -> nmac.getIDataset(NMADataType.NMA));
        long mark = logSeq.get();
        recordChartInputs(step, "snmv", outp, tunnel);
        SwingUtilities.invokeLater(compute::doClick);
        // done when a new dataset is shown, whatever its size: a wrong size reads as its value, not as a timeout
        boolean done = SessionUi.waitFor(() -> {
            Object now = nmac.getIDataset(NMADataType.NMA);
            return now != null && now != before && datasetSize(now) > 0 && !nmac.isChartDisplayInProgress()
                    && compute.isEnabled();
        }, SNMV_TIMEOUT);
        Object now = SessionUi.onEdt(() -> nmac.getIDataset(NMADataType.NMA));
        rec.check(SessionCheck.compare(step, "snmv_dataset_items", 5600, done ? datasetSize(now) : "timeout"));
        done = done && datasetSize(now) == 5600;
        if (forLabel.found()) {
            String text = SessionUi.onEdt(() -> ((JLabel) forLabel.value).getText());
            rec.check(new SessionCheck(step, "snmv_computed_for", "contains_tun_cl_025_1", text,
                    text != null && text.contains("tun_cl_025_1") ? SessionCheck.Verdict.PASS : SessionCheck.Verdict.FAIL, null));
        }
        recordLogCount(step, "log_thread_pool_lines", "Creating thread pool with", mark);
        recordLogCount(step, "log_cached_snmv_dataset", "Cached SNMV dataset", mark);
        return done;
    }

    private void suggest(SingleNMATopComponent snmv, Structure outp) throws Exception {
        String step = "5";
        NMAController nmac = NMAController.getDefault();
        SessionUi.Read button = SessionUi.onEdt(() -> SessionUi.read(snmv, "computeSuggestButton"));
        if (!button.found()) {
            rec.check(SessionCheck.notRead(step, "suggest_button", "found", button.missing));
            return;
        }
        long t0 = System.currentTimeMillis();
        long mark = logSeq.get();
        SwingUtilities.invokeLater(((AbstractButton) button.value)::doClick);
        AtomicReference<JDialog> dialog = new AtomicReference<>();
        SessionUi.waitFor(() -> {
            for (Window w : Window.getWindows()) {
                if (w.isShowing() && w instanceof JDialog && w.getClass().getName().endsWith("SuggestionSettingsDialog")) {
                    dialog.set((JDialog) w);
                    return true;
                }
            }
            return false;
        }, WINDOW_TIMEOUT);
        if (dialog.get() == null) {
            rec.check(new SessionCheck(step, "suggest_settings_dialog", "shown", "not_shown", SessionCheck.Verdict.FAIL, null));
            return;
        }
        JDialog dlg = dialog.get();
        SessionUi.Read radio = SessionUi.onEdt(() -> SessionUi.read(dlg, "radioFullSidechain"));
        SessionUi.Read run = SessionUi.onEdt(() -> SessionUi.read(dlg, "buttonRun"));
        if (!radio.found() || !run.found()) {
            rec.check(SessionCheck.notRead(step, "suggest_dialog_widgets", "found", radio.found() ? run.missing : radio.missing));
            return;
        }
        SessionUi.onEdt(() -> {
            JRadioButton full = (JRadioButton) radio.value;
            if (!full.isSelected()) {
                full.doClick();
            }
        });
        rec.check(SessionCheck.compare(step, "suggest_full_side_chain_selected", true, SessionUi.onEdt(() -> ((JRadioButton) radio.value).isSelected())));
        png(step, "suggest_settings_dialog", dlg.getRootPane());
        SwingUtilities.invokeLater(((AbstractButton) run.value)::doClick);
        // done: the computation is no longer active, a result newer than the click is stored, and the window has
        // written its status line (its last step)
        boolean done = SessionUi.waitFor(() -> {
            SuggestionResult r = nmac.getSuggestionResult(outp);
            return !nmac.getSuggestionManager().isComputationActive(outp) && r != null && r.getComputationTimestamp() >= t0
                    && String.valueOf(StatusDisplayer.getDefault().getStatusText()).startsWith("Composition suggestions completed for outp");
        }, SUGGEST_TIMEOUT);
        recordLogCount(step, "log_suggestion_cleanup_line", "COMPOSITION_SUGGESTION computation cleanup triggered for: outp", mark);
        rec.check(SessionCheck.compare(step, "suggest_completed", true, done));
        SuggestionResult result = SessionUi.onEdt(() -> nmac.getSuggestionResult(outp));
        if (result == null) {
            rec.check(new SessionCheck(step, "suggest_result", "present", null, SessionCheck.Verdict.FAIL, null));
            return;
        }
        rec.check(new SessionCheck(step, "suggest_result_is_new", ">" + t0, result.getComputationTimestamp(),
                result.getComputationTimestamp() >= t0 ? SessionCheck.Verdict.PASS : SessionCheck.Verdict.FAIL, null));
        rec.check(SessionCheck.compare(step, "suggest_algorithm_mode", SuggestionSettings.AlgorithmMode.FULL_SIDECHAIN, result.getAlgorithmMode()));
        rec.check(SessionCheck.compare(step, "suggest_ranked_modes", 1215, result.getRankedModes().size()));
        // the ranking as RANK_DUMP writes it (rank 1 is the last entry of the ascending map); the next round compares
        // it with run H's 1,215 lines
        List<Map.Entry<NMA, Double>> entries = new ArrayList<>(result.getRankedModes().entrySet());
        StringBuilder dump = new StringBuilder();
        int rank = 1;
        for (int i = entries.size() - 1; i >= 0; i--, rank++) {
            dump.append(String.format("RANK_DUMP rank=%d mode=%d score=%.6e", rank, entries.get(i).getKey().getNumber() + 1,
                    entries.get(i).getValue())).append('\n');
        }
        File rankFile = new File(out, "rank_BZ12.txt");
        Files.write(rankFile.toPath(), dump.toString().getBytes(StandardCharsets.UTF_8));
        rec.output(rankFile, "the Suggest ranking rebuilt from the stored result, for comparison with run H");
        recordLogCount(step, "log_rank_dump_lines", "RANK_DUMP rank=", mark);
        recordLogCount(step, "log_displaying_suggestion_lines", "Displaying suggestion results for tunnel", mark);
        recordLogCount(step, "log_render_lines", "draw() entering main render path", mark);
        png(step, "snmv_window_after_suggest", snmv);
    }

    private void snmvHeaderClick(SingleNMATopComponent snmv, Tunnel tunnel) throws Exception {
        String step = "5";
        AtomicReference<DefaultStringDataItem> clicked = new AtomicReference<>();
        AtomicReference<String> gesture = new AtomicReference<>();
        String problem = SessionUi.onEdt(() -> {
            SingleNMAPanel panel = snmv.getSingleNMAPanel2();
            SessionUi.Read mask = SessionUi.read(panel, "selectionMask");
            if (!mask.found() || !(mask.value instanceof Integer)) {
                return "NOT_READ " + (mask.found() ? "selectionMask is not an int" : mask.missing);
            }
            gesture.set(gestureName((Integer) mask.value));
            SessionUi.Read index = SessionUi.read(panel, "sphereHeaderIndex");
            if (!index.found()) {
                return "NOT_READ " + index.missing;
            }
            SessionUi.Read valid = SessionUi.read(index.value, "cacheValid");
            SessionUi.Read entries = SessionUi.read(index.value, "entries");
            if (!valid.found() || !entries.found()) {
                return "NOT_READ " + (valid.found() ? entries.missing : valid.missing);
            }
            if (!Boolean.TRUE.equals(valid.value)) {
                return "the SNMV chart was never drawn (its header index is empty)";
            }
            Method find = index.value.getClass().getDeclaredMethod("findHeaderAt", double.class, double.class);
            find.setAccessible(true);
            for (Object entry : new ArrayList<>((Collection<?>) entries.value)) {
                SessionUi.Read item = SessionUi.read(entry, "item");
                SessionUi.Read bounds = SessionUi.read(entry, "bounds");
                SessionUi.Read y0 = SessionUi.read(entry, "yStart");
                SessionUi.Read y1 = SessionUi.read(entry, "yEnd");
                if (!item.found() || !bounds.found() || !y0.found() || !y1.found()) {
                    return "NOT_READ a field of the header entries";
                }
                DefaultStringDataItem it = (DefaultStringDataItem) item.value;
                if (it.isSelected()) {
                    continue;
                }
                Rectangle2D b = (Rectangle2D) bounds.value;
                int x = (int) Math.round(b.getCenterX());
                int y = (int) Math.floor((((Number) y0.value).doubleValue() + ((Number) y1.value).doubleValue()) / 2);
                if (find.invoke(index.value, (double) x, (double) y) != it) {
                    continue;
                }
                clicked.set(it);
                click(panel, x, y, SessionUi.downMaskOf((Integer) mask.value));
                return null;
            }
            return "no unselected sphere header found";
        });
        afterHeaderClick(step, "snmv", problem, clicked.get(), gesture.get(), tunnel, snmv);
    }

    /**
     * The key of a chart panel's selection mask ({@code AbstractVisPanel.selectionMask}, which its mouse listener
     * tests): Alt on macOS, Ctrl elsewhere.
     */
    private static String gestureName(int selectionMask) {
        if (selectionMask == InputEvent.ALT_MASK) {
            return "Alt";
        }
        return selectionMask == InputEvent.CTRL_MASK ? "Ctrl" : "mask " + selectionMask;
    }

    private void afterHeaderClick(String step, String chart, String problem, DefaultStringDataItem item, String gesture,
            Tunnel tunnel, TopComponent window) throws Exception {
        if (problem != null) {
            if (problem.startsWith("NOT_READ")) {
                rec.check(SessionCheck.notRead(step, chart + "_header_click", "selected", problem));
            } else {
                rec.check(new SessionCheck(step, chart + "_header_click", "selected", problem, SessionCheck.Verdict.FAIL, null));
            }
            return;
        }
        rec.note(chart + ": " + gesture + "-click (the chart panel's own selection mask) on the sphere row header " + item.getName());
        SessionUi.waitFor(item::isSelected, 5_000L);
        rec.check(SessionCheck.compare(step, chart + "_header_selected", true, SessionUi.onEdt(item::isSelected)));
        String name = "Residues of " + (tunnel == null ? "?" : tunnel.getName()) + ", Sphere " + Double.parseDouble(item.getName());
        SelectionController sc = Lookup.getDefault().lookup(SelectionController.class);
        Integer residues = SessionUi.onEdt(() -> {
            GlobalSelection gs = sc == null ? null : sc.getSelection(name);
            return gs == null ? null : gs.getResidues().size();
        });
        rec.check(new SessionCheck(step, chart + "_header_selection_residues", ">0", residues,
                residues != null && residues > 0 ? SessionCheck.Verdict.PASS : SessionCheck.Verdict.FAIL, name));
        png(step, chart + "_after_header_click", window);
    }

    private void modeListClick(Structure outp) throws Exception {
        String step = "5";
        TopComponent nma = openedTc(NMA_TC);
        if (nma == null && !openWindowByName("Normal Mode Analysis", NMA_TC)) {
            rec.check(new SessionCheck(step, "nma_window_for_list_click", "open", "closed", SessionCheck.Verdict.FAIL, null));
            return;
        }
        TopComponent window = openedTc(NMA_TC);
        SessionUi.Read listRead = SessionUi.onEdt(() -> SessionUi.read(window, "testListSel"));
        if (!listRead.found()) {
            rec.check(SessionCheck.notRead(step, "mode_list", "Mode#61", listRead.missing));
            return;
        }
        @SuppressWarnings("unchecked")
        JList<NMA> list = (JList<NMA>) listRead.value;
        long mark = logSeq.get();
        String problem = SessionUi.onEdt(() -> {
            window.requestVisible();
            for (int i = 0; i < list.getModel().getSize(); i++) {
                if ("Mode#61".equals(list.getModel().getElementAt(i).getName())) {
                    list.ensureIndexIsVisible(i);
                    Rectangle r = list.getCellBounds(i, i);
                    click(list, r.x + r.width / 2, r.y + r.height / 2, 0);
                    return null;
                }
            }
            return "Mode#61 not in the Mode Selection list";
        });
        if (problem != null) {
            rec.check(new SessionCheck(step, "mode_list_click", "Mode#61", problem, SessionCheck.Verdict.FAIL, null));
            return;
        }
        SessionUi.waitFor(() -> {
            List<NMA> sel = list.getSelectedValuesList();
            return sel.size() == 1 && "Mode#61".equals(sel.get(0).getName());
        }, WINDOW_TIMEOUT);
        List<String> selected = SessionUi.onEdt(() -> {
            List<String> names = new ArrayList<>();
            for (NMA m : list.getSelectedValuesList()) {
                names.add(m.getName());
            }
            return names;
        });
        rec.check(SessionCheck.compare(step, "mode_list_selection", "[Mode#61]", selected));
        String marks = SessionUi.onEdt(() -> {
            Set<Integer> marked = new TreeSet<>();
            for (NMA m : NMAController.getNmaListByStruct(outp)) {
                if (m.isSelected()) {
                    marked.add(m.getNumber());
                }
            }
            return ModeSelectionMarks.describeMarks(marked);
        });
        rec.check(SessionCheck.compare(step, "header_marks_after_list_click", "Mode 61", marks));
        recordLogCount(step, "log_default_gray_after_list_click", "Default (gray)", mark);
        png(step, "nma_window_after_list_click", window);
    }

    // ---- step 6 ----------------------------------------------------------------------------------------------------

    private void step6Load1cqw() throws Exception {
        rec.step("6", "load 1cqw_roundtrip (apply 11 check 2)");
        long mark = logSeq.get();
        if (load("6", WS_1CQW)) {
            recordLogLines("6", "log_found_original_pdb", "Found original PDB for placeholder structure [1cqw]", mark);
            recordLogLines("6", "log_attempting_to_load_base", "Attempting to load base structure for placeholder [1cqw]", mark);
            recordLogCount("6", "log_using_fallback_pdb", "Using FALLBACK PDB", mark);
            recordLogCount("6", "log_cannot_find_original_pdb", "Cannot find original PDB", mark);
        }
    }

    // ---- step 7 ----------------------------------------------------------------------------------------------------

    private void step7Optional() {
        String why = "optional; the plan's workspaces for it do not exist on disk (no 4TPO workspace with two structures, "
                + "no workspace with a two-chain structure), and it needs NMA and fluctuation computations whose completion "
                + "signals round BZ apply 13 did not read";
        rec.leaveOut("7-O1", "apply 8e O1, structure switch keeps the dragged range", why);
        rec.leaveOut("7-O2", "apply 8e O2, comparative mode and the Fluctuation window", why);
        rec.leaveOut("7-O3", "apply 8e O3, cached restore that drops the active set", why);
        rec.leaveOut("7-O4", "apply 8e O4, header list after a cached restore", why);
    }

    // ---- step 8 ----------------------------------------------------------------------------------------------------

    private void step8TunnelRuns(boolean tunnel, boolean h) throws Exception {
        rec.step("8", "the tunnel computation, last; nothing is saved from here on (apply 10 B and C; apply 12's reload checks)");
        if (!tunnel) {
            rec.skip("8", "tunnel computation", "the Tunnel window is not registered in this build");
            return;
        }
        if (!load("8a", WS_H)) {
            rec.skip("8", "tunnel computation", "the second _H load failed");
            return;
        }
        panelCounts("8a");
        rec.check(SessionCheck.compare("8a", "tunnel_window_open", true, setTunnelWindowOpen(true)));
        showTunnelWindow();
        waitForTunnelSpinner("8a", "2.5");
        readTunnelSpinner("8a", "2.5");

        // 8b: the factory text while the window is open (apply 10 B)
        if (writeConfig("8b", "factory_config.txt")) {
            waitForTunnelSpinner("8b", "3.5");
            readTunnelSpinner("8b", "3.5");
            png("8b", "tunnel_window", openedTc(TUNNEL_TC));
        }
        // 8c: included residue types from the file (apply 12)
        if (writeConfig("8c", "r1_include_config.txt")) {
            SessionUi.waitFor(() -> caverParams() != null && caverParams().getIncludedResidueTypes().contains("ALA"), WATCHER_TIMEOUT);
            rec.check(SessionCheck.compare("8c", "params_included_residue_types", "[ALA,_GLY]",
                    new TreeSet<>(caverParams().getIncludedResidueTypes())));
            Map<String, Boolean> items = residuesIncluded("8c");
            if (items != null) {
                rec.check(SessionCheck.compare("8c", "residues_included_AA_ticked", false, items.get("AA")));
            }
            png("8c", "tunnel_window", openedTc(TUNNEL_TC));
        }
        // 8d: excluded residues and atoms from the file (apply 12)
        if (writeConfig("8d", "r2_exclude_config.txt")) {
            waitForTunnelSpinner("8d", "3.0");
            readTunnelSpinner("8d", "3.0");
            SessionUi.waitFor(() -> caverParams() != null && caverParams().getExcludedResidues().contains("A:176"), WATCHER_TIMEOUT);
            rec.check(SessionCheck.compare("8d", "params_excluded_residues", "[A:176,_A:67]", new TreeSet<>(caverParams().getExcludedResidues())));
            rec.check(SessionCheck.compare("8d", "params_excluded_atoms", "[535]", new TreeSet<>(caverParams().getExcludedAtoms())));
            readDetailedList("8d");
            png("8d", "tunnel_window", openedTc(TUNNEL_TC));
            pngIncludedItems("8d");
            // the same readings after the window refreshes (closed and opened again): the panel is then rebuilt from
            // the parameters
            rec.check(SessionCheck.compare("8d-reopened", "tunnel_window_reopened",
                    true, setTunnelWindowOpen(false) && setTunnelWindowOpen(true)));
            readDetailedList("8d-reopened");
            pngIncludedItems("8d-reopened");
        }
        // 8e: one tunnel computation with the spinner at 2.7 (apply 10 C)
        TunnelResult result = tunnelRun();
        if (result != null) {
            // 8f: the run rewrites config.txt without the exclusions; a key the file does not state changes nothing
            Thread.sleep(WATCHER_TIMEOUT / 2);
            readDetailedList("8f");
            pngIncludedItems("8f");
            rec.check(SessionCheck.compare("8f", "params_excluded_residues_after_run", "[A:176,_A:67]",
                    new TreeSet<>(caverParams().getExcludedResidues())));
            png("8f", "tunnel_window", openedTc(TUNNEL_TC));
            // 8g: a swatch of the new tunnel set (apply 11 check 1, new tunnels)
            Structure outp = selectedStructure();
            if (outp != null && !result.getTunnels().isEmpty()) {
                Set<Tunnel> fresh = new HashSet<>(result.getTunnels());
                swatchRecolour("8g", outp, t -> fresh.contains(t) && !TunnelController.getDefault().isActive(t),
                        new com.caversoft.color.Color(0f, 0.6f, 1f));
            } else {
                rec.skip("8g", "swatch of a new tunnel", "the run gave no tunnel");
            }
        } else {
            rec.skip("8f-8g", "after the run", "the tunnel computation did not finish");
        }
        // 8h: the quit without saving is the session's last act (finish)
    }

    private TunnelResult tunnelRun() throws Exception {
        String step = "8e";
        TopComponent ttc = openedTc(TUNNEL_TC);
        SessionUi.Read spinner = SessionUi.onEdt(() -> SessionUi.read(ttc, "clusteringThresholdSpinner"));
        SessionUi.Read button = SessionUi.onEdt(() -> SessionUi.read(ttc, "computeChannelsButton"));
        if (!spinner.found() || !button.found()) {
            rec.check(SessionCheck.notRead(step, "tunnel_widgets", "found", spinner.found() ? button.missing : spinner.missing));
            return null;
        }
        rec.check(SessionCheck.compare(step, "reload_results_flag_before_run", false, caverParams().getReloadResults()));
        SessionUi.typeIntoSpinner((JSpinner) spinner.value, "2.7");
        readTunnelSpinner(step, "2.7");
        typeStartingPoint(step);
        TunnelController tc = TunnelController.getDefault();
        CountDownLatch added = new CountDownLatch(1);
        AtomicReference<TunnelResult> result = new AtomicReference<>();
        TunnelListener observer = new TunnelListener() {
            @Override
            public void tunnelResultAdded(TunnelEvent e) {
                result.compareAndSet(null, e.getTunnelResult());
                added.countDown();
            }

            @Override
            public void tunnelResultRemoved(TunnelEvent e) {
            }

            @Override
            public void tunnelRemoved(TunnelEvent e) {
            }

            @Override
            public void activeTunnelsChanged(TunnelEvent e) {
            }

            @Override
            public void activeTunnelSetsChanged() {
            }

            @Override
            public void refreshTunnelResultEvent(TunnelEvent e) {
            }
        };
        SessionUi.onEdt(() -> tc.addTunnelEventListener(observer));
        // "Reload results?" is answered No, the way its No button does, whenever it shows
        AtomicBoolean answering = new AtomicBoolean(true);
        AtomicInteger answered = new AtomicInteger();
        Thread answerer = new Thread(() -> {
            while (answering.get()) {
                try {
                    int n = SessionUi.onEdt(ReloadResultsAnswerer::answerOpenDialogs);
                    if (n > 0) {
                        answered.addAndGet(n);
                        rec.note("answered No to \"Reload results?\" (JOptionPane.setValue(NO_OPTION), what its No button does)");
                    }
                    Thread.sleep(250);
                } catch (InterruptedException ex) {
                    return;
                } catch (Exception ex) {
                    // keep answering
                }
            }
        }, "NMA-VerificationSession-ReloadResults");
        answerer.setDaemon(true);
        answerer.start();
        long mark = logSeq.get();
        AbstractButton compute = (AbstractButton) button.value;
        SwingUtilities.invokeLater(compute::doClick);
        // a run ends with tunnelResultAdded when it finds tunnels; the button comes back in every case
        AtomicBoolean sawDisabled = new AtomicBoolean(false);
        SessionUi.waitFor(() -> {
            if (!compute.isEnabled()) {
                sawDisabled.set(true);
            }
            return added.getCount() == 0 || (sawDisabled.get() && compute.isEnabled());
        }, TUNNEL_RUN_TIMEOUT);
        boolean done = added.await(2_000L, TimeUnit.MILLISECONDS);
        answering.set(false);
        answerer.interrupt();
        SessionUi.onEdt(() -> tc.removeTunnelEventListener(observer));
        rec.check(SessionCheck.compare(step, "reload_results_flag_after_run", false, caverParams().getReloadResults()));
        rec.note("\"Reload results?\" shown and answered No " + answered.get() + " time(s)");
        rec.check(SessionCheck.compare(step, "tunnel_run_finished", true, done));
        recordLogLines(step, "log_compute_threshold_line", "compute: clustering threshold for this run", mark);
        recordLogLines(step, "log_caver_clustering_line", "clusters using clustering_threshold", mark);
        TunnelResult r = result.get();
        if (r != null && r.getComputationDirectory() != null) {
            File config = new File(r.getComputationDirectory(), "config.txt");
            rec.output(config, "the run's stored config.txt");
            List<String> wanted = new ArrayList<>();
            if (config.isFile()) {
                for (String line : Files.readAllLines(config.toPath(), StandardCharsets.UTF_8)) {
                    if (line.startsWith("starting_point_coordinates") || line.startsWith("clustering_threshold")
                            || line.startsWith("exclude_residue_ids") || line.startsWith("exclude_atom_numbers")
                            || line.startsWith("include_residue_names")) {
                        wanted.add(line.trim());
                    }
                }
            }
            rec.check(new SessionCheck(step, "run_config_lines",
                    "starting_point_coordinates_50.137_20.023_71.007;exclude_atom_numbers_535;exclude_residue_ids_A:176_A:67;"
                    + "clustering_threshold_2.7;no_include", String.join(";", wanted), SessionCheck.Verdict.RECORDED,
                    config.getAbsolutePath()));
        }
        png(step, "tunnel_window_after_run", openedTc(TUNNEL_TC));
        return done ? r : null;
    }

    // ================================================================================================================
    // Loads, saves, quit
    // ================================================================================================================

    /**
     * Waits until the workspace module has registered its members (it does so on a thread of its own after the window
     * system shows): until their number is the same for two seconds running.
     */
    private void waitForWorkspaceModule() throws Exception {
        WorkspaceControllerImpl impl = Lookup.getDefault().lookup(WorkspaceControllerImpl.class);
        AtomicInteger last = new AtomicInteger(-1);
        AtomicLong since = new AtomicLong(System.currentTimeMillis());
        boolean ready = impl != null && SessionUi.waitFor(() -> {
            int n = impl.getWorkspaceMembers().size();
            if (n != last.getAndSet(n)) {
                since.set(System.currentTimeMillis());
            }
            return n > 0 && System.currentTimeMillis() - since.get() >= 2_000L;
        }, 120_000L);
        rec.check(SessionCheck.compare("0", "workspace_module_ready", true, ready));
        rec.note("workspace members: " + (impl == null ? "none" : impl.getWorkspaceMembers().size()));
    }

    /**
     * Loads the copy of a study workspace the way File > Load Workspace... does after its file chooser: the chooser's
     * Open button leads to {@code WorkspaceControllerImpl.loadAsync(file)}.
     */
    private boolean load(String step, String name) throws Exception {
        File file = copies.get(name);
        if (file == null || !file.isFile()) {
            rec.check(new SessionCheck(step, "load:" + name, "loaded", "no copy", SessionCheck.Verdict.FAIL, null));
            return false;
        }
        WorkspaceController api = Lookup.getDefault().lookup(WorkspaceController.class);
        WorkspaceControllerImpl impl = Lookup.getDefault().lookup(WorkspaceControllerImpl.class);
        CountDownLatch finished = new CountDownLatch(1);
        WorkspaceStateListener listener = new WorkspaceStateListener() {
            @Override
            public void onWorkspaceSaveStarted() {
            }

            @Override
            public void onWorkspaceSaveFinished() {
            }

            @Override
            public void onWorkspaceLoadStarted() {
            }

            @Override
            public void onWorkspaceLoadFinished() {
                finished.countDown();
            }
        };
        api.addWorkspaceStateListener(listener);
        long mark = logSeq.get();
        try {
            rec.note("bypassed the file chooser of File > Load Workspace...: called WorkspaceControllerImpl.loadAsync("
                    + file + "), which its Open button runs");
            SessionUi.onEdt(() -> impl.loadAsync(file));
            boolean loadFinished = finished.await(LOAD_TIMEOUT, TimeUnit.MILLISECONDS);
            // NMA's own post-load work ends after the workspace's LoadFinished: its "fully completed" line, or (when
            // log.cz.caver.nma is OFF and the line is not written) its load flag staying down for five seconds
            NMAController nmac = NMAController.getDefault();
            AtomicLong idleSince = new AtomicLong(0L);
            boolean nmaFinished = loadFinished && SessionUi.waitFor(() -> {
                if (nmac.isWorkspaceLoadInProgress()) {
                    idleSince.set(0L);
                    return false;
                }
                if (idleSince.get() == 0L) {
                    idleSince.set(System.currentTimeMillis());
                }
                return logCount("Workspace loading process fully completed", mark) > 0
                        || System.currentTimeMillis() - idleSince.get() >= 5_000L;
            }, LOAD_TIMEOUT);
            SessionUi.onEdt(() -> {
            });
            SessionUi.onEdt(() -> {
            });
            Thread.sleep(1_000L);
            boolean loaded = logCount("Workspace successfully loaded from", mark) > 0;
            rec.check(SessionCheck.compare(step, "load:" + name, "loaded", loadFinished && nmaFinished && loaded
                    ? "loaded" : ("finished=" + loadFinished + ",nma=" + nmaFinished + ",success_line=" + loaded)));
            recordLogCount(step, "log_default_gray_since_session_start", "Default (gray)", 0);
            recordLoadTiming(step, mark);
            return loadFinished && loaded;
        } finally {
            api.removeWorkspaceStateListener(listener);
        }
    }

    /**
     * Saves the workspace the way File > Save Workspace... does after its dialog: the dialog's Save button leads to
     * {@code WorkspaceControllerImpl.save(file, includeInput, true)}, and the action then marks the workspace saved.
     */
    private boolean save(String step, File target, String what) throws Exception {
        String refusal = guard.refusalFor(target);
        if (refusal != null) {
            rec.check(new SessionCheck(step, "save_refused", target.getName(), refusal, SessionCheck.Verdict.FAIL, null));
            return false;
        }
        if (target.exists()) {
            rec.check(new SessionCheck(step, "save_target_exists", "absent", "exists", SessionCheck.Verdict.FAIL, target.getAbsolutePath()));
            return false;
        }
        WorkspaceControllerImpl impl = Lookup.getDefault().lookup(WorkspaceControllerImpl.class);
        rec.note("bypassed the Save Workspace dialog: called WorkspaceControllerImpl.save(" + target
                + ", includeInput=true, versioned=true), which its Save button runs, then setSaved(true) as the action does");
        boolean ok = impl.save(target, true, true);
        // as the action does: only a save that succeeded marks the workspace saved (not a failed or cancelled one)
        if (ok) {
            impl.setSaved(true);
        }
        SessionUi.waitFor(() -> !impl.isSaveInProgress(), SAVE_TIMEOUT);
        rec.check(SessionCheck.compare(step, "saved:" + target.getName(), true, ok && target.isFile()));
        if (target.isFile()) {
            rec.output(target, what + ", sha256 " + SessionGuard.sha256(target));
        }
        return ok;
    }

    private void quitWithoutSaving() {
        try {
            WorkspaceControllerImpl impl = Lookup.getDefault().lookup(WorkspaceControllerImpl.class);
            if (impl != null) {
                SessionUi.waitFor(() -> !impl.isSaveInProgress(), SAVE_TIMEOUT);
            }
            if (rec != null) {
                rec.note("quitting through LifecycleManager.exit(), as File > Exit does; nothing is saved (a save question, "
                        + "if one showed, would be answered No)");
            }
            Thread noToSave = new Thread(() -> {
                while (true) {
                    try {
                        SessionUi.onEdt(() -> {
                            for (Window w : Window.getWindows()) {
                                if (w.isShowing() && w instanceof JDialog && w.getClass().getName().endsWith("SaveWorkspaceQuestionDialog")) {
                                    AbstractButton no = findButton(w, "No");
                                    if (no != null) {
                                        no.doClick();
                                    }
                                }
                            }
                        });
                        Thread.sleep(250);
                    } catch (Exception ex) {
                        return;
                    }
                }
            }, "NMA-VerificationSession-NoToSave");
            noToSave.setDaemon(true);
            noToSave.start();
            LifecycleManager.getDefault().exit();
        } catch (Throwable t) {
            // nothing more can be done
        }
    }

    // ================================================================================================================
    // Windows
    // ================================================================================================================

    /** An opened window by its id, without creating or opening one. */
    private static TopComponent openedTc(String id) throws Exception {
        return SessionUi.onEdt(() -> {
            for (TopComponent tc : TopComponent.getRegistry().getOpened()) {
                if (id.equals(WindowManager.getDefault().findTopComponentID(tc))) {
                    return tc;
                }
            }
            return null;
        });
    }

    /** Opens a window through its action in the Window actions (the menu item the user clicks). */
    private boolean openWindowByName(String displayName, String id) throws Exception {
        if (openedTc(id) != null) {
            return true;
        }
        boolean invoked = SessionUi.onEdt(() -> {
            for (Action a : Lookups.forPath("Actions/Window").lookupAll(Action.class)) {
                if (displayName.equals(a.getValue(Action.NAME))) {
                    a.actionPerformed(new ActionEvent(WindowManager.getDefault().getMainWindow(), ActionEvent.ACTION_PERFORMED, null));
                    return true;
                }
            }
            return false;
        });
        if (!invoked) {
            rec.note("no Window action named " + displayName);
            return false;
        }
        SessionUi.waitFor(() -> {
            for (TopComponent tc : TopComponent.getRegistry().getOpened()) {
                if (id.equals(WindowManager.getDefault().findTopComponentID(tc))) {
                    return true;
                }
            }
            return false;
        }, WINDOW_TIMEOUT);
        return openedTc(id) != null;
    }

    /** The Tunnel window's toggle action (menu Tunnel > Computation), or null where it is not registered. */
    private static Action tunnelAction() {
        try {
            return SessionUi.onEdt(() -> org.openide.awt.Actions.forID("Window", TUNNEL_ACTION));
        } catch (Exception ex) {
            return null;
        }
    }

    /**
     * Opens or closes the Tunnel window through its toggle action, as the menu item does. Closing the window by its
     * tab does not update the toggle, so a first press may only bring the toggle back in step, as a user's second
     * press would.
     */
    private boolean setTunnelWindowOpen(boolean open) throws Exception {
        Action action = tunnelAction();
        if (action == null) {
            return false;
        }
        for (int press = 0; press < 2; press++) {
            if ((openedTc(TUNNEL_TC) != null) == open) {
                return true;
            }
            SessionUi.onEdt(() -> action.actionPerformed(
                    new ActionEvent(WindowManager.getDefault().getMainWindow(), ActionEvent.ACTION_PERFORMED, null)));
            SessionUi.waitFor(() -> {
                for (TopComponent tc : TopComponent.getRegistry().getOpened()) {
                    if (TUNNEL_TC.equals(WindowManager.getDefault().findTopComponentID(tc))) {
                        return open;
                    }
                }
                return !open;
            }, WINDOW_TIMEOUT);
        }
        return (openedTc(TUNNEL_TC) != null) == open;
    }

    // ================================================================================================================
    // Tunnel window readings and actions
    // ================================================================================================================

    private static Caver3Params caverParams() {
        TunnelController tc = TunnelController.getDefault();
        return tc == null ? null : tc.getParams();
    }

    private void readTunnelSpinner(String step, String expected) throws Exception {
        TopComponent ttc = openedTc(TUNNEL_TC);
        SessionUi.Read r = SessionUi.onEdt(() -> SessionUi.read(ttc, "clusteringThresholdSpinner"));
        if (!r.found()) {
            rec.check(SessionCheck.notRead(step, "clustering_threshold_spinner", expected, r.missing));
            return;
        }
        Object value = SessionUi.onEdt(() -> ((JSpinner) r.value).getValue());
        rec.check(SessionCheck.compare(step, "clustering_threshold_spinner", expected,
                value instanceof Number ? Double.toString(((Number) value).doubleValue()) : value));
    }

    /** Waits for the watcher's reload of config.txt to reach the spinner. */
    private void waitForTunnelSpinner(String step, String expected) throws Exception {
        TopComponent ttc = openedTc(TUNNEL_TC);
        boolean reached = SessionUi.waitFor(() -> {
            SessionUi.Read r = SessionUi.read(ttc, "clusteringThresholdSpinner");
            return r.found() && ((JSpinner) r.value).getValue() instanceof Number
                    && Double.toString(((Number) ((JSpinner) r.value).getValue()).doubleValue()).equals(expected);
        }, WATCHER_TIMEOUT);
        if (!reached) {
            rec.note(step + ": the spinner did not reach " + expected + " within " + WATCHER_TIMEOUT / 1000 + " s");
        }
    }

    /**
     * Writes one of apply 12's prepared config files into ~/nmanalyst/caver3/config.txt (the plan's cp), with a
     * modification time at least two seconds after the previous one: the watcher polls and compares whole seconds.
     */
    private boolean writeConfig(String step, String preparedName) throws Exception {
        File source = new File(prepared, preparedName);
        if (!source.isFile()) {
            rec.check(new SessionCheck(step, "prepared_file:" + preparedName, "present", "absent", SessionCheck.Verdict.FAIL, null));
            return false;
        }
        long previous = caverConfig.isFile() ? Files.getLastModifiedTime(caverConfig.toPath()).toMillis() : 0L;
        Files.write(caverConfig.toPath(), Files.readAllBytes(source.toPath()));
        long stamp = Math.max(System.currentTimeMillis(), previous + 2_000L);
        Files.setLastModifiedTime(caverConfig.toPath(), FileTime.fromMillis(stamp - stamp % 1000L));
        rec.note("wrote " + source + " into " + caverConfig + " (the plan's cp), sha256 " + SessionGuard.sha256(caverConfig));
        return true;
    }

    /** The entries of "Residues included:": label and whether ticked; null (NOT_READ logged) when unreadable. */
    private Map<String, Boolean> residuesIncluded(String step) throws Exception {
        TopComponent ttc = openedTc(TUNNEL_TC);
        SessionUi.Read panel = SessionUi.onEdt(() -> SessionUi.read(ttc, "computationIncludedItemsPanel", "includedResidueTypesPanel"));
        if (!panel.found()) {
            rec.check(SessionCheck.notRead(step, "residues_included", "entries", panel.missing));
            return null;
        }
        return SessionUi.onEdt(() -> {
            Map<String, Boolean> items = new LinkedHashMap<>();
            for (Component c : ((JPanel) panel.value).getComponents()) {
                if (c instanceof ResidueTypePanel) {
                    items.put(((ResidueTypePanel) c).getLabel(), ((ResidueTypePanel) c).isSelected());
                }
            }
            return items;
        });
    }

    private void readDetailedList(String step) throws Exception {
        TopComponent ttc = openedTc(TUNNEL_TC);
        SessionUi.Read detailed = SessionUi.onEdt(() -> SessionUi.read(ttc, "computationIncludedItemsPanel", "detailedListCheckBox"));
        SessionUi.Read exclude = SessionUi.onEdt(() -> SessionUi.read(ttc, "computationIncludedItemsPanel", "excludeSelectionCheckBox"));
        if (!detailed.found() || !exclude.found()) {
            rec.check(SessionCheck.notRead(step, "detailed_list", "ticked", detailed.found() ? exclude.missing : detailed.missing));
            return;
        }
        rec.check(SessionCheck.compare(step, "detailed_list_ticked", true, SessionUi.onEdt(() -> ((JCheckBox) detailed.value).isSelected())));
        rec.check(SessionCheck.compare(step, "exclude_active_selections_ticked", true, SessionUi.onEdt(() -> ((JCheckBox) exclude.value).isSelected())));
        TopComponent window = ttc;
        SessionUi.Read panel = SessionUi.onEdt(() -> SessionUi.read(window, "computationIncludedItemsPanel", "includedResidueTypesPanel"));
        if (!panel.found()) {
            rec.check(SessionCheck.notRead(step, "residues_included_unticked", "A:67,A:176", panel.missing));
        } else {
            // in the detailed list each entry's identifier is chain:number (A:67); its label adds the residue letter
            List<String> unticked = SessionUi.onEdt(() -> {
                List<String> idefs = new ArrayList<>();
                for (Component c : ((JPanel) panel.value).getComponents()) {
                    if (c instanceof ResidueTypePanel && !((ResidueTypePanel) c).isSelected()) {
                        idefs.add(((ResidueTypePanel) c).getIdef());
                    }
                }
                Collections.sort(idefs);
                return idefs;
            });
            rec.check(SessionCheck.compare(step, "residues_included_unticked", "[A:176,_A:67]", unticked));
        }
        SelectionController sc = Lookup.getDefault().lookup(SelectionController.class);
        String selection = SessionUi.onEdt(() -> {
            if (sc == null) {
                return null;
            }
            for (GlobalSelection gs : new ArrayList<>(sc.getActiveSelections())) {
                if (gs.getName() != null && gs.getName().startsWith("Excluded atoms")) {
                    return gs.getName() + ":" + gs.getAtoms().size();
                }
            }
            return "none";
        });
        rec.check(SessionCheck.compare(step, "active_selection_excluded_atoms", "Excluded atoms (outp):1", selection));
    }

    /** A PNG of the whole "Residues included:" list (its scroll pane shows only part of it). */
    private void pngIncludedItems(String step) throws Exception {
        TopComponent ttc = openedTc(TUNNEL_TC);
        SessionUi.Read panel = SessionUi.onEdt(() -> SessionUi.read(ttc, "computationIncludedItemsPanel", "includedResidueTypesPanel"));
        if (!panel.found()) {
            return;
        }
        // round BZ apply 15, 3(c): a list rebuilt while its window's tab was hidden kept children of no size and painted
        // blank; the window is brought to the front and the list painted only once it is laid out
        showTunnelWindow();
        Container list = (Container) panel.value;
        boolean laidOut = SessionUi.waitFor(() -> {
            if (!list.isShowing() || !list.isValid()) {
                return false;
            }
            for (Component c : list.getComponents()) {
                if (c.getWidth() <= 0 || c.getHeight() <= 0) {
                    return false;
                }
            }
            return true;
        }, WINDOW_TIMEOUT);
        if (laidOut) {
            png(step, "residues_included", list);
        } else {
            rec.note("PNG residues_included not written at " + step + ": the list was not laid out within "
                    + WINDOW_TIMEOUT / 1000 + " s");
        }
    }

    /** Brings the Tunnel window's tab to the front, as a click on the tab does (it shares its mode with other windows). */
    private void showTunnelWindow() throws Exception {
        TopComponent ttc = openedTc(TUNNEL_TC);
        if (ttc != null) {
            SessionUi.onEdt(ttc::requestVisible);
        }
    }

    /**
     * Types the frozen run's starting point into the Tunnel window's Absolute position fields, as a user does: the
     * "Absolute position:" radio first (the fields are enabled only with it), then X, Y and Z. Read back from the
     * fields and from the current site, read only (round BZ apply 15, 3(b)).
     */
    private void typeStartingPoint(String step) throws Exception {
        showTunnelWindow();
        TopComponent ttc = openedTc(TUNNEL_TC);
        SessionUi.Read radio = SessionUi.onEdt(() -> SessionUi.read(ttc, "absoluteRadioButton"));
        SessionUi.Read[] fields = {
            SessionUi.onEdt(() -> SessionUi.read(ttc, "xCoordSpinner")),
            SessionUi.onEdt(() -> SessionUi.read(ttc, "yCoordSpinner")),
            SessionUi.onEdt(() -> SessionUi.read(ttc, "zCoordSpinner"))};
        for (SessionUi.Read r : Arrays.asList(radio, fields[0], fields[1], fields[2])) {
            if (!r.found()) {
                rec.check(SessionCheck.notRead(step, "starting_point", String.join(",", FROZEN_STARTING_POINT), r.missing));
                return;
            }
        }
        SessionUi.onEdt(() -> {
            JRadioButton absolute = (JRadioButton) radio.value;
            if (!absolute.isSelected()) {
                absolute.doClick();
            }
        });
        rec.check(SessionCheck.compare(step, "absolute_position_selected", true,
                SessionUi.onEdt(() -> ((JRadioButton) radio.value).isSelected())));
        for (int i = 0; i < 3; i++) {
            SessionUi.typeIntoSpinner((JSpinner) fields[i].value, FROZEN_STARTING_POINT[i]);
        }
        rec.note("typed the frozen run's starting point " + String.join(", ", FROZEN_STARTING_POINT)
                + " into Absolute position X, Y, Z");
        String typed = SessionUi.onEdt(() -> {
            List<String> values = new ArrayList<>();
            for (SessionUi.Read r : fields) {
                Object v = ((JSpinner) r.value).getValue();
                values.add(v instanceof Number ? String.format(Locale.US, "%.3f", ((Number) v).doubleValue()) : String.valueOf(v));
            }
            return String.join(",", values);
        });
        rec.check(SessionCheck.compare(step, "starting_point_fields", String.join(",", FROZEN_STARTING_POINT), typed));
        SiteController sites = Lookup.getDefault().lookup(SiteController.class);
        String site = SessionUi.onEdt(() -> {
            Site current = sites == null ? null : sites.getCurrentSite();
            return current == null ? null : current.getPositionDescription();
        });
        rec.check(SessionCheck.compare(step, "starting_point_current_site",
                "[" + String.join(", ", FROZEN_STARTING_POINT) + "]", site));
    }

    /**
     * Recolours a tunnel through its swatch. A click on the swatch opens the modal colour chooser, whose Ok leads to
     * the swatch's {@code applyColor(color)} (ColorableComponent); the session calls that method and notes it. It then
     * reads the colour the tunnel's model holds, after checking that the tunnel has a colour profile (without one,
     * TunnelUtils.getColor would log a "Default (gray)" line of its own).
     */
    private void swatchRecolour(String step, Structure structure, Predicate<Tunnel> which, com.caversoft.color.Color colour) throws Exception {
        AtomicReference<Tunnel> tunnel = new AtomicReference<>();
        AtomicReference<Component> swatchComponent = new AtomicReference<>();
        String problem = SessionUi.onEdt(() -> {
            for (Object panel : tunnelPanels(structure)) {
                Tunnel t = tunnelOf(panel);
                if (t == null || !which.test(t)) {
                    continue;
                }
                SessionUi.Read buttons = SessionUi.read(panel, "buttons");
                if (!buttons.found()) {
                    return "NOT_READ " + buttons.missing;
                }
                for (Object b : ((Collection<?>) buttons.value).toArray()) {
                    if (b instanceof ColorableComponent) {
                        tunnel.set(t);
                        swatchComponent.set((Component) b);
                        ((ColorableComponent) b).applyColor(colour);
                        return null;
                    }
                }
                return "the panel of " + t.getName() + " has no swatch";
            }
            return "no tunnel panel matches";
        });
        String name = tunnel.get() == null ? "?" : tunnel.get().getName();
        if (problem != null) {
            rec.check(problem.startsWith("NOT_READ")
                    ? SessionCheck.notRead(step, "swatch_recolour", colour.toColor().getRGB(), problem)
                    : new SessionCheck(step, "swatch_recolour", colour.toColor().getRGB(), problem, SessionCheck.Verdict.FAIL, null));
            return;
        }
        rec.note("bypassed the colour chooser of the swatch of " + name + ": called its applyColor(" + colour
                + "), which the chooser's Ok button runs");
        Object rgb = SessionUi.onEdt(() -> {
            TunnelColorController tcc = TunnelColorController.getDefault();
            if (tcc == null || tcc.getColorProfile(TunnelColoringGroup.SPHERES_AND_CENTERLINE, tunnel.get()) == null) {
                return "no_colour_profile";
            }
            return TunnelUtils.getColor(tunnel.get()).toColor().getRGB();
        });
        rec.check(SessionCheck.compare(step, "tunnel_colour_in_model:" + name, colour.toColor().getRGB(), rgb));
        rec.check(SessionCheck.compare(step, "swatch_background:" + name, colour.toColor().getRGB(),
                SessionUi.onEdt(() -> swatchComponent.get().getBackground().getRGB())));
        png(step, "structure_window_after_recolour", SessionUi.onEdt(()
                -> WindowManager.getDefault().findTopComponent(StructureTopComponent.UNIQUE_ID)));
    }

    /**
     * After each load: the listener counts of TunnelController and TunnelGraphController, read only, in place of
     * apply 12's panels.sh. A tunnel panel whose tunnel is not in a loaded tunnel result belongs to an earlier
     * workspace.
     */
    private void panelCounts(String step) throws Exception {
        TunnelController tc = TunnelController.getDefault();
        if (tc == null) {
            rec.check(SessionCheck.notRead(step, "tunnel_controller_stale_panels", 0, "no TunnelController"));
            return;
        }
        Set<Tunnel> current = SessionUi.onEdt(() -> {
            Set<Tunnel> tunnels = new HashSet<>();
            for (TunnelResult r : tc.getTunnelResults()) {
                tunnels.addAll(r.getTunnels());
            }
            return tunnels;
        });
        SessionUi.Read listeners = SessionUi.onEdt(() -> SessionUi.read(tc, "tunnelEventListeners"));
        countPanels(step, "tunnel_controller", listeners, current);
        Class<?> tgcClass = SessionUi.systemClass(TUNNEL_GRAPH_CONTROLLER);
        Object tgc = tgcClass == null ? null : Lookup.getDefault().lookup(tgcClass);
        if (tgc == null) {
            rec.check(SessionCheck.notRead(step, "tunnel_graph_controller_stale_panels", 0, "class or service not found"));
        } else {
            countPanels(step, "tunnel_graph_controller", SessionUi.onEdt(() -> SessionUi.read(tgc, "listeners")), current);
        }
    }

    private void countPanels(String step, String name, SessionUi.Read listeners, Set<Tunnel> current) throws Exception {
        if (!listeners.found() || !(listeners.value instanceof List)) {
            rec.check(SessionCheck.notRead(step, name + "_stale_panels", 0, listeners.found() ? "not a list" : listeners.missing));
            return;
        }
        int[] counts = SessionUi.onEdt(() -> {
            int total = 0, panels = 0, stale = 0;
            for (Object l : ((List<?>) listeners.value).toArray()) {
                total++;
                if (l != null && TUNNEL_PANEL.equals(l.getClass().getName())) {
                    panels++;
                    if (!current.contains(tunnelOf(l))) {
                        stale++;
                    }
                }
            }
            return new int[]{total, panels, stale};
        });
        rec.check(new SessionCheck(step, name + "_listeners", "total", counts[0], SessionCheck.Verdict.RECORDED,
                "tunnel panels " + counts[1] + ", tunnels loaded " + current.size()));
        rec.check(SessionCheck.compare(step, name + "_stale_panels", 0, counts[2]));
    }

    // ================================================================================================================
    // NMA helpers
    // ================================================================================================================

    private static Structure selectedStructure() throws Exception {
        return SessionUi.onEdt(() -> NMAController.getDefault().getSelectedStructure());
    }

    /**
     * Makes the chosen tunnel (its result's output folder and its name, never its name alone) the active one the way a
     * click on its row in the structure window does (a mouse press on the panel's row), only when it is not already
     * the sole active tunnel: a plain click on the sole active tunnel would deactivate it. Records the tunnel's IDs,
     * folder and the tunnels of the same name (round BZ apply 15, 3(a)).
     */
    private Tunnel activateTunnel(String step, Structure structure, TunnelChoice choice) throws Exception {
        TunnelController tc = TunnelController.getDefault();
        NMAController nmac = NMAController.getDefault();
        AtomicReference<Tunnel> tunnel = new AtomicReference<>();
        List<String> sameName = new ArrayList<>();
        String problem = SessionUi.onEdt(() -> {
            Object chosenPanel = null;
            for (Object panel : tunnelPanels(structure)) {
                Tunnel t = tunnelOf(panel);
                if (t == null || !choice.name.equals(t.getName())) {
                    continue;
                }
                String folder = resultFolderName(t);
                sameName.add(folder);
                if (choice.matches(folder, t.getName())) {
                    if (tunnel.get() != null) {
                        return "two tunnels match " + choice;
                    }
                    tunnel.set(t);
                    chosenPanel = panel;
                }
            }
            if (tunnel.get() == null) {
                return "no tunnel " + choice + " (tunnels of that name in " + sameName + ")";
            }
            if (tc.isActive(tunnel.get()) && tc.getActiveDataItemsCount() == 1) {
                return null;
            }
            SessionUi.Read row = SessionUi.read(chosenPanel, "wrapperPanel");
            if (!row.found()) {
                return "NOT_READ " + row.missing;
            }
            Component c = (Component) row.value;
            c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
                    InputEvent.BUTTON1_DOWN_MASK, 5, 5, 1, false, MouseEvent.BUTTON1));
            rec.note("pressed the row of " + choice + " in the structure window");
            return null;
        });
        rec.note("tunnels named " + choice.name + ": " + sameName.size() + ", in the folders " + sameName);
        if (problem != null) {
            rec.check(problem.startsWith("NOT_READ")
                    ? SessionCheck.notRead(step, "active_tunnel", choice, problem)
                    : new SessionCheck(step, "active_tunnel", choice, problem, SessionCheck.Verdict.FAIL, null));
            return null;
        }
        Tunnel t = tunnel.get();
        SessionUi.waitFor(() -> nmac.getActiveTunnelByStruct(structure) == t, WINDOW_TIMEOUT);
        boolean active = SessionUi.onEdt(() -> nmac.getActiveTunnelByStruct(structure) == t);
        rec.check(SessionCheck.compare(step, "active_tunnel", choice, active ? choice : "another_tunnel"));
        rec.check(new SessionCheck(step, "tunnel_identity", "(recorded)", SessionUi.onEdt(() -> describe(t)),
                SessionCheck.Verdict.RECORDED, null));
        return active ? t : null;
    }

    /** The name of the output folder of a tunnel's result, or null. */
    private static String resultFolderName(Tunnel t) {
        TunnelResult r = t.getTunnelResult();
        File folder = r == null ? null : r.getComputationDirectory();
        return folder == null ? null : folder.getName();
    }

    /** A tunnel's identity, read only: its name, internal and CAVER IDs, its result and the result's folder. */
    private static String describe(Tunnel t) {
        TunnelResult r = t.getTunnelResult();
        File folder = r == null ? null : r.getComputationDirectory();
        return t.getName() + " internalId=" + t.getInternalId() + " caverId=" + t.getId() + " result="
                + (r == null ? null : r.getName()) + " folder=" + (folder == null ? null : folder.getAbsolutePath());
    }

    /**
     * Before an SNMV or CNMV compute, what the chart will read, read only (round BZ apply 15, 3(d)): the tunnel's
     * identity, the reference snapshot and its sphere count, the structure's reference snapshot and displayed frame, and
     * each sphere's reference radius (written with its centre to a file of the output folder).
     */
    private void recordChartInputs(String step, String label, Structure structure, Tunnel tunnel) throws Exception {
        NMAController nmac = NMAController.getDefault();
        String[] inputs = SessionUi.onEdt(() -> {
            int reference = nmac.getActiveInitialTunnelSnapshotIdByTunnel(tunnel);
            TunnelSnapshot snapshot = tunnel.getTunnelSnapshotById(reference);
            StringBuilder spheres = new StringBuilder("# sphere x y z reference_radius; " + describe(tunnel)
                    + "; reference snapshot " + reference + "\n");
            int count = -1;
            if (snapshot != null) {
                List<Vector4f> list = snapshot.getSpheres();
                count = list.size();
                for (int i = 0; i < list.size(); i++) {
                    Vector4f s = list.get(i);
                    spheres.append(i).append(' ').append(s.x).append(' ').append(s.y).append(' ').append(s.z)
                            .append(' ').append(s.w).append('\n');
                }
            }
            return new String[]{describe(tunnel), Integer.toString(reference), Integer.toString(count),
                Integer.toString(nmac.getActiveInitialStructureSnapshotIdByStruct(structure)),
                Float.toString(structure.getCurrentFrame()), spheres.toString()};
        });
        String prefix = "inputs_" + label + "_";
        rec.check(new SessionCheck(step, prefix + "tunnel", "(recorded)", inputs[0], SessionCheck.Verdict.RECORDED, null));
        rec.check(new SessionCheck(step, prefix + "reference_tunnel_snapshot", "(recorded)", inputs[1],
                SessionCheck.Verdict.RECORDED, null));
        rec.check(new SessionCheck(step, prefix + "sphere_count", "(recorded)", inputs[2], SessionCheck.Verdict.RECORDED, null));
        rec.check(new SessionCheck(step, prefix + "reference_structure_snapshot", "(recorded)", inputs[3],
                SessionCheck.Verdict.RECORDED, null));
        rec.check(new SessionCheck(step, prefix + "displayed_frame", "(recorded)", inputs[4], SessionCheck.Verdict.RECORDED, null));
        File file = new File(out, "chart_inputs_step" + step + "_" + label + ".txt");
        Files.write(file.toPath(), inputs[5].getBytes(StandardCharsets.UTF_8));
        rec.check(new SessionCheck(step, prefix + "reference_radii_sha256", "(recorded)", SessionGuard.sha256(file),
                SessionCheck.Verdict.RECORDED, file.getName()));
        rec.output(file, "each sphere's centre and reference radius before the " + label + " compute");
        // the C-alpha base the deformations start from (NMAController.posInitMapByStruct, read only): how many of its
        // atoms hold the structure's current frame 0 rather than the positions the load started from (round BZ apply
        // 15, 2(a): a fill that overlaps the trajectory's store swap mixes the two)
        SessionUi.Read base = SessionUi.onEdt(() -> SessionUi.read(nmac, "posInitMapByStruct"));
        if (!base.found() || !(base.value instanceof Map)) {
            rec.check(SessionCheck.notRead(step, prefix + "base_positions_at_frame_0", "(recorded)",
                    base.found() ? "not a map" : base.missing));
            return;
        }
        String fingerprint = SessionUi.onEdt(() -> {
            Object forStructure = ((Map<?, ?>) base.value).get(structure);
            if (!(forStructure instanceof Map)) {
                return "no base for the structure";
            }
            int total = 0;
            int atFrame0 = 0;
            int minSerial = Integer.MAX_VALUE;
            int maxSerial = Integer.MIN_VALUE;
            for (Map.Entry<?, ?> e : new ArrayList<>(((Map<?, ?>) forStructure).entrySet())) {
                if (!(e.getKey() instanceof Atom) || !(e.getValue() instanceof Vector3f)) {
                    continue;
                }
                Atom atom = (Atom) e.getKey();
                total++;
                if (e.getValue().equals(atom.getPosition(0))) {
                    atFrame0++;
                    minSerial = Math.min(minSerial, atom.getSerialNumber());
                    maxSerial = Math.max(maxSerial, atom.getSerialNumber());
                }
            }
            String kind = structure.getSnapshotCount() <= 1 ? "static structure"
                    : atFrame0 == 0 ? "all loaded positions" : atFrame0 == total ? "all frame 0" : "mixed";
            return kind + ": atoms " + total + ", at frame 0 " + atFrame0
                    + (atFrame0 > 0 ? " (serials " + minSerial + "-" + maxSerial + ")" : "")
                    + ", structure snapshots " + structure.getSnapshotCount();
        });
        rec.check(new SessionCheck(step, prefix + "base_positions_at_frame_0", "(recorded)", fingerprint,
                SessionCheck.Verdict.RECORDED, fingerprintNote(fingerprint)));
    }

    /** The note of a base fingerprint: only a static structure's needs one (its frame 0 is its only frame). */
    static String fingerprintNote(String fingerprint) {
        return fingerprint.startsWith("static structure") ? "a static structure's frame 0 is its only one" : null;
    }

    /**
     * Sets the SNMV window's screening amplitude through its slider (the slider's own setter, which a drag ends in), as
     * on 27 September between the CNMV computes of _4 (plan G2), and reads its label.
     */
    private boolean setScreeningAmplitude(int sliderValue, String label) throws Exception {
        if (!openWindowByName("Single Normal Mode Analysis", SNMV_TC)) {
            rec.check(new SessionCheck("4", "snmv_window_opened", true, false, SessionCheck.Verdict.FAIL, null));
            return false;
        }
        SingleNMATopComponent snmv = (SingleNMATopComponent) openedTc(SNMV_TC);
        SessionUi.onEdt(snmv::requestVisible);
        SessionUi.Read slider = SessionUi.onEdt(() -> SessionUi.read(snmv, "amplitudeSlider2"));
        SessionUi.Read ampLabel = SessionUi.onEdt(() -> SessionUi.read(snmv, "amplitudeLabel2"));
        if (!slider.found() || !ampLabel.found()) {
            rec.check(SessionCheck.notRead("4", "screening_amplitude", label, slider.found() ? ampLabel.missing : slider.missing));
            return false;
        }
        SessionUi.onEdt(() -> ((JSlider) slider.value).setValue(sliderValue));
        String shown = SessionUi.onEdt(() -> ((JLabel) ampLabel.value).getText());
        rec.check(SessionCheck.compare("4", "screening_amplitude_label", label, shown));
        return label.equals(shown);
    }

    /**
     * Sets the structure's displayed frame to the tunnel's reference snapshot through the Dynamics window's current
     * frame field (1-based), as a user types it (plan G1b). Reads the frame back from the structure.
     */
    private boolean displayedFrameToReference(String step, Structure structure, Tunnel tunnel) throws Exception {
        NMAController nmac = NMAController.getDefault();
        int reference = SessionUi.onEdt(() -> nmac.getActiveInitialTunnelSnapshotIdByTunnel(tunnel));
        if (openedTc(DYNAMICS_TC) == null) {
            Action open = SessionUi.onEdt(() -> org.openide.awt.Actions.forID("Window", DYNAMICS_ACTION));
            if (open == null) {
                rec.check(SessionCheck.notRead(step, "displayed_frame_set", reference, "no Dynamics window action"));
                return false;
            }
            SessionUi.onEdt(() -> open.actionPerformed(
                    new ActionEvent(WindowManager.getDefault().getMainWindow(), ActionEvent.ACTION_PERFORMED, null)));
            SessionUi.waitFor(() -> {
                try {
                    return openedTc(DYNAMICS_TC) != null;
                } catch (Exception ex) {
                    return false;
                }
            }, WINDOW_TIMEOUT);
        }
        TopComponent dynamics = openedTc(DYNAMICS_TC);
        if (dynamics == null) {
            rec.check(new SessionCheck(step, "dynamics_window_opened", true, false, SessionCheck.Verdict.FAIL, null));
            return false;
        }
        SessionUi.onEdt(dynamics::requestVisible);
        SessionUi.Read frame = SessionUi.onEdt(() -> SessionUi.read(dynamics, "currentFrameSpinner"));
        if (!frame.found()) {
            rec.check(SessionCheck.notRead(step, "displayed_frame_set", reference, frame.missing));
            return false;
        }
        DynamicsController dc = DynamicsController.getDefault();
        rec.check(SessionCheck.compare(step, "dynamics_not_playing", true, SessionUi.onEdt(() -> dc == null || !dc.isRunning())));
        rec.check(new SessionCheck(step, "displayed_frame_before", "(recorded)",
                SessionUi.onEdt(structure::getCurrentFrame), SessionCheck.Verdict.RECORDED, null));
        SessionUi.typeIntoSpinner((JSpinner) frame.value, Integer.toString(reference + 1));
        rec.note("typed frame " + (reference + 1) + " (1-based) into the Dynamics window: the reference snapshot " + reference);
        SessionUi.waitFor(() -> structure.getCurrentFrame() == reference, WINDOW_TIMEOUT);
        float now = SessionUi.onEdt(structure::getCurrentFrame);
        rec.check(SessionCheck.compare(step, "displayed_frame_set", (float) reference, now));
        return now == reference;
    }

    /**
     * The tunnel panels of a structure in the structure window (read on the event thread). TunnelPanel is reached as
     * an Object: one of its interfaces lives in a module the NMA module does not depend on.
     */
    private static List<Object> tunnelPanels(Structure structure) {
        List<Object> panels = new ArrayList<>();
        TopComponent found = WindowManager.getDefault().findTopComponent(StructureTopComponent.UNIQUE_ID);
        if (!(found instanceof StructureTopComponent)) {
            return panels;
        }
        StructurePanel sp = ((StructureTopComponent) found).getStructurePanel(structure);
        if (sp == null) {
            return panels;
        }
        for (TunnelResultPanel trp : sp.getTunnelResultPanels()) {
            try {
                Object list = trp.getClass().getMethod("getTunnelPanels").invoke(trp);
                if (list instanceof Collection) {
                    panels.addAll((Collection<?>) list);
                }
            } catch (ReflectiveOperationException | RuntimeException ex) {
                // a result panel that cannot be read contributes nothing
            }
        }
        return panels;
    }

    /** The tunnel a tunnel panel controls (its public getControlledDataItem), or null. */
    private static Tunnel tunnelOf(Object panel) {
        try {
            Object t = panel.getClass().getMethod("getControlledDataItem").invoke(panel);
            return t instanceof Tunnel ? (Tunnel) t : null;
        } catch (ReflectiveOperationException | RuntimeException ex) {
            return null;
        }
    }

    private static int datasetSize(Object dataset) {
        try {
            Method m = dataset.getClass().getMethod("getDataItems");
            Object items = m.invoke(dataset);
            return items instanceof Collection ? ((Collection<?>) items).size() : -1;
        } catch (ReflectiveOperationException | RuntimeException ex) {
            return -1;
        }
    }

    // ================================================================================================================
    // Events, PNGs, the log
    // ================================================================================================================

    /** A press, a release and a click, dispatched to the component (on the event thread). */
    static void click(Component c, int x, int y, int modifiers) {
        long t = System.currentTimeMillis();
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_PRESSED, t, modifiers | InputEvent.BUTTON1_DOWN_MASK, x, y, 1, false, MouseEvent.BUTTON1));
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_RELEASED, t + 1, modifiers, x, y, 1, false, MouseEvent.BUTTON1));
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_CLICKED, t + 2, modifiers, x, y, 1, false, MouseEvent.BUTTON1));
    }

    private static AbstractButton findButton(Component c, String text) {
        if (c instanceof AbstractButton && text.equals(((AbstractButton) c).getText())) {
            return (AbstractButton) c;
        }
        if (c instanceof Container) {
            for (Component child : ((Container) c).getComponents()) {
                AbstractButton found = findButton(child, text);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    /** A PNG of a Swing view (never the OpenGL 3D view), written to the output folder and noted. */
    private void png(String step, String name, Component component) {
        if (component == null) {
            return;
        }
        try {
            File file = SessionUi.png(component, out, "step" + step + "_" + name);
            if (file != null) {
                rec.note("PNG " + file.getName());
            }
        } catch (Exception ex) {
            rec.note("PNG " + name + " not written: " + ex);
        }
    }

    /** Observes the application log (an observer, it sets nothing): keeps the lines the session needs. */
    private void watchLog() {
        LogController lc = Lookup.getDefault().lookup(LogController.class);
        if (lc == null) {
            rec.note("no LogController: the log counts are NOT READ");
            return;
        }
        AtomicBoolean replay = new AtomicBoolean(true);
        LogListener listener = (message, level) -> {
            if (replay.getAndSet(false)) {
                return;
            }
            // the session's own lines quote the markers (round BZ apply 14 counted them): they are not the application's
            if (message == null || SessionRecorder.isOwnLogLine(message)) {
                return;
            }
            for (String marker : LOG_MARKERS) {
                if (message.contains(marker)) {
                    // with the time the observer received it: it is called as the line is logged (round BZ apply 16)
                    logLines.add(new String[]{Long.toString(logSeq.incrementAndGet()), message,
                        Long.toString(System.currentTimeMillis())});
                    return;
                }
            }
        };
        synchronized (lc) {
            lc.addLogListener(listener);
        }
    }

    private int logCount(String marker, long since) {
        int n = 0;
        for (String[] line : logLines) {
            if (Long.parseLong(line[0]) > since && line[1].contains(marker)) {
                n++;
            }
        }
        return n;
    }

    private void recordLogCount(String step, String name, String marker, long since) {
        rec.check(new SessionCheck(step, name, "(decided_by_the_next_round)", logCount(marker, since),
                SessionCheck.Verdict.RECORDED, "log lines containing '" + marker + "'"));
    }

    /**
     * After a load: when its C-alpha base fill started against the trajectory's store swap, from the times the log
     * observer received the two lines (round BZ apply 16). The base fingerprint recorded before a compute says what the
     * fill read.
     */
    private void recordLoadTiming(String step, long since) {
        String[] fill = firstLogLine("Starting to load Single NMA file", since);
        String[] swap = firstLogLine("Successfully applied trajectory data", since);
        Long fillMillis = fill == null ? null : Long.parseLong(fill[2]);
        Long swapMillis = swap == null ? null : Long.parseLong(swap[2]);
        rec.check(new SessionCheck(step, "load_base_fill_vs_store_swap", "(recorded)",
                LoadTiming.describe(fillMillis, swapMillis), SessionCheck.Verdict.RECORDED,
                "fill " + clock(fillMillis) + ", swap " + clock(swapMillis) + (swap == null ? "" : " " + swap[1].trim())));
    }

    private String[] firstLogLine(String marker, long since) {
        for (String[] line : logLines) {
            if (Long.parseLong(line[0]) > since && line[1].contains(marker)) {
                return line;
            }
        }
        return null;
    }

    private static String clock(Long millis) {
        return millis == null ? "none" : new SimpleDateFormat("HH:mm:ss.SSS").format(new Date(millis));
    }

    private void recordLogLines(String step, String name, String marker, long since) {
        List<String> lines = new ArrayList<>();
        for (String[] line : logLines) {
            if (Long.parseLong(line[0]) > since && line[1].contains(marker)) {
                lines.add(line[1]);
            }
        }
        rec.check(new SessionCheck(step, name, "(decided_by_the_next_round)", lines.size(), SessionCheck.Verdict.RECORDED,
                lines.isEmpty() ? "no line" : String.join(" || ", lines)));
    }

    private static String stripCws(String name) {
        return name.endsWith(".cws") ? name.substring(0, name.length() - 4) : name;
    }
}
