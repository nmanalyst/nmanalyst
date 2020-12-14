package cz.caver.gui.functions;

import caver.ui.CalculationException;
import com.caversoft.caverapi.caver3.api.Caver3;
import com.caversoft.caverapi.caver3.api.Caver3Params;
import com.caversoft.configuration.Configuration;
import com.caversoft.core.gui.dialog.Dialogs;
import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.core.vecmath.Box3f;
import com.caversoft.loader.AbstractStructureFileExporter;
import com.caversoft.loader.ExportManager;
import com.caversoft.loader.exception.StructureExportException;
import com.caversoft.loader.exception.StructureLoaderException;
import com.caversoft.loader.obj.OBJStructureExporter;
import com.caversoft.loader.pdb.PDBReader;
import com.caversoft.loader.pdb.PDBStructureExporter;
import com.caversoft.loader.pdb.PDBStructureLoader3DM;
import com.caversoft.loader.ply.PLYStructureExporter;
import com.caversoft.loader.stl.STLStructureExporter;
import com.caversoft.log.Log;
import com.caversoft.sites.Site;
import com.caversoft.sites.SiteController;
import com.caversoft.sites.SiteSource;
import com.caversoft.statistics.StatisticsFunctions;
import com.caversoft.statistics.gui.StatisticsTopComponent;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.StructureHelper;
import com.caversoft.structure.algorithm.HydrogenComputation;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import com.caversoft.structure.symmetry.SymmetryController;
import com.caversoft.tunnel.controller.CaverResult;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.gui.TunnelDialogsHelper;
import com.caversoft.tunnel.model.TunnelResult;
import cz.caver.caver2.computation.exceptions.StartingPointOutsideStructureException;
import cz.caver.controller.algorithm.alignment.AlignmentBase;
import cz.caver.controller.algorithm.alignment.CombinatorialExtensions;
import cz.caver.controller.algorithm.alignment.StructureAlignment;
import cz.caver.controller.algorithm.lsms.LevelSetSurface;
import cz.caver.controller.algorithm.lsms.LevelSetSurfaceMode;
import cz.caver.controller.algorithm.marchingcubes.MarchingCubes;
import cz.caver.controller.algorithm.mutagenesis.MutationController;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.gui.pores.PoreDetectionTopComponent;
import cz.visitlab.gui.molecule.structure.StructureTopComponent;
import cz.caver.gui.structure.algorithm.alignment.AlignmentTopComponent;
import cz.caver.gui.structure.algorithm.hydrogen.ComputeHydrogensDialog;
import cz.caver.gui.structure.algorithm.hydrogen.TitratableResiduesConfigurationDialog;
import cz.caver.gui.tunnel.TunnelTopComponent;
import cz.caver.gui.utilities.ErrorManager;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingRefresher;
import cz.caver.renderer.StructureRenderingType;
import cz.caver.renderer.renderable.RenderableStructure;
import cz.caver.renderer.settings.RenderingOptionsPanelController;
import cz.caver.renderer.strategy.structure.TransparentLevelSetSurfaceStrategy;
import cz.caver.renderer.util.CenteringUtils;
import cz.caver.renderer.util.SceneUtils;
import java.awt.EventQueue;
import java.io.File;
import java.io.IOException;
import java.io.StringReader;
import java.lang.reflect.InvocationTargetException;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EventListener;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.prefs.Preferences;
import java.util.stream.Collectors;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.vecmath.Matrix3f;
import javax.vecmath.Matrix4f;
import javax.vecmath.Point3f;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import net.tascalate.concurrent.CompletableTask;
import org.apache.commons.lang3.mutable.MutableBoolean;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.awt.StatusDisplayer;
import org.openide.util.Lookup;
import org.openide.util.NbPreferences;
import org.openide.util.RequestProcessor;
import org.openide.util.Task;
import org.openide.windows.WindowManager;

