package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Chain;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.nma.SuggestionComputationManager;
import cz.caver.nma.SuggestionComputationManager.ComputationType;
import cz.caver.nma.computation.SuggestionSettings;
import cz.caver.nma.gui.SingleNMATopComponent;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAResult;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.util.Lookup;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Suggest's progress bars, as the SNMV window starts and feeds them (SingleNMATopComponent's Suggest and Enhance
 * selected mode): a Suggest mode ranking and an Enhance selected mode run on outp to their end, every percentage the
 * computation reports given to the bar as the window gives it. No IllegalArgumentException from the bar: NetBeans'
 * InternalHandle logs one (at INFO, "Cannot process more work than scheduled", "Cannot decrease ...") for every unit
 * beyond the bar's total or below its last; before, the bar was started with no units and given the percentages as they
 * came (50 then 45 among them), 19 such records per pair of runs. Lines start with "SUGGESTBAR|".
 */
public class SuggestProgressBarTest {

    private static Structure structure;
    private static NMAResult result;
    private static Tunnel tunnel;

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
        structure = NetworkFixture.open(NetworkFixture.outp(), "outp_suggest");
        Lookup.getDefault().lookup(cz.caver.controller.selection.SelectionController.class)
                .structureAdded(new com.caversoft.structure.controller.StructureEvent(RoundTrip.structures, structure));
        result = NetworkFixture.modes(structure);
        NetworkFixture.nma.getInitialPositionMapByStruct(structure, 0);
        RoundTrip.structures.setActiveStructure(structure);
        tunnel = ReferenceNetData.caseStudyTunnel(structure);
        tunnel.setTunnelResult(new com.caversoft.tunnel.model.TunnelResult());
        NetworkFixture.nma.setActiveTunnel(tunnel, true);
        List<NMA> six = new ArrayList<>();
        for (int m = 7; m <= 12; m++) {
            six.add(NetworkFixture.mode(result, m));
        }
        NetworkFixture.nma.addModeInActiveCombinationOrCreate(structure, six);
    }

    @AfterClass
    public static void uninstall() throws Exception {
        if (structure != null) {
            NetworkFixture.close(structure);
        }
        NetworkFixture.uninstall();
    }

    /** A bar started and fed as the window does: its own helpers when it has them, else its code as it was. */
    static final class Bar {

        final ProgressHandle handle;
        final List<String> failures = new CopyOnWriteArrayList<>();
        final List<Integer> reported = new CopyOnWriteArrayList<>();
        final SuggestionComputationManager.ProgressListener listener;
        final boolean helpers;

        Bar(String name, ComputationType type) throws Exception {
            handle = ProgressHandleFactory.createHandle(name);
            Method start = method("startSuggestBar", ProgressHandle.class);
            Method feed = method("suggestBarListener", ProgressHandle.class, Structure.class, ComputationType.class, Consumer.class);
            helpers = start != null && feed != null;
            Consumer<Runnable> onBarThread = r -> {
                try {
                    r.run();
                } catch (IllegalArgumentException | IllegalStateException e) {
                    failures.add(e.toString());
                }
            };
            SuggestionComputationManager.ProgressListener inner;
            if (helpers) {
                start.invoke(null, handle);
                inner = (SuggestionComputationManager.ProgressListener) feed.invoke(null, handle, structure, type, onBarThread);
            } else {
                // the window's code before the helpers (SingleNMATopComponent 961-962 and 969-971)
                handle.start();
                handle.switchToIndeterminate();
                inner = (struct, t, percentage, message) -> {
                    if (struct.equals(structure) && t == type) {
                        onBarThread.accept(() -> handle.progress(message, percentage));
                    }
                };
            }
            listener = (struct, t, percentage, message) -> {
                if (struct.equals(structure) && t == type) {
                    reported.add(percentage);
                }
                inner.onProgress(struct, t, percentage, message);
            };
        }

        static Method method(String name, Class<?>... types) {
            try {
                Method m = SingleNMATopComponent.class.getDeclaredMethod(name, types);
                m.setAccessible(true);
                return m;
            } catch (NoSuchMethodException none) {
                return null;
            }
        }
    }

    /** The progress handles' own complaints: a record with an IllegalArgumentException, or its message. */
    static final List<String> BAR_LOG = new CopyOnWriteArrayList<>();
    static final Handler BAR_HANDLER = new Handler() {
        @Override
        public void publish(LogRecord r) {
            String m = r.getMessage() == null ? "" : r.getMessage();
            if (r.getThrown() instanceof IllegalArgumentException || m.startsWith("Cannot process more work")
                    || m.startsWith("Cannot decrease")) {
                BAR_LOG.add(m.length() > 140 ? m.substring(0, 140) : m);
            }
        }

        @Override
        public void flush() {
        }

        @Override
        public void close() {
        }
    };

    @Test
    public void aSuggestModeRankingAndAnEnhanceLeaveNoBarException() throws Exception {
        SuggestionComputationManager manager = NetworkFixture.nma.getSuggestionManager();
        Logger progressLog = Logger.getLogger("org.netbeans.modules.progress.spi.InternalHandle");
        progressLog.addHandler(BAR_HANDLER);
        BAR_LOG.clear();
        try {
            runBoth(manager);
        } finally {
            progressLog.removeHandler(BAR_HANDLER);
        }
    }

    private static void runBoth(SuggestionComputationManager manager) throws Exception {

        // Suggest mode ranking (the composition suggestion)
        Bar suggest = new Bar("Computing composition suggestions for outp", ComputationType.COMPOSITION_SUGGESTION);
        manager.addProgressListener(suggest.listener);
        try {
            NetworkFixture.nma.setAmplitude2SliderValue(5f);
            NetworkFixture.nma.setModeSliderValue(ChartStopTest.MODE_RANGE);
            NetworkFixture.nma.testModeExploration(structure, false);
            NetworkFixture.nma.suggestCompositionChartTunnelSecure(result, tunnel, new SuggestionSettings.Builder()
                    .algorithmMode(SuggestionSettings.AlgorithmMode.AUTOMATIC).build()).get(300, TimeUnit.SECONDS);
        } finally {
            manager.removeProgressListener(suggest.listener);
            suggest.handle.finish();
        }
        List<String> suggestLog = new ArrayList<>(BAR_LOG);
        BAR_LOG.clear();
        System.out.println("SUGGESTBAR|Suggest mode ranking|window helpers " + suggest.helpers + "|percentages " + suggest.reported
                + "|bar exceptions thrown " + suggest.failures.size() + " " + suggest.failures + "|logged " + suggestLog.size()
                + (suggestLog.isEmpty() ? "" : " first: " + suggestLog.get(0)));

        // Enhance selected mode (the enhancement suggestion)
        Bar enhance = new Bar("Computing enhancement suggestions for outp", ComputationType.ENHANCEMENT_SUGGESTION);
        manager.addProgressListener(enhance.listener);
        try {
            NetworkFixture.nma.ensureModesVibrational(result.getNMAs().getNMAList(), result.getNMAs());
            if (NetworkFixture.nma.getActiveModeByStruct(structure) == null) {
                NetworkFixture.nma.setActiveModeByStruct(structure, NetworkFixture.mode(result, 11), false);
            }
            List<String> names = NetworkFixture.chosenChains(structure);
            List<Chain> chains = structure.getChains().stream().filter(c -> names.contains(c.getIdentifier()))
                    .collect(Collectors.toList());
            NetworkFixture.nma.suggestEnhanceChartTunnelSecure(result, chains, tunnel).get(300, TimeUnit.SECONDS);
        } finally {
            manager.removeProgressListener(enhance.listener);
            enhance.handle.finish();
        }
        List<String> enhanceLog = new ArrayList<>(BAR_LOG);
        System.out.println("SUGGESTBAR|Enhance selected mode|window helpers " + enhance.helpers + "|percentages " + enhance.reported
                + "|bar exceptions thrown " + enhance.failures.size() + " " + enhance.failures + "|logged " + enhanceLog.size()
                + (enhanceLog.isEmpty() ? "" : " first: " + enhanceLog.get(0)));

        assertTrue("the Suggest reported its progress", !suggest.reported.isEmpty());
        assertTrue("the Enhance reported its progress", !enhance.reported.isEmpty());
        assertEquals("no exception from the Suggest's bar", new ArrayList<String>(), suggest.failures);
        assertEquals("no exception from the Enhance's bar", new ArrayList<String>(), enhance.failures);
        assertEquals("no IllegalArgumentException logged by the Suggest's bar", 0, suggestLog.size());
        assertEquals("no IllegalArgumentException logged by the Enhance's bar", 0, enhanceLog.size());
    }
}
