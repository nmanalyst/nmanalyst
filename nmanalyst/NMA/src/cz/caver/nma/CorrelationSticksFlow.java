package cz.caver.nma;

import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import cz.caver.nma.gui.correlation.CorrelationDataset;
import cz.caver.nma.model.NMAResult;
import cz.caver.renderer.RenderingRefresher;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import javax.swing.SwingUtilities;
import org.apache.commons.lang3.tuple.Pair;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.util.Cancellable;
import org.openide.windows.WindowManager;

/**
 * Turning correlation sticks on and off, in one place.
 * <p>
 * WHY THIS EXISTS. This flow was written twice — once in
 * {@code NMATopComponent.jToggleCorrButton1ActionPerformed} and once in
 * {@code StructureCorrelationSticksViewAction.actionPerformed} — and the copies had already
 * drifted: only the action cancelled computations still running when the user switched the
 * feature off, and only the action skipped structures whose computation was already in flight.
 * Adding a third control on the correlation panel would have made three copies, so the behaviour
 * was moved here first, keeping the action's richer version.
 * <p>
 * WHAT ACTUALLY DRAWS THE STICKS, because it is not obvious from the call sequence:
 * {@code correlationStickBooleanStructMap} is the switch, and {@code CorrelationStrategy.render}
 * consults it on every frame through {@code getStructuresToRender}, skipping structures whose flag
 * is false and structures with a computation in flight. Switching ON therefore needs the flag set
 * AND the rendering type activated once — which {@code switchToCorrelationCache} and
 * {@code processComputationResult} do themselves. Switching OFF needs only the flag cleared and a
 * refresh; nothing is deactivated, and nothing needs to be.
 */
public final class CorrelationSticksFlow {

    private static final Log LOG = new Log(CorrelationSticksFlow.class);

    private final NMAController controller;

    public CorrelationSticksFlow(NMAController controller) {
        this.controller = controller;
    }

    /**
     * What a caller wants to happen around the flow. Both methods are optional: the toolbar action
     * has no panel to grey out, while the NMA panel disables its whole GUI for the duration.
     */
    @FunctionalInterface
    public interface Ui {

        /** Called whenever the toggles may need to re-read their state. */
        void refreshControls();

        /** Called with true before a computation starts and false once it has finished or failed. */
        default void setBusy(boolean busy) {
        }
    }

    /** The structures that can be switched on instantly, and those that must be computed first. */
    public static final class Partition {

        public final Set<Structure> cached;
        public final Set<Structure> needsComputation;

        Partition(Set<Structure> cached, Set<Structure> needsComputation) {
            this.cached = cached;
            this.needsComputation = needsComputation;
        }
    }

    /**
     * Splits structures by whether a correlation cache already exists for the chains their NMA
     * result was computed for. A structure with no NMA result is skipped entirely rather than
     * queued: there are no chains to key a correlation by, so the computation could not run.
     *
     * @param chainsOf the chains an NMA result was computed for, or null when there is no result
     * @param hasCache whether a cached correlation exists for a structure and those chains
     */
    public static Partition partitionByCache(Set<Structure> structures,
            Function<Structure, List<String>> chainsOf,
            BiPredicate<Structure, List<String>> hasCache) {
        Set<Structure> cached = new HashSet<>();
        Set<Structure> needsComputation = new HashSet<>();
        if (structures == null) {
            return new Partition(cached, needsComputation);
        }
        for (Structure structure : structures) {
            List<String> chains = chainsOf.apply(structure);
            if (chains == null) {
                continue;
            }
            if (hasCache.test(structure, chains)) {
                cached.add(structure);
            } else {
                needsComputation.add(structure);
            }
        }
        return new Partition(cached, needsComputation);
    }

    /**
     * Whether a toggle covering these structures should read as on: true when every consulted one
     * (the controller consults those with normal modes) shows its sticks (the controller: its flag
     * set and its correlations there, none still being computed). A press does the opposite.
     */
    public static boolean shouldShowToggleOn(Set<Structure> structures,
            Predicate<Structure> consulted, Predicate<Structure> shown) {
        // pressed exactly when every consulted structure shows its sticks; none consulted: not pressed
        if (structures == null || structures.stream().noneMatch(consulted)) {
            return false;
        }
        return structures.stream().filter(consulted).allMatch(shown);
    }