/**
 * Providing common tasks.
 * <p>
 * TODO common executor
 * TODO introduce task API
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public final class Functions {

    private static final Log log = new Log(Functions.class);
    
    private static final int TRAJECTORY_VISUALIZATION_LIMIT = 100;
    
    private static StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
    private static SiteController siteController = Lookup.getDefault().lookup(SiteController.class);
    private static RenderManager renderManager = Lookup.getDefault().lookup(RenderManager.class);
    private static Set<Structure> DSSPComputingStructures = new HashSet<>();
    
    private static RequestProcessor rp = new RequestProcessor("CA-GUI-Tasks", 1, true);
    private static RequestProcessor.Task task = null;
    
    public static void openPDBStructure3dm(final Map<String, List<String>> rawData) {
        final PDBStructureLoader3DM pdbsl = Lookup.getDefault().lookup(PDBStructureLoader3DM.class);
        final List<Structure> structures = new ArrayList<>();

        // progress handle for the file opening task is created
        final ProgressHandle ph = ProgressHandleFactory.createHandle("");

        // runnable class representing the task is created
        Runnable r = () -> {
            ph.start();
            // files are loaded
            for (Map.Entry<String, List<String>> entry : rawData.entrySet()) {
                try {
                    ph.setDisplayName("Loading structure " + entry.getKey() + "...");
                    for (String rawStruct : entry.getValue()) {
                        structures.addAll(pdbsl.loadStructureFromString(entry.getKey(), rawStruct, null));
                    }
                } catch (StructureLoaderException ex) {
                    JOptionPane.showMessageDialog(null, "Loading of structure file " + entry.getKey() + " failed. Could not open specified file or the file is not a valid PDB file!");
                }
            }
        };

        // create the loading task
        task = rp.create(r);
        task.addTaskListener((Task t) -> {
            WindowManager.getDefault().invokeWhenUIReady(() -> {
                // all loaded structures are added to the structure controller
                structureController.addStructures(structures, ph);
            });
            StatusDisplayer.getDefault().setStatusText("Structure file loading finished.");
            ph.finish();
        });
        
        // start the task
        task.schedule(0);
    }

    /**
     * Performs pores computation.
     *
     * @param sites
     * @param params
     */
    public static void computePores(final List<Site> sites, final Caver3Params params) {
        final TunnelController tunnelController = Lookup.getDefault().lookup(TunnelController.class);
        // structure for channel computation
        final Structure structure = siteController.getCurrentSite().getStructure();
        final String pdbCode = structure.toString();

        final TunnelResult computedTunnels = new TunnelResult(tunnelController.generateTunnelResultId(), siteController.getCurrentSite(), tunnelController.getIncludedResidueTypes());
        // message for progress handle is determined
        String message = "Computing pores for " + structure + " ...";
        // progress handle for task is created

        final ProgressHandle ph = ProgressHandleFactory.createHandle(message); //, new Cancellable() {

        // computation task is created
        task = rp.create(() -> {
            ph.start();
            try {
                TunnelResult tmpResult = tunnelController.computePores(structure, sites, computedTunnels.getId(), params, pdbCode);
                
                if (tmpResult.getTunnelCount() == 0) {
                    NotifyDescriptor d = new NotifyDescriptor.Message("No tunnel was found! Try different settings.", NotifyDescriptor.INFORMATION_MESSAGE);
                    DialogDisplayer.getDefault().notify(d);
                } else {
                    computedTunnels.addTunnels(tmpResult.getTunnels());
                    computedTunnels.setFilenames(tmpResult.getFilenames());
                    computedTunnels.setCaver3ConfigData(tmpResult.getCaver3SettingsData());
                    computedTunnels.setComputationDirectory(tmpResult.getComputationDirectory());
                }
            } catch (IOException ex) {
                Dialogs.fileManagementError();
            } catch (OutOfMemoryError ex) {
                Dialogs.outOfMemoryError();
            } catch (CalculationException ex) {
                TunnelDialogsHelper.channelComputationFailed(ex);
            } catch (StartingPointOutsideStructureException ex) {
                TunnelDialogsHelper.startingPointOutsideTheStructure();
            } catch (Exception ex) {
                log.error("Caver computation failed due to unexpected error", ex);
                ErrorManager.getDefault().notify("Caver computation failed due to unexpected error", ex);
            }
        });

        task.addTaskListener((Task t) -> {
            WindowManager.getDefault().invokeWhenUIReady(() -> {
                if (computedTunnels.getTunnelCount() > 0) {
                    tunnelController.addTunnelResult(structure, computedTunnels, params);
                }
                
                PoreDetectionTopComponent ctc = (PoreDetectionTopComponent) WindowManager.getDefault().findTopComponent("MoreSitesPoreDetectionTopComponent");
                ctc.setGUIState(true);
            });
            
            ph.finish();
            StatusDisplayer.getDefault().setStatusText("Pore computation for structure " + structure + " finished successfully.");
        });

        // task is started
        task.schedule(0);
    }

    /**
     * Performs channel computation on a single structure frame.
     *
     * @param params CAVER 3 parameters
     * @param openStatistics whether to open statistics window
     */
    public static void computeStaticTunnels(Caver3Params params, boolean openStatistics) {
        computeStaticTunnels(params, openStatistics, null);
    }
    
    /**
     * Performs channel computation on a single structure frame.
     *
     * @param params CAVER 3 parameters
     * @param openStatistics whether to open statistics window
     * @param listener listener
     */
    public static void computeStaticTunnels(Caver3Params params, boolean openStatistics, Listener listener) {
        TunnelController tunnelController = Lookup.getDefault().lookup(TunnelController.class);
        // structure for channel computation
        Structure structure = siteController.getCurrentSite().getStructure();

        TunnelResult tunnels = new TunnelResult(tunnelController.generateTunnelResultId(),
                siteController.getCurrentSite(), tunnelController.getIncludedResidueTypes());
        
        // message for progress handle is determined
        String message = "Computing tunnels for " + structure + "...";
        
        // progress handle for task is created
        ProgressHandle ph = ProgressHandleFactory.createHandle(message);

        // computation task is created
        task = rp.create(() -> {
            ph.start();
            try {
                CaverResult cr = tunnelController.computeTunnels(structure, tunnels.getId(), params);
                TunnelResult tr = cr.getTunnelResult();
                
                if (tr.getTunnelCount() == 0) {
                    NotifyDescriptor d = new NotifyDescriptor.Message("No tunnel was found! Try different settings.", NotifyDescriptor.INFORMATION_MESSAGE);
                    DialogDisplayer.getDefault().notify(d);
                } else {
                    tunnels.addTunnels(tr.getTunnels());
                    tunnels.setFilenames(tr.getFilenames());
                    tunnels.setCaver3ConfigData(tr.getCaver3SettingsData());
                    tunnels.setComputationDirectory(tr.getComputationDirectory());
                }
            } catch (IOException ex) {
                Dialogs.fileManagementError();
            } catch (OutOfMemoryError ex) {
                Dialogs.outOfMemoryError();
            } catch (CalculationException ex) {
                TunnelDialogsHelper.channelComputationFailed(ex);
            } catch (StartingPointOutsideStructureException ex) {
                TunnelDialogsHelper.startingPointOutsideTheStructure();
            } catch (Exception ex) {
                log.error("Caver computation failed due to unexpected error", ex);
                ErrorManager.getDefault().notify("Caver computation failed due to unexpected error", ex);
            }
        });

        task.addTaskListener((Task t) -> {
            ph.finish();
            StatusDisplayer.getDefault()
                    .setStatusText("Tunnel computation for structure " + structure + " finished successfully.");
            
            WindowManager.getDefault().invokeWhenUIReady(() -> {
                if (tunnels.getTunnelCount() > 0) {
                    tunnelController.addTunnelResult(structure, tunnels, params);
                }
                
                TunnelTopComponent ttc = (TunnelTopComponent) WindowManager.getDefault()
                        .findTopComponent(TunnelTopComponent.ID);
                
                if (!structureController.getActiveStructures().isEmpty()) {
                    ttc.setGUIEnabled(true);
                }
            });
            
            WindowManager.getDefault().invokeWhenUIReady(() -> {
                if (openStatistics) {
                    StatisticsTopComponent statistics = (StatisticsTopComponent) WindowManager.getDefault()
                            .findTopComponent(StatisticsTopComponent.ID);
                    if (statistics != null) {
                        if (!statistics.isOpened()) {
                            statistics.open();
                        }
                        statistics.requestActive();
                        // addStatisticsPanel is called by handler after the tunnel result is added
                    }
                }
                
                // re-enable structure removing
                StructureTopComponent stc = (StructureTopComponent) WindowManager.getDefault()
                        .findTopComponent(StructureTopComponent.UNIQUE_ID);
                if (stc != null) {
                    stc.getStructurePanel(structure).setCloseEnabled(true);
                }
                
                // notify listener
                // TODO use Promise instead of listener
                if (listener != null) {
                    listener.functionFinished();
                }
            });
        });

        // task is started
        task.schedule(0);
    }

    /**
     * Performs computation on the dynamic structure.
     *
     * @param params CAVER 3 parameters
     * @param openStatistics whether to open statistics window
     */
    public static void computeDynamicTunnels(Caver3Params params, boolean openStatistics) {
        computeDynamicTunnels(params, openStatistics, null);
    }
    
    /**
     * Performs computation on the dynamic structure.
     *
     * @param params CAVER 3 parameters
     * @param openStatistics whether to open statistics window
     * @param listener listener
     */
    public static void computeDynamicTunnels(Caver3Params params, boolean openStatistics, Listener listener) {
        TunnelController tc = Lookup.getDefault().lookup(TunnelController.class);
        
        // structure for tunnel computation
        Structure structure = structureController.getFirstActiveStructure();

        int startFrame = params.getStartFrame();
        int endFrame = params.getEndFrame();

        List<Integer> frames = new ArrayList<>();
        for (int i = startFrame; i <= endFrame; i += params.getSparsity()) {
            frames.add(i - 1);
        }
        
        // check frames to compute
        if (frames.isEmpty()) {
            TunnelDialogsHelper.noSnapshotsFound(startFrame, endFrame);
            // enable tunnel computation GUI
            TunnelTopComponent ttc = (TunnelTopComponent) WindowManager.getDefault()
                    .findTopComponent(TunnelTopComponent.ID);
            ttc.setGUIEnabled(true);
            return;
        }
        
        TunnelResult tunnels = new TunnelResult(
                tc.generateTunnelResultId(),
                siteController.getCurrentSite(),
                tc.getIncludedResidueTypes());

        MutableBoolean surrounding = new MutableBoolean(false);
        boolean trajectoryPdb = frames.size() <= TRAJECTORY_VISUALIZATION_LIMIT;
        
        // message for progress handle is determined
        String message = "Computing tunnels for " + structure.getName() + "...";
        ProgressHandle ph = ProgressHandleFactory.createHandle(message);

        // computation task is created
        task = rp.create(() -> {
            ph.start();
            try {
                CaverResult cr = tc.computeDynamicTunnels(structure, tunnels.getId(), frames, params, trajectoryPdb);
                TunnelResult tr = cr.getTunnelResult();
                
                if (tr.getTunnelCount() == 0) {
                    NotifyDescriptor d = new NotifyDescriptor.Message("No tunnel was found! Try different settings.", NotifyDescriptor.INFORMATION_MESSAGE);
                    DialogDisplayer.getDefault().notify(d);
                } else {
                    tunnels.addTunnels(tr.getTunnels());
                    tunnels.setCaver3ConfigData(tr.getCaver3SettingsData());
                    tunnels.setComputationDirectory(tr.getComputationDirectory());
                    tunnels.setFilenames(tr.getFilenames());
                    // pass surroudning residues computed state
                    surrounding.setValue(cr.isSurroundingResiduesComputed());
                }
            } catch (IOException ex) {
                Dialogs.fileManagementError();
            } catch (OutOfMemoryError ex) {
                Dialogs.outOfMemoryError();
            } catch (CalculationException ex) {
                TunnelDialogsHelper.channelComputationFailed(ex);
            } catch (StartingPointOutsideStructureException ex) {
                TunnelDialogsHelper.startingPointOutsideTheStructure();
            } catch (Exception ex) {
                log.error("Caver computation failed due to unexpected error", ex);
                ErrorManager.getDefault().notify("Caver computation failed due to unexpected error", ex);
            }
        });

        // on finish task
        task.addTaskListener((Task t) -> {
            ph.finish();
            StatusDisplayer.getDefault()
                    .setStatusText("Tunnel computation for structure " + structure.getName() + " finished successfully.");
            
            WindowManager.getDefault().invokeWhenUIReady(() -> {
                if (tunnels.getTunnelCount() > 0) {
                    tc.addTunnelResult(structure, tunnels, params);
                }
                
                TunnelTopComponent ttc = (TunnelTopComponent) WindowManager.getDefault()
                        .findTopComponent(TunnelTopComponent.ID);
                ttc.setGUIEnabled(true);
            });
            
            WindowManager.getDefault().invokeWhenUIReady(() -> {
                if (openStatistics) {
                    StatisticsTopComponent statistics = (StatisticsTopComponent) WindowManager.getDefault()
                            .findTopComponent(StatisticsTopComponent.ID);
                    if (statistics != null) {
                        if (!statistics.isOpened()) {
                            statistics.open();
                        }
                        statistics.requestActive();
                        // addStatisticsPanel is called by handler after the tunnel result is added
                    }
                }
                
                // re-enable structure removing
                StructureTopComponent stc = (StructureTopComponent) WindowManager.getDefault()
                        .findTopComponent(StructureTopComponent.UNIQUE_ID);
                if (stc != null) {
                    stc.getStructurePanel(structure).setCloseEnabled(true);
                }
                
                // notify listener
                if (listener != null) {
                    listener.functionFinished();
                }
            });
            
            WindowManager.getDefault().invokeWhenUIReady(() -> {
                if (surrounding.isFalse()) {
                    // surrounding residues not computed yet
                    // ask whether to compute surrouding residues now or later
                    int tunnelCount = tunnels.getTunnels().stream()
                            .mapToInt(tun -> tun.getTunnelSnapshotCount()).sum();
                    
                    String surroundingMessage = "There are " + tunnelCount + " detected tunnels. "
                            + "Are you sure you want to compute the surrounding residues? It may take few minutes.";
                    
                    if (Dialogs.showYesNoConfirmDialog(surroundingMessage, "Tunnel Computation")) {
                        StatisticsFunctions.computeBottlenecks(structure, tunnels);
                    }
                }
                
                if (params.getSaveVisualization() && !trajectoryPdb) {
                    // trajectory PDB not save yet
                    // estimate trajectory size
                    PDBStructureExporter pdbse = new PDBStructureExporter();
                    long frameSize = pdbse.exportData(structure.getAtoms(), 0).length();
                    long trajectorySizeMB = frames.size() * frameSize / 1024 / 1024;
                    
                    // ask whether to compute multimodel visualization PDB
                    String trajectoryMessage = "<html>The multimodel trajectory PDB for PyMOL visualization would take approximately "
                            + trajectorySizeMB + " MB.<br>Are you sure you want to create it? It may take few minutes.";
                    
                    if (Dialogs.showYesNoConfirmDialog(trajectoryMessage, "Tunnel Computation")) {
                        writeTrajectoryVisualizationPdb(tunnels.getComputationDirectory(), structure, frames);
                    }
                }
            });
        });

        // start task
        task.schedule(0);
    }

    /**
     * Additional computation of tunnel lining and bottleneck residues.
     *
     * @param structure
     * @param result
     */
