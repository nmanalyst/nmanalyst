package cz.caver.gui.command;

import com.caversoft.console.command.AbstractCommand;
import com.caversoft.console.command.CommandHelper;
import com.caversoft.console.command.Syntax.RE;
import com.caversoft.structure.Structure;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.model.TunnelResult;
import cz.caver.controller.algorithm.pore.PoreComputation;
import cz.caver.controller.algorithm.pore.PoreComputationParams;
import cz.caver.controller.selection.SelectionHelper;
import cz.caver.gui.pores.PoreService;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingRefresher;
import cz.caver.renderer.renderable.RenderableStructure;
import java.util.HashSet;
import java.util.Set;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class PoreCommand extends AbstractCommand {

    private final RenderManager renderManager;

    public PoreCommand() {
        command = "pore";
        description = "Computes pore in the structure.";
        syntax.parameter(true, RE.STRUCTURE_IDENTIFIER).build()
                .parameter(true, RE.STRUCTURE_IDENTIFIER).parameter(true, "start", RE.POINT_3D)
                    .parameter(true, "end", RE.POINT_3D).build();
        // examples
        addExample("pore 2por", "computes pore in structure 2por, axis is determined automatically");
        addExample("pore 2por [-17.2, 8.3, 0.0] [-17.2, 8.3, 40.0]", "computes pore in structure 2por, axis is defined using specified start and end points");
        
        renderManager = Lookup.getDefault().lookup(RenderManager.class);
    }

    @Override
    public String getDescripiton() {
        return "computes pore in the structure";
    }

    @Override
    public void execute() {
        String[] params = CommandHelper.splitInputLine(parameters);

        String structIdef = params[0];

        // select all relevant structures
        Set<Structure> structures = SelectionHelper.selectStructures(structIdef);

        if (structures.isEmpty()) {
            setError(CommandHelper.ERROR_NO_STRUCTURE);
            return;
        }

        for (Structure structure : structures) {
            PoreService poreService = Lookup.getDefault().lookup(PoreService.class);

            try {
                poreService.computeSSLimits(structure, true);
            } catch (Exception ex) {
                log.error("pore computation failed", ex);
                setError("pore computation failed, see application log for more info");
                return;
            }

            Vector3f start;
            Vector3f end;
            if (params.length == 3) {
                start = CommandHelper.parsePoint(params[1]);
                end = CommandHelper.parsePoint(params[2]);
            } else {
                start = poreService.averageVertexPosition(poreService.getSsStartPoints());
                end = poreService.averageVertexPosition(poreService.getSsEndPoints());
            }

            RenderableStructure rs = renderManager.getRenderableStructure(structure);

            PoreComputationParams compParams = new PoreComputationParams();
            compParams.setSampling(0.5f);
            compParams.setTranslation(rs.getTranslation());
            compParams.testGenerateAtomsSets(false);
            compParams.setIncludedResiduesTypes(new HashSet<String>());
            compParams.getIncludedResiduesTypes().add("AA");

            // computes the pore
            TunnelResult tr = new PoreComputation().computePore(structure, start, end, compParams);

            TunnelController tunnelController = Lookup.getDefault().lookup(TunnelController.class);
            tunnelController.addTunnelResult(structure, tr, null);
        }

        RenderingRefresher.requestRefresh();
    }

}
