package cz.caver.renderer.command;

import com.caversoft.color.Color;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.strategy.ColoringStrategy;
import com.caversoft.console.command.AbstractCommand;
import com.caversoft.console.command.CommandHelper;
import com.caversoft.console.command.Syntax.RE;
import com.caversoft.structure.Structure;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import com.caversoft.tunnel.color.TunnelColorController;
import com.caversoft.tunnel.color.strategy.TunnelSimpleUniformColoringStrategy;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionController;
import cz.caver.controller.selection.SelectionHelper;
import cz.caver.controller.selection.color.SelectionColorController;
import cz.caver.controller.selection.color.SelectionUniformColoringStrategy;
import cz.caver.renderer.RenderingRefresher;
import java.util.HashSet;
import java.util.Set;
import org.openide.util.Lookup;

/**
 * TODO JavaDoc
 * 
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class ColorCommand extends AbstractCommand {

    private StructureColorController structureColorController = Lookup.getDefault().lookup(StructureColorController.class);

    public ColorCommand() {
        command = "color";
        description = "Colors specified elements of the structure(s).";
        syntax.choose(true, RE.STRUCTURE_IDENTIFIER, RE.ALL).choose(true, RE.ATOM, RE.RESIDUE, RE.CHAIN)
                    .multiple(true, true, RE.IDENTIFIER_OR_INTERVAL_OR_ALL).choose(true, RE.RESET, RE.COLOR).build()
                .parameter(true, RE.SELECTION).parameter(true, RE.SELECTION_IDENTIFIER).parameter(true, RE.COLOR).build()
                .parameter(true, RE.TUNNEL).parameter(true, RE.STRUCTURE_IDENTIFIER).parameter(true, RE.TUNNEL_SET_IDENTIFIER)
                    .parameter(false, RE.TUNNEL_IDENTIFIER).parameter(true, RE.COLOR).build();
        // examples
        addExample("color 1cqw atom 100-200 [0, 255, 0]", "colors atoms 100-200 in structure 1cqw using green");
        addExample("color 1cqw atom 100-200 reset", "resets coloring of atoms 100-200 in structure 1cqw");
        addExample("color selection Selection1 #ff0000", "colors selection Selection1 using red");
        addExample("color tunnel 1cqw SET#1 tun_cl_001_1 #ffff00", "colors tunnel tun_cl_001_1 in result set SET#1 in structure 1cqw using yellow");
    }

    @Override
    public String getDescripiton() {
        return "colors specified elements of a structure";
    }

    @Override
    protected boolean hasValidParameters() {
        String[] params = CommandHelper.splitInputLine(parameters);

        // validate color format
        String last = params[params.length - 1];
        if (!last.equals(CommandHelper.RESET)) {
            try {
                new Color(last);
            } catch (IllegalArgumentException ex) {
                setError(CommandHelper.ERROR_WRONG_COLOR_FORMAT);
                return false;
            }
        }
        
        return true;
    }

    @Override
    public void execute() {
        StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
        SelectionController selectionController = Lookup.getDefault().lookup(SelectionController.class);
        SelectionColorController selectionColorController = Lookup.getDefault().lookup(SelectionColorController.class);
        TunnelController tunnelController = Lookup.getDefault().lookup(TunnelController.class);
        TunnelColorController tunnelColorController = Lookup.getDefault().lookup(TunnelColorController.class);

        String[] params = CommandHelper.splitInputLine(parameters);
        switch (params[0]) {
            case CommandHelper.SELECTION:
                GlobalSelection selection = selectionController.getSelection(params[1]);
                if (selection == null) {
                    error = CommandHelper.ERROR_NO_SELECTION;
                } else {
                    Color color = new Color(params[params.length - 1]);
                    ColoringStrategy uniform = selectionColorController.getColoringStrategy(
                            SelectionColorController.getDefault().UNIFORM_COLORING_TYPE,
                            SelectionUniformColoringStrategy.NAME);
                    selectionColorController.setColoringStrategy(uniform, selection);
                    selectionColorController.setColor(selection, SelectionColorController.getDefault().UNIFORM_COLORING_TYPE, selection.getId(), color);
                }
                selectionColorController.fireColoringChanged();
                break;
            case CommandHelper.TUNNEL:
                Structure structure = structureController.getStructure(params[1]);
                if (structure == null) {
                    error = CommandHelper.ERROR_NO_STRUCTURE;
                    return;
                } else {
                    boolean colorSth = false;
                    Color color = new Color(params[params.length - 1]);
                    for (TunnelResult result : tunnelController.getTunnelResultsByName(structure, params[2])) {
                        ColoringStrategy uniform = tunnelColorController.getColoringStrategy(
                                TunnelColorController.getDefault().UNIFORM_COLORING_TYPE,
                                TunnelSimpleUniformColoringStrategy.NAME);
                        if (params.length < 5) {
                            // color the whole set
                            for (Tunnel tunnel : result.getTunnels()) {
                                colorSth = true;
                                tunnelColorController.setColoringStrategy(uniform, tunnel);
                                tunnelColorController.setColor(tunnel, TunnelColorController.getDefault().UNIFORM_COLORING_TYPE, tunnel.getId(), color);
                            }
                        } else {
                            // color single tunnel
                            Tunnel tunnel = result.getTunnelByName(params[3]);
                            if (tunnel != null) {
                                colorSth = true;
                                tunnelColorController.setColoringStrategy(uniform, tunnel);
                                tunnelColorController.setColor(tunnel, TunnelColorController.getDefault().UNIFORM_COLORING_TYPE, tunnel.getId(), color);
                            }
                        }
                    }
                    if (!colorSth) {
                        error = CommandHelper.ERROR_NO_TUNNEL;
                        return;
                    }
                }
                tunnelColorController.fireColoringChanged();
                break;
            default:
                // get all relevant structures
                Set<Structure> structures = SelectionHelper.selectStructures(params[0]);

                // determine element identifiers
                String[] identifiers;
                if (params[1].equals(CommandHelper.ALL)) {
                    identifiers = new String[] { CommandHelper.ALL };
                } else {
                    identifiers = CommandHelper.splitList(params[2]);
                }

                // define color
                Color color = null;
                if (!params[params.length - 1].equals(CommandHelper.RESET)) {
                    color = new Color(params[params.length - 1]);
                }

                // apply coloring
                for (Structure struct : structures) {
                    switch (params[1]) {
                        case CommandHelper.ATOM:
                            colorAtoms(struct, identifiers, color);
                            break;
                        case CommandHelper.RESIDUE:
                            colorResidues(struct, identifiers, color);
                            break;
                        case CommandHelper.CHAIN:
                            colorChains(struct, identifiers, color);
                            break;
                        case CommandHelper.ALL:
                            colorAll(struct, color);
                            break;
                    }
                }
                structureColorController.fireColoringChanged();
                break;
        }
        
        RenderingRefresher.requestRefresh();
    }

    private void colorAtoms(Structure structure, String[] identifiers, Color color) {
        Set<Atom> selectedAtoms = new HashSet<>();
        for (String idef : identifiers) {
            if (idef.equals(CommandHelper.ALL)) {
                selectedAtoms.addAll(structure.getAtoms());
            } else {
                selectedAtoms.addAll(structure.findAtoms(idef));
            }
        }
        for (ColorProfile colorProfile : structureColorController.getColorProfiles(structure)) {
            colorAtoms(selectedAtoms, color, colorProfile);
        }
    }

    private void colorAtoms(Set<Atom> atoms, Color color, ColorProfile colorProfile) {
        for (Atom atom : atoms) {
            colorProfile.setColor(StructureColorController.getDefault().CUSTOM_COLORING_TYPE, atom.getId(), color);
        }
    }

    private void colorResidues(Structure structure, String[] identifiers, Color color) {
        Set<Residue> selectedResidues = new HashSet<>();

        for (String idef : identifiers) {
            if (idef.equals(CommandHelper.ALL)) {
                selectedResidues.addAll(structure.getResidues());
            } else {
                selectedResidues.addAll(structure.findResidues(idef));
            }
        }
        for (ColorProfile colorProfile : structureColorController.getColorProfiles(structure)) {
            colorResidues(selectedResidues, color, colorProfile);
        }
    }

    private void colorResidues(Set<Residue> residues, Color color, ColorProfile colorProfile) {
        for (Residue residue : residues) {
            colorAtoms(new HashSet<>(residue.getAtoms()), color, colorProfile);
        }
    }

    private void colorChains(Structure structure, String[] identifiers, Color color) {
        for (ColorProfile colorProfile : structureColorController.getColorProfiles(structure)) {
            for (String idef : identifiers) {
                Chain chain = structure.getChain(idef);
                if (chain != null) {
                    colorAtoms(new HashSet<>(chain.getAtoms()), color, colorProfile);
                }
            }
        }
    }

    private void colorAll(Structure structure, Color color) {
        for (ColorProfile colorProfile : structureColorController.getColorProfiles(structure)) {
            colorAtoms(new HashSet<>(structure.getAtoms()), color, colorProfile);
        }
    }
    
}