//    public static void computeTunnelResidues(Structure structure, TunnelResult result) {
//        TunnelController tc = Lookup.getDefault().lookup(TunnelController.class);
//        StatisticsTopComponent stc = (StatisticsTopComponent) WindowManager.getDefault()
//                .findTopComponent(StatisticsTopComponent.ID);
//
//        ProgressHandle ph = ProgressHandleFactory.createHandle("Computing tunnel lining residues...");
//
//        task = rp.create(() -> {
//            ph.start();
//            try {
//                tc.computeBottlenecks(structure, result);
//            } catch (Exception ex) {
//                log.error("Computation of tunnel residues failed", ex);
//            }
//        });
//
//        // on finish task
//        task.addTaskListener((Task t) -> {
//            WindowManager.getDefault().invokeWhenUIReady(() -> {
//                stc.addResiduesStatisticsPanel(structure, result);
//            });
//            
//            ph.finish();
//            StatusDisplayer.getDefault().setStatusText("Tunnel lining residues computed successfully.");
//        });
//
//        // start task
//        task.schedule(0);
//    }

    private static void writeTrajectoryVisualizationPdb(File caverOutDir, Structure structure, List<Integer> frames) {
        // message for progress handle is determined
        String message = "Writing trajectory visualization PDB for " + structure.getName() + "...";
        ProgressHandle ph = ProgressHandleFactory.createHandle(message);

        // computation task is created
        task = rp.create(() -> {
            ph.start();
            try {
                Caver3.writeTrajectoryVisualizationPdb(caverOutDir, structure, frames);
            } catch (IOException ex) {
                ErrorManager.getDefault().notify("Failed to write trajectory PDB for " + structure.getName(), ex);
            }
        });
        
        task.addTaskListener(t -> {
            ph.finish();
        });
        
        // start task
        task.schedule(0);
    }
    
    /**
     * Removes hydrogen atoms from the structure.
     *
     * @param structures
     */
    public static void removeHydrogenAtoms(Set<Structure> structures) {
        if (structures.isEmpty()) {
            return;
        }

        for (Structure s : structures) {
            String message = String.format("Removing hydrogens from %s ...", s);
            final ProgressHandle ph = ProgressHandleFactory.createHandle(message);
            final List<StructureElement> removedAtoms = new ArrayList<>();
            
            Runnable r = () -> {
                ph.start();
                structureController.lockStructureWrite(s);
                try {
                    removedAtoms.addAll(StructureHelper.removeHydrogenAtoms(s));
                } finally {
                    structureController.unlockStructureWrite(s);
                }
            };

            task = rp.create(r);
            task.addTaskListener((Task t) -> {
                WindowManager.getDefault().invokeWhenUIReady(() -> {
                    ph.finish();
                    structureController.updateStructureRemovedElements(s, removedAtoms);
                    RenderingRefresher.requestRefresh();
                });
            });
            
            task.schedule(0);
        }
    }

    public static void removeWaterResidues(Set<Structure> structures) {
        removeWaterResidues(structures, null);
    }

    /**
     * Removes hydrogen atoms from the structure.
     *
     * @param structures structures
     * @param listener listener
     */
    public static void removeWaterResidues(Set<Structure> structures, final Listener listener) {
        if (structures.isEmpty()) {
            return;
        }
        
        for (Structure s : structures) {
            String message = String.format("Removing water residues from %s ...", s);
            final ProgressHandle ph = ProgressHandleFactory.createHandle(message);
            
            Callable<List<Residue>> c = () -> {
                ph.start();
                structureController.lockStructureWrite(s);
                try {
                    return StructureHelper.removeWaterResidues(s);
                } finally {
                    structureController.unlockStructureWrite(s);
                }
            };

            FutureTask<List<Residue>> future = new FutureTask<>(c);
            
            task = rp.create(future);
            task.addTaskListener((Task t) -> {
                WindowManager.getDefault().invokeWhenUIReady(() -> {
                    ph.finish();
                    try {
                        structureController.updateStructureRemovedElements(s, future.get());
                    } catch (InterruptedException | ExecutionException ex) {
                        // TODO log EE
                    }
                    RenderingRefresher.requestRefresh();
                    if (listener != null) {
                        listener.functionFinished();
                    }
                });
            });
            
            task.schedule(0);
        }
    }

    /**
     * Removes ligands from the structure.
     *
     * @param structure
     * @param includedResidueTypes
     */
    public static void removeLigands(final Structure structure, final Set<String> includedResidueTypes) {
        String message = String.format("Removing ligands from %s ...", structure.getName());
        final ProgressHandle ph = ProgressHandleFactory.createHandle(message);
        
        Callable<List<Residue>> c = () -> {
            ph.start();
            structureController.lockStructureWrite(structure);
            try {
                return StructureHelper.removeLigands(structure, includedResidueTypes);
            } finally {
                structureController.unlockStructureWrite(structure);
            }
        };

        FutureTask<List<Residue>> future = new FutureTask<>(c);
        
        task = rp.create(future);
        task.addTaskListener((Task t) -> {
            WindowManager.getDefault().invokeWhenUIReady(() -> {
                ph.finish();
                try {
                    structureController.updateStructureRemovedElements(structure, future.get());
                } catch (InterruptedException | ExecutionException ex) {
                    // TODO log EE
                }
                RenderingRefresher.requestRefresh();
            });
        });
        
        task.schedule(0);
    }

    /**
     * Computes hydrogens and adds them to the structure.
     *
     * @param structures
     */
    public static void computeHydrogens(Set<Structure> structures) {
        ComputeHydrogensDialog chd =
                new ComputeHydrogensDialog(WindowManager.getDefault().getMainWindow());
        chd.setMultipleStructures(structures.size() > 1);

        boolean yesToAll = false;
        Set<Structure> included = new HashSet<>();
        for (Structure s : structures) {
            if (s.isHydrogenPresent()) {
                if (yesToAll) {
                    included.add(s);
                } else {
                    // ask user whether to remove present hydrogens
                    chd.setVisible(true);
                    int status = chd.getReturnStatus();
                    if (status == ComputeHydrogensDialog.YES) {
                        included.add(s);
                    } else if (status == ComputeHydrogensDialog.YES_TO_ALL) {
                        included.add(s);
                        yesToAll = true;
                    } else if (status == ComputeHydrogensDialog.CANCEL) {
                        return;
                    }
                }
            } else {
                included.add(s);
            }
        }
        
        if (included.isEmpty()) {
            return;
        }

        String message;
        if (included.size() == 1) {
            message = String.format("Computing hydrogens for %s ...", included.iterator().next());
        } else {
            message = "Computing hydrogens for multiple structures ...";
        }

        ProgressHandle ph = ProgressHandleFactory.createHandle(message);

        Runnable r = () -> {
            ph.start();
            
            for (Structure s : included) {
                if (s.isHydrogenPresent()) {
                    // remove present hydrogens
                    Set<Atom> removedAtoms = new HashSet<>();
                    structureController.lockStructureWrite(s);
                    try {
                        removedAtoms.addAll(StructureHelper.removeHydrogenAtoms(s));
                    } finally {
                        structureController.unlockStructureWrite(s);
                    }
                    
                    // notify hydrogens removal
                    try {
                        // invokeAndWait is on purpose here:
                        //   1. we do not hold the write lock
                        //   2. hydrogens are not computed (added) yet
                        EventQueue.invokeAndWait(() -> {
                            structureController.updateStructureRemovedElements(s, new ArrayList<>(removedAtoms));
                        });
                    } catch (InterruptedException ex) {
                        // TODO cancel
                    } catch (InvocationTargetException ex) {
                        log.error(ex.getTargetException());
                    }
                }
                
                // compute hydrogens
                HydrogenComputation hc = new HydrogenComputation();
                structureController.lockStructureWrite(s);
                try {
                    hc.addHydrogensToStructure(s);
                } finally {
                    structureController.unlockStructureWrite(s);
                }
                
                // notify hydrogens addition
                WindowManager.getDefault().invokeWhenUIReady(() -> {
                    // present element types are refreshed
                    s.refreshPresentElementTypes();
                    structureController.updateStructureAddedElements(s, hc.getAddedAtoms());
                    RenderingRefresher.requestRefresh();
                });
            }
            
            ph.finish();
        };

        task = rp.create(r);
        task.schedule(0);
    }

    /**
     * Computes hydrogens and adds them to the structure. The method enables to
     * change protonation of residues in the structure.
     * 
     * @param structure
     * @param titratableDialog 
     */
    public static void computeHydrogens(Structure structure, TitratableResiduesConfigurationDialog titratableDialog) {
        // change residue protonation
        if (titratableDialog != null) {
            structureController.lockStructureWrite(structure);
            try {
                Map<Residue, String> changes = titratableDialog.getChanges();
                // change protonation by changing residue names
                for (Map.Entry<Residue, String> ch : changes.entrySet()) {
                    ch.getKey().setIdentifier(ch.getValue());
                }
                structure.refreshPresentElementTypes();
                structureController.updateStructure(structure); // TODO is it needed?
            } finally {
                structureController.unlockStructureWrite(structure);
            }
        }
        
        computeHydrogens(Collections.singleton(structure));
    }
    
    /**
     * Performs structure alignment computation on given structures.
     *
     * @param alignment an alignment algorithm
     * @param atc reference to {@link AlignmentTopComponent} or null
     */
    public static void computeSequenceAlignment(final AlignmentBase alignment, final AlignmentTopComponent atc) {
        final Structure s1 = alignment.getStructure1();
        final Structure s2 = alignment.getStructure2();
        
        final ProgressHandle ph = ProgressHandleFactory.createHandle(
                "Computing structure alignment between " + s1.getName() + " and " + s2.getName() + "...");
        
        Runnable r = () -> {
            ph.start();
            
            structureController.lockStructureWrite(s1);
            structureController.lockStructureWrite(s2);
            try {
                s1.getSequenceGaps().clear();
                s2.getSequenceGaps().clear();
                
                alignment.load();
                alignment.align();
                //alignment.printAlignment();
                alignment.applyAlignment();
            } catch (IllegalArgumentException ex) {
                log.error("Error loading sequences!", ex);
            } catch (NullPointerException ex) {
                log.error("Aligning empty sequences!", ex);
            } finally {
                structureController.unlockStructureWrite(s1);
                structureController.unlockStructureWrite(s2);
            }
        };
        
        // create the computation task
        task = rp.create(r);
        task.addTaskListener((Task t) -> {
            WindowManager.getDefault().invokeWhenUIReady(() -> {
                ph.finish();
                
                if (atc != null) {
                    // output of score
                    int score = alignment.getAlignment().getScore();
                    DecimalFormat df = new DecimalFormat("#.##");
                    atc.setComputedScore(df.format(score));
                }
                
                structureController.updateStructure(s1);
                structureController.updateStructure(s2);
                
                // TODO add updateStructureXXX method to structure controller
                // TODO probably remove
                structureController.fireStructureOrderChangedEvent(Arrays.asList(s1, s2));
                
                StatusDisplayer.getDefault().setStatusText(
                        "Alignment computation for structures " + s1.getName()
                                + " and " + s2.getName() + " finished successfully.");
            });
        });

        // start the task
        task.schedule(0);
    }

    /**
     * Performs structure alignment computation on given structures. Aligns
     * structure {@code s2} to {@code s1}.
     *
     * @param s1 first structure
     * @param s2 second structure
     * @param atc reference to {@link AlignmentTopComponent} or null
     */
    public static void computeStructureAlignment(final Structure s1, final Structure s2, final AlignmentTopComponent atc) {
        final CombinatorialExtensions ce = Lookup.getDefault().lookup(CombinatorialExtensions.class);
        
        final ProgressHandle ph = ProgressHandleFactory.createHandle(
                "Computing structure alignment between " + s1.getName() + " and " + s2.getName() + "...");
        
        Callable<StructureAlignment> c = () -> {
            ph.start();
            
            Vector3f[] coords1;
            Vector3f[] coords2;
            
            structureController.lockStructureRead(s1);
            structureController.lockStructureRead(s2);
            try {
                // get C-alpha coordinates of the two selected structures
                List<Atom> c1 = s1.getCAlphaAtoms();
                List<Atom> c2 = s2.getCAlphaAtoms();
                
                // save their coordinates
                Point3f p = new Point3f();
                coords1 = new Vector3f[c1.size()];
                coords2 = new Vector3f[c2.size()];
                for (int i = 0; i < c1.size(); i++) {
                    coords1[i] = c1.get(i).getPosition(0);
                }
                for (int i = 0; i < c2.size(); i++) {
                    coords2[i] = c2.get(i).getPosition(0);
                }
            } finally {
                structureController.unlockStructureRead(s1);
                structureController.unlockStructureRead(s2);
            }
            
            // get the alignment
            return ce.align(coords1, coords2);
        };
        
        final FutureTask<StructureAlignment> future = new FutureTask<>(c);
        
        // create the computation task
        task = rp.create(future);
        task.addTaskListener((Task t) -> {
            WindowManager.getDefault().invokeWhenUIReady(() -> {
                ph.finish();
                try {
                    StructureAlignment sa = future.get();
                    // output of RMSD
                    DecimalFormat df = new DecimalFormat("#.##");
                    if (atc != null) {
                        atc.setComputedRMSD(df.format(sa.getRMSD()));
                    }
                    // align visualized molecules
                    renderManager.applyAlignment(sa.getTranslationA(), sa.getTranslationB(),
                            sa.getRotationMatrix(), s1, s2);
                } catch (InterruptedException ex) {
                    // future is already done
                } catch (ExecutionException ex) {
                    log.error(ex);
                }
                StatusDisplayer.getDefault().setStatusText("Alignment computation for structures "
                            + s1.getName() + " and " + s2.getName() + " finished successfully.");
            });
        });

        // start the task
        task.schedule(0);
    }

    /**
     * Converts binding site of the structure {@code from} given by
     * {@code position} for the structure {@code to}. The conversion is
     * performed by aligning the structures ({@see CombinatorialExtensions}) and
     * transforming the {@code position} to the coordinate frame of {@code to}.
     *
     * @param to
     * @param from
     * @param position
     * @param align
     */
    public static void convertSite(final Structure to, final Structure from, final Vector3f position, boolean align) {
        final CombinatorialExtensions ce = Lookup.getDefault().lookup(CombinatorialExtensions.class);
        final SiteController sc = Lookup.getDefault().lookup(SiteController.class);
        
        final ProgressHandle ph = ProgressHandleFactory.createHandle(
                "Converting binding site of " + from.getName() + " for " + to.getName() + "...");
        
        Callable<StructureAlignment> c = () -> {
            ph.start();
            
            Vector3f[] coords1;
            Vector3f[] coords2;
            
            structureController.lockStructureRead(to);
            structureController.lockStructureRead(from);
            try {
                // get c-alpha coordinates of the two selected structures
                List<Atom> c1 = from.getCAlphaAtoms();
                List<Atom> c2 = to.getCAlphaAtoms();
                
                // save their coordinates
                Point3f p = new Point3f();
                coords1 = new Vector3f[c1.size()];
                coords2 = new Vector3f[c2.size()];
                for (int i = 0; i < c1.size(); i++) {
                    coords1[i] = c1.get(i).getPosition(0);
                }
                for (int i = 0; i < c2.size(); i++) {
                    coords2[i] = c2.get(i).getPosition(0);
                }
            } finally {
                structureController.unlockStructureRead(to);
                structureController.unlockStructureRead(from);
            }
            
            // compute the alignment
            return ce.align(coords1, coords2);
        };
        
        FutureTask<StructureAlignment> future = new FutureTask<>(c);
        
        // create the computation task
        task = rp.create(future);
        task.addTaskListener((Task t) -> {
            WindowManager.getDefault().invokeWhenUIReady(() -> {
                ph.finish();
                
                StructureAlignment sa;
                try {
                    sa = future.get();
                } catch (InterruptedException ex) {
                    return; // task is already DONE, making the compiler happy
                } catch (ExecutionException ex) {
                    log.error(ex);
                    return;
                }
                
                if (align) {
                    // align molecules
                    renderManager.applyAlignment(sa.getTranslationA(), sa.getTranslationB(),
                            sa.getRotationMatrix(), from, to);
                }
                
                Matrix4f identity = new Matrix4f();
                identity.setIdentity();
                Matrix4f fromTransformation = getAlignmentTransformation(sa.getTranslationA(), identity);
                Matrix4f toTransformation = getAlignmentTransformation(sa.getTranslationB(), sa.getRotationMatrix());
                toTransformation.invert();
                
                Point3f toPosition = new Point3f(position);
                fromTransformation.transform(toPosition);
                toTransformation.transform(toPosition);
                
                Site site = new Site(to, SiteSource.CUSTOM);
                site.setPosition(new Vector3f(toPosition));
                
                sc.addSite(to, site);
                sc.setLastUsedSite(to, site);
                
                JOptionPane.showMessageDialog(null, "Converted binding site for structure "
                        + to.getName() + " stored as " + site + ".");
            });
        });

        // start the task
        task.schedule(0);
    }
    
    private static Matrix4f getAlignmentTransformation(Vector3f translation, Matrix4f rotation) {
        // handle possible improper rotation
        Matrix3f rotScale = new Matrix3f();
        rotation.getRotationScale(rotScale);
        if (rotScale.determinant() < 0) {
            // fix improper rotation calculated by alignment
            rotScale.setScale(-1f);
        }
        // FIXME inverse of rotation is used in Transformable.updateTransformation()
        Matrix4f invRotation = new Matrix4f(rotation);
        invRotation.setRotationScale(rotScale);
        invRotation.transpose(); // invert
        
        Matrix4f centeringTranslation = new Matrix4f();
        centeringTranslation.setIdentity();
        centeringTranslation.setTranslation(translation);
        
        Matrix4f transformation = new Matrix4f();
        transformation.set(invRotation);
        transformation.mul(centeringTranslation);
        
        return transformation;
    }
    
    /**
     * Exports dynamic structures as a series of PDBs.
     * 
     * @param structures
     * @param outputDir
     */
    public static void exportStructureTrajectoryToPDB(final Set<Structure> structures, final File outputDir) {
        for (final Structure structure : structures) {
            String message = String.format("Exporting %s to PDB ...", structure);
            final ProgressHandle ph = ProgressHandleFactory.createHandle(message);
            
            Runnable r = () -> {
                ph.start();
                
                structureController.lockStructureRead(structure);
                try {
                    for (int s = 0; s < structure.getSnapshotCount(); s++) {
                        File file = new File(outputDir.getAbsolutePath(),
                                structure.toString() + String.format("_%04d.pdb", (s + 1)));
                        // export is performed
                        new PDBStructureExporter().exportStructure(structure, s, file, true);
                    }
                } catch (StructureExportException ex) {
                    log.error(ex);
                } finally {
                    structureController.unlockStructureRead(structure);
                }
            };
            
            // create the computation task
            task = rp.create(r);
            task.addTaskListener((Task t) -> {
                ph.finish();
                StatusDisplayer.getDefault().setStatusText("Export to file " + outputDir.getPath() + " finished successfully.");
            });

            // start the task
            task.schedule(0);
        }
    }

    /**
     * Performs export of a structure to a PDB file.
     *
     * @param structures
     * @param outputFile
     */
    public static void exportStructureToPDB(Set<Structure> structures, File outputFile) {
        for (Structure s : structures) {
            String message = String.format("Exporting %s to PDB ...", s);
            ProgressHandle ph = ProgressHandleFactory.createHandle(message);
        
            Runnable r = () -> {
                ph.start();
                
                structureController.lockStructureRead(s);
                try {
                    File file = outputFile;
                    if (outputFile.isDirectory()) {
                        file = new File(outputFile, s.toString() + ".pdb");
                    }
                    // transform atom positions to scene space in order to
                    // re-load structure to its expected location
                    List<Point3f> positions = SceneUtils.scenePositions(s.getAtoms());
                    // export is performed
                    new PDBStructureExporter().exportStructure(s, positions, file);
                } catch (StructureExportException ex) {
                    log.error("Structure export failed", ex);
                } finally {
                    structureController.unlockStructureRead(s);
                }
            };
            
            // create the computation task
            task = rp.create(r);
            task.addTaskListener((Task t) -> {
                ph.finish();
                StatusDisplayer.getDefault().setStatusText("Export to file " + outputFile.getPath() + " finished successfully.");
            });

            // start the task
            task.schedule(0);
        }
    }

    /**
     * Imports tunnels previously computed using CAVER 3. The user is asked to
     * provide a results directory using a dialog.
     * 
     * @param structure a structure for which to import the tunnels
     */
    public static void importCaver3Results(Structure structure) {
        final String CAVER_IMPORT_DIR = "CAVER_IMPORT_DIR";
        
        String caverHome = (String) Configuration.getDefault().getParameter("CAVER_HOME_DIR");
        
        // TODO keep preferences along with the action
        Preferences p = NbPreferences.forModule(Functions.class);
        String importDir = p.get(CAVER_IMPORT_DIR, caverHome);
        
        JFileChooser fc = new JFileChooser(importDir);
        fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);

