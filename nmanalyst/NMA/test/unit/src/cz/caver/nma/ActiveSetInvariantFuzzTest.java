package cz.caver.nma;

import com.caversoft.configuration.Configuration;
import com.caversoft.log.LogController;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.nma.gui.GUIState;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.NMAs;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingType;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import java.awt.Color;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * The invariant the one active-set rule rests on (round BZ check 10, B3): at the return of every public entry point that
 * changes the active set, the structure holds AT MOST ONE of {active single mode, active combination}, and the header
 * marks equal the active set (the single mode, else the combination's modes). A random walk over the public setters,
 * seeded, 4000 steps. It passes before and after the rule was unified: the two maps are never both set at a return.
 * <p>
 * Events are not fired (fireEvent=false where the entry point takes it); the entry points that always fire are run
 * through {@link #quietly}, which swallows only a NullPointerException thrown from a fire* or changed* method. Every
 * event ends in NMAController.changedRenderManager, which asks the render manager; without the platform there is
 * none, and the NullPointerException would end a setter before its own mark refresh (removeActiveCombination fires
 * before it refreshes), leaving marks no application run leaves. The controller is given {@link NoRenderManager}.
 */
public class ActiveSetInvariantFuzzTest {

    private static final int MODE_COUNT = 40;
    private static NMAController controller;
    private static int nextStructureId = 9700;

    /** A render manager with nothing to draw, allocated without its constructor (which needs the OpenGL display). */
    static class NoRenderManager extends RenderManager {

        @Override
        public boolean isStructureRenderingTypePresent(RenderingType type) {
            return false;
        }
    }

    @BeforeClass
    public static void install() throws Exception {
        MockServices.setServices(Configuration.class, LogController.class, StructureController.class,
                DynamicsController.class, TunnelController.class, WorkspaceControllerImpl.class);
        Lookup.getDefault().lookup(Configuration.class).setParameter(Configuration.PARAM_CAVER_HOME_DIR,
                Files.createTempDirectory("nma-active-set-fuzz").toString());
        controller = new NMAController();

        Field theUnsafe = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        Object noRenderManager = ((sun.misc.Unsafe) theUnsafe.get(null)).allocateInstance(NoRenderManager.class);
        Field renderManager = NMAController.class.getDeclaredField("renderManager");
        renderManager.setAccessible(true);
        renderManager.set(controller, noRenderManager);
    }

    private static void quietly(Runnable action) {
        try {
            action.run();
        } catch (NullPointerException e) {
            StackTraceElement[] trace = e.getStackTrace();
            boolean fromEventFiring = trace.length > 0
                    && (trace[0].getMethodName().startsWith("changed") || trace[0].getMethodName().startsWith("fire"));
            if (!fromEventFiring) {
                throw e;
            }
        }
    }

    private Structure structure;
    private List<NMA> modes;
    private NMAs nmas;

    private List<NMA> pick(Random rnd, int size) {
        List<NMA> pool = new ArrayList<>(modes.subList(6, MODE_COUNT));
        Collections.shuffle(pool, rnd);
        return new ArrayList<>(pool.subList(0, size));
    }

    private NMACombination combinationOf(List<NMA> members) {
        return new NMACombination(controller.generateNMACombinationId(), structure, new LinkedHashSet<>(members),
                Color.CYAN);
    }

    private Set<Integer> marks() {
        Set<Integer> s = new TreeSet<>();
        for (NMA n : controller.getNmaListByStruct(structure)) {
            if (n.isSelected()) {
                s.add(n.getNumber());
            }
        }
        return s;
    }

    private Set<Integer> active() {
        Set<Integer> s = new TreeSet<>();
        NMACombination c = controller.getActiveCombinationByStruct(structure);
        NMA m = controller.getActiveModeByStruct(structure);
        if (m != null) {
            s.add(m.getNumber());
        } else if (c != null && !c.getNmaSet().isEmpty()) {
            for (NMA n : c.getNmaSet()) {
                s.add(n.getNumber());
            }
        }
        return s;
    }

    @Test
    public void neverBothAndMarksEqualTheActiveSetAfterEveryPublicSetter() throws Exception {
        structure = new Structure();
        structure.setId(nextStructureId++);
        nmas = new NMAs(1, new NMAResult(1, structure), null);
        modes = new ArrayList<>();
        for (int i = 0; i < MODE_COUNT; i++) {
            modes.add(new NMA(i, i, nmas));
        }
        controller.setNmaListByStruct(structure, modes);
        controller.getGuiSateMapByStruct().put(structure, new GUIState());

        Random rnd = new Random(20260929L);
        TreeMap<String, int[]> perOp = new TreeMap<>();   // op -> {calls, both-set at return, marks != active at return}
        List<String> firstViolations = new ArrayList<>();
        for (int step = 0; step < 4000; step++) {
            final int op = rnd.nextInt(12);
            final String name;
            switch (op) {
                case 0: {
                    name = "setActiveModeByStruct";
                    NMA m = pick(rnd, 1).get(0);
                    controller.setActiveModeByStruct(structure, m, false);
                    break;
                }
                case 1: {
                    name = "setActiveCombinationByStruct(size 2..6)";
                    NMACombination c = combinationOf(pick(rnd, 2 + rnd.nextInt(5)));
                    controller.setActiveCombinationByStruct(structure, c, false, false);
                    break;
                }
                case 2: {
                    name = "removeActiveCombination";
                    controller.removeActiveCombination(structure, false);
                    break;
                }
                case 3: {
                    name = "removeModeInActiveModeStructMap";
                    controller.removeModeInActiveModeStructMap(structure, rnd.nextBoolean());
                    break;
                }
                case 4: {
                    name = "replaceOrCreateModeListInActiveCombination(size 0..6)";
                    final List<NMA> l = pick(rnd, rnd.nextInt(7));
                    // An empty list removes the combination, which always fires.
                    quietly(() -> controller.replaceOrCreateModeListInActiveCombination(structure, l, false, false));
                    break;
                }
                case 5: {
                    name = "updateActiveModeOrCombinationFromSlider(size 0..6)";
                    final List<NMA> l = pick(rnd, rnd.nextInt(7));
                    quietly(() -> controller.updateActiveModeOrCombinationFromSlider(structure, l));
                    break;
                }
                case 6: {
                    name = "userSelectedSingleModeFromTestList";
                    final NMA m = pick(rnd, 1).get(0);
                    quietly(() -> controller.userSelectedSingleModeFromTestList(structure, m, m.getNumber() - 6));
                    break;
                }
                case 7: {
                    name = "userSelectedModeCombinationFromTestList(size 2..6)";
                    final List<NMA> l = pick(rnd, 2 + rnd.nextInt(5));
                    Set<Integer> idx = new TreeSet<>();
                    for (NMA n : l) {
                        idx.add(n.getNumber() - 6);
                    }
                    quietly(() -> controller.userSelectedModeCombinationFromTestList(structure, l, idx));
                    break;
                }
                case 8: {
                    name = "userClearedSelection(size 0..1)";
                    final List<NMA> l = pick(rnd, rnd.nextInt(2));
                    quietly(() -> controller.userClearedSelection(structure, l));
                    break;
                }
                case 9: {
                    name = "addModeInActiveCombinationOrCreate(size 1..3)";
                    final List<NMA> l = pick(rnd, 1 + rnd.nextInt(3));
                    quietly(() -> controller.addModeInActiveCombinationOrCreate(structure, l));
                    break;
                }
                case 10: {
                    name = "updateActiveModeReferencesForChain (same modes, other result)";
                    NMAResult other = new NMAResult(2, structure);
                    NMAs otherNmas = new NMAs(2, other, null);
                    other.setNMAs(otherNmas);
                    otherNmas.setComputedForChainList(new ArrayList<String>(java.util.Arrays.asList("A")));
                    List<NMA> list = new ArrayList<>();
                    for (int i = 0; i < MODE_COUNT; i++) {
                        list.add(new NMA(100 + i, i, otherNmas));
                    }
                    otherNmas.getNMAList().addAll(list);
                    quietly(() -> controller.updateActiveModeReferencesForChain(structure, other));
                    break;
                }
                default: {
                    name = "clearMemoizationForStructure";
                    controller.clearMemoizationForStructure(structure);
                    break;
                }
            }
            boolean both = controller.getActiveModeByStruct(structure) != null
                    && controller.getActiveCombinationByStruct(structure) != null;
            boolean marksDiffer = !marks().equals(active());
            int[] counts = perOp.computeIfAbsent(name, k -> new int[3]);
            counts[0]++;
            if (both) {
                counts[1]++;
            }
            if (marksDiffer) {
                counts[2]++;
            }
            if ((both || marksDiffer) && firstViolations.size() < 6) {
                firstViolations.add("step " + step + " " + name + " both=" + both + " marks=" + marks() + " active=" + active());
            }
        }
        StringBuilder sb = new StringBuilder("\nFUZZ per entry point: calls / both-maps-set at return / marks differ from the active set at return\n");
        for (java.util.Map.Entry<String, int[]> e : perOp.entrySet()) {
            sb.append(String.format("  %-62s %5d %5d %5d%n", e.getKey(), e.getValue()[0], e.getValue()[1], e.getValue()[2]));
        }
        System.out.println(sb);
        assertEquals("first violations: " + firstViolations, 0, firstViolations.size());
    }
}
