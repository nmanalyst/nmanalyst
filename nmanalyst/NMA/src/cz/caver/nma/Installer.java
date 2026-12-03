package cz.caver.nma;

import cz.caver.nma.renderer.NMAVectorfieldStrategy;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.tunnel.color.TunnelColorController;
import cz.caver.controller.selection.color.SelectionColorController;
import cz.caver.nma.renderer.AlignmentArrowCartoonStrategy;
import cz.caver.nma.renderer.CorrelationStrategy;
import cz.caver.nma.renderer.NMAArrowVectorfieldStrategy;
import cz.caver.renderer.RenderManager;
import org.openide.modules.ModuleInstall;
import org.openide.util.Lookup;
import cz.caver.nma.renderer.NMARenderingType;
import cz.caver.nma.renderer.TunnelNMAColoringStrategy;
import cz.caver.nma.renderer.VoronoiVerticesStrategy;
import cz.caver.nma.renderer.WaterArrowsCartoonStrategy;
import cz.caver.nma.renderer.WaterArrowsRenderingType;

public class Installer extends ModuleInstall {

    /**
     * Strong reference to the NMA java.util.logging logger. Without it the JVM
     * may garbage-collect the (otherwise unreferenced) logger and reset the
     * level configured in {@link #restored()}.
     */
    private static java.util.logging.Logger nmaJulLogger;

    @Override
    public void restored() {
        // NMAnalyst runs only on Java 8: on another Java one message says so and the application stops
        if (!JavaCheck.check()) {
            return;
        }
        // the default locale pinned to en_US first: the numbers the case study's scripts read (the log markers, the
        // charts' debug files) and the correlation spinners' text keep their '.'. Until now only CAVER Analyst's
        // SettingsController set it, as a side effect of its first lookup (B2c-2)
        pinLocale();
        // the build that made the application, in the session log (T24)
        BuildInfo.log();
        RenderManager rm = Lookup.getDefault().lookup(RenderManager.class);
        rm.registerRenderingStrategy(NMARenderingType.NMA_VECTORFIELD, new NMAVectorfieldStrategy(5, 20, true));
        rm.registerRenderingStrategy(NMARenderingType.NMA_ARROW_VECTORFIELD, new NMAArrowVectorfieldStrategy());
        rm.registerRenderingStrategy(NMARenderingType.NMA_CORRELATION, new CorrelationStrategy(3, 25));
        //rm.registerRenderingStrategy(StructureRenderingType.STRUCTURE_VORONOI, new AlignmentVectorDebugStrategy(3, 15));
        rm.registerRenderingStrategy(NMARenderingType.NMA_VORONOI_VERTICES, new VoronoiVerticesStrategy(5, 20));
        rm.registerRenderingStrategy(WaterArrowsRenderingType.WATER_ARROW_3D, new WaterArrowsCartoonStrategy(10));
        /*rm.registerRenderingStrategy(
                NMARenderingType.ALIGNMENT_DEBUG,
                new AlignmentArrowCartoonStrategy(10)
        );*/

        StructureColorController structureColorController = Lookup.getDefault().lookup(StructureColorController.class);
        structureColorController.registerColoringStrategy(new NormalModeColoringStrategy(structureColorController, structureColorController.RESIDUE_COLORING_TYPE, false));

        SelectionColorController selectionColorController = Lookup.getDefault().lookup(SelectionColorController.class);
        selectionColorController.registerColoringStrategy(new SelectionNMAColoringStrategy(structureColorController, selectionColorController.RESIDUE_COLORING_TYPE, false));

        TunnelColorController tunnelColorController = Lookup.getDefault().lookup(TunnelColorController.class);
        tunnelColorController.registerColoringStrategy(new TunnelNMAColoringStrategy(tunnelColorController, tunnelColorController.GEOMETRIC_COLORING_TYPE, false));

        // --- NMA production logging switch -----------------------------------
        // Single master switch lives in log.properties (log.cz.caver.nma), which
        // natively gates the custom com.caversoft.log.Log path. Mirror that same
        // value onto java.util.logging so JUL-based NMA classes obey the one
        // switch too (OFF silences the whole cz.caver.nma logger subtree).
        com.caversoft.log.LogController lc = Lookup.getDefault().lookup(com.caversoft.log.LogController.class);
        if (lc != null && "OFF".equals(lc.getLogProperties().getProperty("log.cz.caver.nma"))) {
            nmaJulLogger = java.util.logging.Logger.getLogger("cz.caver.nma");
            nmaJulLogger.setLevel(java.util.logging.Level.OFF);
        }
    }

    /**
     * The application is closing: every NMA computation still running stops at its next safe point. Never vetoes
     * the close.
     */
    /** The default locale, in every category, set to en_US. */
    static void pinLocale() {
        java.util.Locale.setDefault(java.util.Locale.US);
    }

    @Override
    public boolean closing() {
        NMAController nma = Lookup.getDefault().lookup(NMAController.class);
        if (nma != null) {
            nma.stopAllComputations("application closing");
        }
        return true;
    }

}