//        TunnelTopComponent ttc =
//                (TunnelTopComponent) WindowManager.getDefault().findTopComponent(TunnelTopComponent.ID);
//        if (ttc != null) {
//            File outputDir = ttc.getPreferredDir();
//            if (outputDir.exists()) {
//                fc.setSelectedFile(outputDir);
//            }
//        }

        int code = fc.showDialog(null, "Select Caver 3 Output Directory");
        if (code == JFileChooser.APPROVE_OPTION) {
            File selectedDir = fc.getSelectedFile();

            if (!Caver3.isValidCaver3OutputDirectory(selectedDir)) {
                JOptionPane.showMessageDialog(null, String.format("The selected directory \"%s\" is not a proper Caver3 output directory!", selectedDir.getAbsolutePath()), "Wrong input directory", JOptionPane.ERROR_MESSAGE);
                return;
            }
            
            // keep last import directory
            p.put(CAVER_IMPORT_DIR, selectedDir.getParent());

            importCaver3Results(structure, selectedDir);
        }
    }
    
    /**
     * Imports tunnels previously computed using CAVER 3.
     * 
     * @param structure a structure for which to import the tunnels
     * @param resultsDir CAVER 3 computation output directory
     */
    public static void importCaver3Results(Structure structure, File resultsDir) {
        TunnelController tc = Lookup.getDefault().lookup(TunnelController.class);
        
        ProgressHandle ph = ProgressHandleFactory.createHandle("Loading CAVER 3 results...");

        // computation task is created
        FutureTask<TunnelResult> ft = new FutureTask<>(() -> {
            ph.start();
            
            structureController.lockStructureWrite(structure);
            try {
                // create a binding site
                SiteController sc = Lookup.getDefault().lookup(SiteController.class);
                Site site = new Site(structure, SiteSource.CUSTOM);
                
                // create a tunnel result
                TunnelResult tr = new TunnelResult(tc.generateTunnelResultId(), site, new HashSet<>());
                tr.setComputationDirectory(resultsDir);
                
                // reload tunnels using CAVER 3
                Caver3 c3 = new Caver3();
                //c3.reload(structure.getStructure(), selectedDir, result);
                c3.reload(structure, resultsDir, tr, 1, structure.getSnapshotCount() + 1); // BufferedAtomPositions.BUFFER_SIZE);
                
                File config = new File(resultsDir, "config.txt");
                if (config.exists()) {
                    tr.setCaver3ConfigData(Caver3.getFileContent(config));
                } else {
                    File externalConfig = tr.getExternalConfigFile();
                    if (externalConfig != null && externalConfig.exists()) { // externalConfig might be null when not provided
                        tr.setCaver3ConfigData(Caver3.getFileContent(externalConfig));
                    }
                }
                
                return tr;
            } finally {
                structureController.unlockStructureWrite(structure);
            }
        });

        // on finish task
        task = rp.create(ft);
        task.addTaskListener((Task t) -> {
            WindowManager.getDefault().invokeWhenUIReady(() -> {
                // get imported tunnel result
                TunnelResult tr;
                try {
                    tr = ft.get();
                } catch (InterruptedException ex) {
                    return; // task is already finished, makes compiler happy
                } catch (ExecutionException ex) {
                    // handle possible failure
                    Throwable c = ex.getCause();
                    if (c instanceof IOException) {
                        Dialogs.fileManagementError();
                    } else if (c instanceof OutOfMemoryError) {
                        Dialogs.outOfMemoryError();
                    } else if (c instanceof ClassNotFoundException) {
                        TunnelDialogsHelper.noTunnelsFound();
                    } else if (c instanceof CalculationException) {
                        TunnelDialogsHelper.channelComputationFailed((CalculationException) c);
                    } else if (c instanceof StartingPointOutsideStructureException) {
                        TunnelDialogsHelper.startingPointOutsideTheStructure();
                    } else if (c instanceof Exception) {
                        if (c instanceof RuntimeException && c.getMessage() != null && c.getMessage().startsWith("java.lang.ClassNotFoundException")) {
                            TunnelDialogsHelper.noTunnelsFound();
                        } else {
                            Dialogs.genericException((Exception) c);
                        }
                    }
                    return;
                }
                
                if (tr.getTunnelCount() == 0) {
                    TunnelDialogsHelper.noTunnelsFound();
                    StatusDisplayer.getDefault().setStatusText("No results loaded.");
                } else {
                    tc.addTunnelResult(structure, tr, null);
                    StatusDisplayer.getDefault().setStatusText("Loading of results finished successfully.");
                }
                
                StatisticsTopComponent stc = (StatisticsTopComponent)
                        WindowManager.getDefault().findTopComponent(StatisticsTopComponent.ID);
                if (stc != null) {
                    if (!stc.isOpened()) {
                        stc.open();
                    }
                    stc.requestActive();
                }
            });
            
            ph.finish();
        });

        // start task
        task.schedule(0);
    }

    public static void stop() {
        if (rp != null && !rp.isTerminated() && !rp.isShutdown()) {
            rp.stop();
            System.gc();
        }
    }

    /**
     * Creates a structure from the given selection.
     * 
     * @param selection
     */
    public static void createStructureFromSelection(GlobalSelection selection) {
        ProgressHandle ph = ProgressHandleFactory.createHandle("Creating a structure...");

        // computation task is created
        task = rp.create(() -> {
            ph.start();
            
            // get only those structures that are part of selection
            Set<Structure> structures = selection.getStructureSelections().entrySet().stream()
                    .filter(e -> !e.getValue().isEmpty())
                    .map(e -> e.getKey())
                    .collect(Collectors.toSet());
            
            // export selection to PDB format
            Vector3f centeringTranslation;
            Matrix4f rotation;
            Vector3f translation;
            String pdb;
            for (Structure s : structures) {
                structureController.lockStructureRead(s);
            }
            try {
                // obtain raw data from selection - the same as if a structure is
                // stored somewhere on the hard-drive but now we store into the memory
                List<Atom> atoms = new ArrayList<>(selection.getAtoms());
                
                if (structures.size() == 1) {
                    // get structure transformations
                    Structure s = structures.iterator().next();
                    RenderableStructure rs = renderManager.getRenderableStructure(s);
                    centeringTranslation = rs.getCenteringTranslation();
                    rotation = rs.getRotation();
                    translation = rs.getTranslation();
                    // export atoms to PDB string
                    pdb = new PDBStructureExporter().exportData(atoms, s.getCurrentKeyFrameSafe(), true);
                } else {
                    // two or more structures, transform positions to scene space
                    List<Point3f> positions = SceneUtils.scenePositions(atoms);
                    // compute translation
                    Box3f bb = SceneUtils.sceneBoundingBox(atoms, positions);
                    centeringTranslation = null;
                    rotation = null;
                    translation = new Vector3f(bb.getCenter());
                    // export atoms to PDB string
                    pdb = PDBStructureExporter.toString(atoms, positions, true);
                }
            } finally {
                for (Structure s : structures) {
                    structureController.unlockStructureRead(s);
                }
            }
            
            // loads structure from raw data
            try (PDBReader r = new PDBReader(new StringReader(pdb))) {
                List<Structure> created = r.readStructures();
                if (created.isEmpty()) {
                    return;
                }
                
                Structure s = created.get(0);
                s.setPDBId(selection.toString() + "_structure");
                s.setName(selection.toString() + "_structure");
                // because of the saving into the workspace
                s.setInternallyModified(true);
                
                MutableBoolean oldCenter = new MutableBoolean();
                
                // add structure to GUI
                CompletableTask
                    .runAsync(() -> {
                        oldCenter.setValue(RenderingOptionsPanelController.getCenterWhenLoaded());
                        RenderingOptionsPanelController.setCenterWhenLoaded(false);
                    }, EventQueue::invokeLater)
                    .thenCompose(v -> structureController.addStructure(s))
                    .thenRunAsync(() -> {
                        // center structure when added
                        RenderingOptionsPanelController.setCenterWhenLoaded(oldCenter.booleanValue());

                        // transform created structure using original transformation
                        RenderableStructure rs = renderManager.getRenderableStructure(s);
                        if (structures.size() == 1) {
                            // -CT_created - (-CT_orig)
                            Vector3f diffCT = new Vector3f(rs.getCenteringTranslation());
                            diffCT.negate();
                            diffCT.add(centeringTranslation);

                            // transform CT_diff to rotated structure space
                            // FIXME rotation matrix is stored transposed in Transformable
                            Matrix4f invRotation = new Matrix4f(rotation);
                            invRotation.transpose();
                            invRotation.transform(diffCT);

                            diffCT.add(translation); // combine with previous translation
                            rs.setRotation(rotation);
                            rs.setTranslation(diffCT);
                        } else {
                            rs.setTranslation(translation);
                        }

                        // center structure
                        CenteringUtils.center(s);
                    }, EventQueue::invokeLater);
            } catch (IOException ex) {
                log.error("Creation of structure from selection failed", ex);
            } catch (InterruptedException ex) {
                // never happens
            }
            
            ph.finish();
        });

        // start task
        task.schedule(0);
    }

    /**
     * Cancels currently processed task.
     *
     * @return
     */
