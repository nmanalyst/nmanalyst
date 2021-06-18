package com.caversoft.tunnel.command;

import com.caversoft.console.Console;
import com.caversoft.console.command.AbstractCommand;
import com.caversoft.console.command.CommandHelper;
import com.caversoft.tunnel.io.TunnelImporter;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.sites.Site;
import com.caversoft.sites.SiteSource;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.tunnel.controller.TunnelController;
import java.io.File;
import java.util.HashSet;
import java.util.List;
import org.openide.util.Lookup;

/**
 * Command for loading tunnels files.
 * <p>
 * TODO unused, fix or remove
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class ImportTunnelsCommand extends AbstractCommand {

    /**
     * Command name.
     */
    private final String CMD = "import_tunnels";
    /**
     * Error returned when PDB file was not found.
     */
    private final String ERR_NOT_FOUND = "No such file, or file not readable";
    private final String EXAMPLE = "Usage: " + CMD + " <structure_name> \"<path>\" \"<path>\" \"<path>\" ...";

    public ImportTunnelsCommand() {
        super.setCommandName(CMD);
    }

    @Override
    public boolean isValid() {
        error = "";
        String[] tokens = CommandHelper.splitInputLine(this.parameters);
        if (tokens.length < 2) {
            error = " Invalid command format\n " + EXAMPLE;
            return false;
        }
        String structureName = tokens[0];

        if (structureName.startsWith("\"") || parameters.trim().isEmpty()) {
            error = " Invalid command format\n " + EXAMPLE;
            return false;
        }

        // check for structure
        StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
        Structure structure = structureController.getStructure(structureName);

        if (structure == null) {
            StringBuilder builder = new StringBuilder();
            builder.append(" Structure with with name '").append(structureName).append("' does not exist. \n You can use only one of the following: ");
            for (Structure struct : structureController.getStructures()) {
                builder.append(struct.getName()).append(", ");
            }

            String result = builder.toString();
            error = result.substring(0, result.length() - 2);
            return false;
        }

        for (int i = 1; i < tokens.length; i++) {
            // get rid of last '"'
            String path = tokens[i];

            // check emptynes
            if (path.isEmpty()) {
                error = ERR_NOT_FOUND + ": no file specified";
                return false;
            }

            // check whether each path in parameters is a valid path
            File file = createFile(path);
            if (!file.exists()) {
                if (!error.isEmpty()) {
                    error = error + "\n";
                }
                error += ERR_NOT_FOUND + ": " + file;
            }
        }
        return true;
    }

    @Override
    public String getDescripiton() {
        return "imports tunnel from file(s)";
    }

    @Override
    public String getHelp() {
        return " Imports existing tunnel file(s) specified by parameters\n"
                + " Each path must be enclosed in quotation marks.\n "
                + EXAMPLE;
    }

    @Override
    public void execute() {
        String[] tokens = CommandHelper.splitInputLine(this.parameters);
        String structureName = tokens[0];

        StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
        Structure structure = structureController.getStructure(structureName);

        TunnelController tunnelController = Lookup.getDefault().lookup(TunnelController.class);
        Site site = new Site(structure, SiteSource.CUSTOM);
        TunnelResult result = new TunnelResult(tunnelController.generateTunnelResultId(), site, new HashSet<String>());

        for (int i = 1; i < tokens.length; i++) {
            // get rid of last '"'
            String path = tokens[i];

            File file = createFile(path);

            try {
                List<Tunnel> tunnels = TunnelImporter.importTunnel(file, structure);
                for (Tunnel tunnel : tunnels) {
                    result.addTunnel(tunnel);
                }
                tunnelController.addTunnelResult(structure, result, null);
            } catch (NullPointerException exc) {
                output = " Unexpected error: " + exc.toString();
            } catch (Exception exc) {
                output = " The tunnels was not loaded: " + exc.getMessage();
            }
        }
        output = " Tunnels imported.";
    }

    /**
     * Creates {@code File} object for given path. If path is relative, then it
     * is relative according to consoles working directory.
     *
     * @param path path to file
     * @return {@code File} object for given path
     */
    private File createFile(String path) {
        Console console = Lookup.getDefault().lookup(Console.class);
        return new File((path.startsWith("/") || path.matches("^.:.*$")) ? path : console.getWorkingDir() + "/" + path);
    }

}