    /**
     * Switches correlation sticks on or off for the given structures.
     *
     * @param structures the structures to act on; the callers pass either every active structure
     * or the single structure a panel is showing
     */
    public void apply(Set<Structure> structures, boolean on, Ui ui) {
        if (structures == null || structures.isEmpty()) {
            return;
        }

        LOG.info("Correlation sticks " + (on ? "ON" : "OFF")
                + " for structures: " + structures.stream()
                        .map(Structure::getName).collect(Collectors.joining(", ")));

        // The switch itself. Everything below only makes sure there is something to draw.
        controller.setCorrelationToggleStateForAll(structures, on);

        if (on) {
            switchOn(structures, ui);
        } else {
            switchOff(structures, ui);
        }
    }

    private void switchOn(Set<Structure> structures, Ui ui) {
        Partition partition = partitionByCache(structures,
                structure -> {
                    Optional<NMAResult> nmaResult = controller.getLatestCompletedNMAResultByStructure(structure);
                    return nmaResult.isPresent()
                            ? nmaResult.get().getNMAs().getComputedForChainList()
                            : null;
                },
                controller::hasCorrelationCacheForChains);

        if (!partition.cached.isEmpty()) {
            for (Structure structure : partition.cached) {
                try {
                    Optional<NMAResult> nmaResult = controller.getLatestCompletedNMAResultByStructure(structure);
                    if (nmaResult.isPresent()) {
                        controller.switchToCorrelationCache(structure,
                                nmaResult.get().getNMAs().getComputedForChainList());
                    }
                } catch (Exception ex) {
                    LOG.error("Error switching to cached correlation for structure: "
                            + structure.getName(), ex);
                }
            }
            RenderingRefresher.requestRefresh();
        }

        // A structure already being computed must not be queued a second time.
        Set<Structure> toCompute = partition.needsComputation.stream()
                .filter(structure -> !controller.isCorrelationComputationActive(structure))
                .collect(Collectors.toSet());

        if (toCompute.isEmpty()) {
            ui.refreshControls();
            return;
        }

        compute(toCompute, ui);
    }

    private void compute(Set<Structure> toCompute, Ui ui) {
        ui.setBusy(true);

        final ProgressHandle batchProgress = ProgressHandleFactory.createHandle(
                "Computing correlations for " + toCompute.size() + " structures",
                new Cancellable() {
            @Override
            public boolean cancel() {
                controller.cancelCorrelationComputation();
                return true;
            }
        });
        batchProgress.start(toCompute.size());

        final int lastUnit = toCompute.size() - 1;
        final CorrelationComputationManager.ProgressListener progressListener
                = (structure, percentage, message) -> {
                    SwingUtilities.invokeLater(() -> {
                        try {
                            batchProgress.progress(structure.getName() + ": " + message,
                                    Math.min(lastUnit, percentage / 100));
                            if (percentage >= 100) {
                                ui.refreshControls();
                                controller.fireCorrelationSticksListeners(structure); // the other two controls in this same pass
                            }
                        } catch (Exception ex) {
                            LOG.error("Error updating progress UI: " + ex.getMessage());
                        }
                    });
                };
        controller.getCorrelationManager().addProgressListener(progressListener);

        controller.computeCorrelations(toCompute, () -> {
            try {
                controller.getCorrelationManager().removeProgressListener(progressListener);
                batchProgress.finish();
            } catch (Exception ex) {
                LOG.error("Error during progress cleanup: " + ex.getMessage());
            }
            RenderingRefresher.requestRefresh();
            ui.setBusy(false);
            ui.refreshControls();
            toCompute.forEach(controller::fireCorrelationSticksListeners); // the other two controls in this same pass
        }).whenComplete((results, failure) -> {
            try {
                if (failure == null) {
                    publish(results);
                } else {
                    report(failure);
                }
            } finally {
                WindowManager.getDefault().invokeWhenUIReady(() -> {
                    try {
                        controller.getCorrelationManager().removeProgressListener(progressListener);
                        batchProgress.finish();
                        ui.refreshControls();
                        toCompute.forEach(controller::fireCorrelationSticksListeners);
                    } catch (Exception ex) {
                        LOG.error("Error during final cleanup: " + ex.getMessage());
                    } finally {
                        ui.setBusy(false);
                    }
                });
            }
        });
        toCompute.forEach(controller::fireCorrelationSticksListeners); // the three controls grey in this same pass
    }