//    private static boolean cancelTask() {
//        if (task == null) {
//            return false;
//        }
//        return task.cancel();
//    }
    
    /**
     * Performs channel computation on a single structure frame. Only for
     * testing purposes! Async variant should be used!
     * TODO remove, used in PoreDetectionTopComponent
     *
     * @param params
     * @param openStatistics
     * 
     * @return
     * 
     * @deprecated DEBUG only
     */
    @Deprecated
    public static TunnelResult computeStaticTunnelsSync(Caver3Params params, boolean openStatistics) {
        TunnelController tunnelController = Lookup.getDefault().lookup(TunnelController.class);
        // structure for channel computation
        Structure structure = siteController.getCurrentSite().getStructure();

        TunnelResult computedTunnels = new TunnelResult(tunnelController.generateTunnelResultId(),
                siteController.getCurrentSite(), tunnelController.getIncludedResidueTypes());
        
        // message for progress handle is determined
        String message = "Computing tunnels";
        message += " for " + structure + "...";
        // progress handle for task is created

        ProgressHandle ph = ProgressHandleFactory.createHandle(message); //, new Cancellable() {

        // computation task is created
        ph.start();
        try {
            TunnelResult tmpResult = tunnelController.computeTunnels(structure, computedTunnels.getId(), params).getTunnelResult();

            if (tmpResult.getTunnelCount() == 0) {
                NotifyDescriptor d = new NotifyDescriptor.Message("No tunnel was found! Try different settings.", NotifyDescriptor.INFORMATION_MESSAGE);
                DialogDisplayer.getDefault().notify(d);
            } else {
                computedTunnels.addTunnels(tmpResult.getTunnels());
                computedTunnels.setFilenames(tmpResult.getFilenames());
                computedTunnels.setCaver3ConfigData(tmpResult.getCaver3SettingsData());
                computedTunnels.setComputationDirectory(tmpResult.getComputationDirectory());
            }
        } catch (IOException ex) {
            Dialogs.fileManagementError();
        } catch (OutOfMemoryError ex) {
            Dialogs.outOfMemoryError();
        } catch (CalculationException ex) {
            TunnelDialogsHelper.channelComputationFailed(ex);
        } catch (StartingPointOutsideStructureException ex) {
            TunnelDialogsHelper.startingPointOutsideTheStructure();
        } catch (Exception ex) {
            Dialogs.genericException(ex);
        }

        EventQueue.invokeLater(() -> {
            if (computedTunnels.getTunnelCount() > 0) {
                tunnelController.addTunnelResult(structure, computedTunnels, params);
            }
            
            TunnelTopComponent ctc = (TunnelTopComponent) WindowManager.getDefault().findTopComponent("TunnelTopComponent");
            
            if (!structureController.getActiveStructures().isEmpty()) {
                ctc.setGUIEnabled(true);
            }
        });

        WindowManager.getDefault().invokeWhenUIReady(() -> {
            if (openStatistics) {
                StatisticsTopComponent statistics = (StatisticsTopComponent)
                        WindowManager.getDefault().findTopComponent("ComputationStatisticsTopComponent");
                if (statistics != null) {
                    if (!statistics.isOpened()) {
                        statistics.open();
                    }
                    statistics.requestActive();
                    // addStatisticsPanel is called by handler after the tunnel result is added
                }
            }
            
            // Disables structure removing when a computation is being performed.
            StructureTopComponent stp = (StructureTopComponent)
                    WindowManager.getDefault().findTopComponent(StructureTopComponent.UNIQUE_ID);
            if (stp != null) {
                stp.getStructurePanel(structure).setCloseEnabled(true);
            }
        });

        ph.finish();
        StatusDisplayer.getDefault().setStatusText("Tunnel computation for structure " + structure + " finished successfully.");

        return computedTunnels;
    }

    /**
     * Exports structure surface as a mesh to PLY file format.
     * 
     * @param structure 
     */
    public static void exportStructureSurfaceToPLY(final Structure structure) {
        exportStructureSurface(structure,
                (TransparentLevelSetSurfaceStrategy.ColoredMesh cm) -> {
                    return new PLYStructureExporter(cm.getMesh(), cm.getColors());
                },
                "Exporting to PLY...");
    }

    /**
     * Exports structure surface as a mesh to OBJ file format.
     * 
     * @param structure 
     */
    public static void exportStructureSurfaceToOBJ(final Structure structure) {
        exportStructureSurface(structure,
                (TransparentLevelSetSurfaceStrategy.ColoredMesh cm) -> {
                    return new OBJStructureExporter(cm.getMesh());
                },
                "Exporting to OBJ...");
    }

    /**
     * Exports structure surface as a mesh to STL file format.
     * 
     * @param structure
     * @param scale 
     */
    public static void exportStructureSurfaceToSTL(final Structure structure, final Vector3f scale) {
        exportStructureSurface(structure,
                (TransparentLevelSetSurfaceStrategy.ColoredMesh cm) -> {
                    return new STLStructureExporter(cm.getMesh(), scale);
                },
                "Exporting to STL...");
    }
    
    private static void exportStructureSurface(final Structure structure,
            final ExporterFactory ef, String progressMessage) {
        final ProgressHandle ph = ProgressHandleFactory.createHandle(progressMessage);
        
        // computation task is created
        FutureTask<Void> ft = new FutureTask<>(() -> {
            ph.start();
            
            structureController.lockStructureRead(structure);
            try {
                RenderManager rm = Lookup.getDefault().lookup(RenderManager.class);
                TransparentLevelSetSurfaceStrategy strategy = (TransparentLevelSetSurfaceStrategy)
                        rm.getStructureRenderingStrategy(StructureRenderingType.STRUCTURE_SURFACE);
                if (strategy == null) {
                    throw new NullPointerException("strategy");
                }
                
                TransparentLevelSetSurfaceStrategy.ColoredMesh mesh = strategy.getMesh(structure);
                if (mesh == null) {
                    throw new IllegalStateException("mesh");
                }
                
                ExportManager.export(ef.newExporter(mesh), structure);
                return null;
            } finally {
                structureController.unlockStructureRead(structure);
            }
        });

        // on finish task
        task = rp.create(ft);
        task.addTaskListener((Task t) -> {
            ph.finish();
            WindowManager.getDefault().invokeWhenUIReady(() -> {
                // report possible failure
                try {
                    ft.get();
                } catch (InterruptedException ex) {
                    // task is already finished
                } catch (ExecutionException ex) {
                    Throwable c = ex.getCause();
                    if (c instanceof StructureExportException) {
                        log.error("Structure export failed", c);
                    } else if (c instanceof IllegalStateException) {
                        JOptionPane.showMessageDialog(null,
                                "Please first compute and set the surface of the molecule you want to export.");
                    } else if (c instanceof NullPointerException) {
                        JOptionPane.showMessageDialog(null,
                                "Unexpected error during export.", "Export", JOptionPane.ERROR_MESSAGE);
                    } else {
                        log.error(c);
                    }
                }
            });
        });

        // start task
        task.schedule(0);
    }
    
    @FunctionalInterface
    private static interface ExporterFactory {
        
        AbstractStructureFileExporter newExporter(TransparentLevelSetSurfaceStrategy.ColoredMesh mesh);
        
    }
    
    /**
     * Exports tunnel surface defined using tunnel spheres as mesh to STL file
     * format.
     * 
     * @param file
     * @param structure
     * @param spheres
     * @param scale 
     */
    public static void exportTunnelSurfaceToSTL(File file, Structure structure, List<Vector4f> spheres, Vector3f scale) {
        ProgressHandle ph = ProgressHandleFactory.createHandle("Exporting to STL...");

        // computation task is created
        task = rp.create(() -> {
            ph.start();
            try {
                // compute surface mesh for spheres
                LevelSetSurface surface = new LevelSetSurface(150, 0.9f, spheres, LevelSetSurfaceMode.STRUCTURE);
                MarchingCubes mc = new MarchingCubes(surface.getResult(), 3);
                Mesh mesh = mc.generateMesh(surface.getCellSize(), surface.getMinXYZ());
                
                // export mesh
                structureController.lockStructureRead(structure);
                try {
                    STLStructureExporter exporter = new STLStructureExporter(mesh, scale);
                    exporter.exportStructure(structure, file);
                } finally {
                    structureController.unlockStructureRead(structure);
                }
            } catch (StructureExportException ex) {
                log.error("Structure export failed", ex);
            } finally {
                ph.finish();
            }
        });

        // start task
        task.schedule(0);
    }
    
    /**
     * Loads Dunbrack Backbone Dependent library using a worker thread.
     * 
     * @param l listener or {@code null}
     */
    public static void loadDunbrackBackboneDependentLibrary(Listener l) {
        ProgressHandle ph = ProgressHandleFactory.createHandle("Loading Backbone Dependent - Dunbrack (2010) rotamer library...");

        // computation task is created
        task = rp.create(() -> {
            ph.start();
            
            MutationController mc = Lookup.getDefault().lookup(MutationController.class);
            mc.loadDunbrackBackboneDependentLibrary();
            
            WindowManager.getDefault().invokeWhenUIReady(() -> {
                ph.finish();
                if (l != null) {
                    l.functionFinished();
                }
            });
        });
        
        // start task
        task.schedule(0);
    }
    
    public static void updateStructureSymmetry(Structure structure, boolean symmetry, Listener l) {
        String message;
        if (symmetry) {
            message = "Computing symmetry for structure ...";
        } else {
            message = "Removing symmetry for structure ...";
        }

        ProgressHandle ph = ProgressHandleFactory.createHandle(message);
        Set<StructureElement> modifiedElements = new HashSet<>();

        Runnable r = () -> {
            ph.start();
            structureController.lockStructureWrite(structure);
            try {
                SymmetryController sc = Lookup.getDefault().lookup(SymmetryController.class);
                modifiedElements.addAll(sc.toggleAllStructureSymmetry(structure, symmetry));
            } finally {
                structureController.unlockStructureWrite(structure);
            }
        };

        task = rp.create(r);
        task.addTaskListener((Task t) -> {
            ph.finish();
            
            WindowManager.getDefault().invokeWhenUIReady(() -> {
                // fire elements added or removed if some
                if (symmetry) {
                    structureController.updateStructureAddedElements(structure, new ArrayList<>(modifiedElements));
                } else {
                    structureController.updateStructureRemovedElements(structure, new ArrayList<>(modifiedElements));
                }
                if (l != null) {
                    l.functionFinished();
                }
            });
        });

        task.schedule(0);
    }
    
    /**
     * Listener which is notified when a task is finished.
     */
    public static interface Listener extends EventListener {
        
        void functionFinished();
        
    }
    
}
