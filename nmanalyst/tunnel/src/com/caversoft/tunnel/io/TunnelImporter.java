package com.caversoft.tunnel.io;

import com.caversoft.structure.Structure;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.caverapi.caver2.importexport.PDBImporter;
import com.caversoft.caverapi.caver2.importexport.PyMolImporter;
import com.caversoft.caverapi.caver2.importexport.TXTImporter;
import com.caversoft.core.utilities.CodeUtils;
import com.caversoft.tunnel.controller.TunnelController;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.netbeans.api.annotations.common.NonNull;
import org.openide.util.Lookup;

/**
 * Loader for importing tunnels from files.
 *
 * @author <a href="mailto:author12@nmanalyst.invalid">Filip Volner</a>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class TunnelImporter {

    /**
     * Imports a tunnel from the given file.
     *
     * @param file the file that contains the tunnel data
     * @param structure the structure to which the tunnel will be assigned
     * 
     * @return the list of loaded tunnels
     * 
     * @throws IllegalArgumentException if the {@code file} or
     *   {@code sctructure} is {@code null}
     * @throws Exception if the PDB code stored in the file is
     *   different from the corresponding structure or is entirely missing
     */
    public static @NonNull
    List<Tunnel> importTunnel(@NonNull File file, @NonNull Structure structure)
            throws IllegalArgumentException, FileNotFoundException, IOException, Exception {
        
        CodeUtils.requireNonNull(file, "file");
        
        return importTunnels(new File[] { file }, structure);
    }

    /**
     * Imports multiple tunnels from multiple files.
     *
     * @param files the list of files containing the tunnel data
     * @param structure the structure to which the tunnel will be assigned
     * 
     * @return the list of loaded tunnels
     * 
     * @throws IllegalArgumentException if the {@code files} or
     *   {@code sctructure} is {@code null}
     * @throws Exception if the PDB code stored in the file is
     *   different from the corresponding structure or is entirely missing
     */
    public static @NonNull
    List<Tunnel> importTunnels(@NonNull File[] files, @NonNull Structure structure)
            throws IllegalArgumentException, FileNotFoundException, IOException, Exception {
        
        CodeUtils.requireNonNull(files, "files");
        CodeUtils.requireNonNull(structure, "structure");

        TunnelController tunnelController = Lookup.getDefault().lookup(TunnelController.class);
        List<Tunnel> result = new ArrayList<>();

        for (File file : files) {
            if (file.getName().contains(".txt")) {
                List<Tunnel> tunnels = new TXTImporter().loadFromFile(file);

                for (Tunnel tunnel : tunnels) {
                    tunnel.setId(tunnelController.generateTunnelId());
                }
                result.addAll(tunnels);
            } else if (file.getName().contains(".pdb")) {
                String pdbCode = PDBImporter.getStructurePdb(file);

                if (!pdbCode.isEmpty() && !structure.getName().toLowerCase().equals(pdbCode.toLowerCase())) {
                    throw new Exception("The file was created with different structure: " + pdbCode);
                }

                Tunnel tunnel = PDBImporter.loadTunnel(file);

                // try reading id from the PDB file, otherwise set next in row
                if (tunnel.getId() == -1) {
                    tunnel.setId(tunnelController.generateTunnelId());
                }
                result.add(tunnel);
            } else if (file.getName().contains(".py")) {
                Tunnel tunnel = PyMolImporter.loadTunnel(file);

                tunnel.setId(tunnelController.generateTunnelId());
                result.add(tunnel);
            }
        }
        
        return result;
    }

}