    /** Hands each computed dataset to the controller, which activates the rendering for it. */
    private void publish(List<Pair<Structure, CorrelationDataset>> results) {
        if (results == null) {
            return;
        }
        for (Pair<Structure, CorrelationDataset> result : results) {
            if (result == null || result.getKey() == null || result.getValue() == null) {
                continue;
            }
            final Structure structure = result.getKey();
            final CorrelationDataset dataset = result.getValue();
            WindowManager.getDefault().invokeWhenUIReady(() -> {
                try {
                    Optional<NMAResult> nmaResult = controller.getLatestCompletedNMAResultByStructure(structure);
                    List<String> chains = nmaResult.isPresent()
                            ? nmaResult.get().getNMAs().getComputedForChainList()
                            : null;
                    controller.processComputationResult(dataset, structure, chains);
                } catch (Exception ex) {
                    LOG.error("Error processing correlation result for structure: "
                            + structure.getName(), ex);
                }
            });
        }
    }

    private void report(Throwable failure) {
        Throwable rootCause = failure;
        while (rootCause instanceof CompletionException && rootCause.getCause() != null) {
            rootCause = rootCause.getCause();
        }
        if (rootCause instanceof InterruptedException || rootCause instanceof CancellationException) {
            LOG.warn("Correlation computation was interrupted or cancelled.");
        } else {
            LOG.error("Error during correlation computation: " + failure.getMessage());
        }
    }

    /**
     * Cancels anything still computing, then clears the switch. The cancellation runs off the EDT
     * because it waits on computation threads.
     */
    private void switchOff(Set<Structure> structures, Ui ui) {
        Set<Structure> computing = structures.stream()
                .filter(controller::isCorrelationComputationActive)
                .collect(Collectors.toSet());

        final CompletableFuture<Void> cancellation = new CompletableFuture<>();

        if (computing.isEmpty()) {
            cancellation.complete(null);
        } else {
            LOG.info("Cancelling active computations for " + computing.size() + " structures");

            final ProgressHandle cancelProgress = ProgressHandleFactory.createHandle(
                    "Stopping correlation computations...", (Cancellable) null);
            cancelProgress.start();
            cancelProgress.switchToIndeterminate();

            CompletableFuture.runAsync(() -> {
                try {
                    for (Structure structure : computing) {
                        try {
                            LOG.info("Cancelling computation for: " + structure.getName());
                            controller.cancelCorrelationComputationForStructure(structure);
                            // A short delay between cancellations avoids deadlocking the pool.
                            Thread.sleep(50);
                        } catch (Exception ex) {
                            LOG.error("Error cancelling computation for structure: "
                                    + structure.getName(), ex);
                        }
                    }
                    cancellation.complete(null);
                } catch (Exception ex) {
                    LOG.error("Error during batch cancellation: " + ex.getMessage());
                    cancellation.completeExceptionally(ex);
                } finally {
                    SwingUtilities.invokeLater(() -> {
                        try {
                            cancelProgress.finish();
                        } catch (Exception ex) {
                            LOG.error("Error finishing cancel progress", ex);
                        }
                    });
                }
            });
        }

        cancellation.thenRunAsync(() -> {
            for (Structure structure : structures) {
                if (hasCorrelationData(structure)) {

                    controller.setActiveCorrelationChartResult(structure, null);
                }
            }
            SwingUtilities.invokeLater(() -> {
                RenderingRefresher.requestRefresh();
                ui.refreshControls();
            });
        });
    }

    private boolean hasCorrelationData(Structure structure) {
        return controller.getCorrMapByStruct(structure) != null
                && !controller.getCorrMapByStruct(structure).isEmpty();
    }
}
