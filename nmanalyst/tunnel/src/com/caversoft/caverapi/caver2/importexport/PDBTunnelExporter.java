/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package com.caversoft.caverapi.caver2.importexport;

import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import java.io.File;
import java.io.FileNotFoundException;
import javax.vecmath.Vector4f;

/**
 * The tunnel exporter class allowing exporting tunnels to PDB files.
 *
 * @author <a href="author07@nmanalyst.invalid">Ondřej Strnad</a>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class PDBTunnelExporter extends Exporter {

//==============================================================================
// Variables
//==============================================================================
    //private String formatOfLine = "%1$-6s%2$5d %3$-4s%4$1c%5$3s %6$1s%7$4d%8$1c   %9$8.3f%10$8.3f%11$8.3f%12$6.2f%13.2f          %14$2s%15$2s";
    //private String formatOfLine = "%1$-6s%2$5d %3$4s%4$1c%5$3s %6$1s%7$4d%8$1c   %9$8.3f%10$8.3f%11$8.3f%12$6s%13$6.2f          %14$2s%15$2s";
    private String formatOfLine = "%1$-6s%2$5d %3$2s%4$3s%5$3s %6$1s%7$4d%8$1c   %9$8.3f%10$8.3f%11$8.3f%12$6s%13$6.2f          %14$2s%15$2s";

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link Exporter} that will export the data into a file specified by its name.
     *
     * @param file the file where to export the tunnel
     *
     * @throws FileNotFoundException if the file is {@code null}
     */
    public PDBTunnelExporter(String filename) throws FileNotFoundException {
        super(filename);
    }

    /**
     * Constructs a new {@link Exporter} that will export the data into a specified file.
     *
     * @param file the file where to export the tunnel
     *
     * @throws FileNotFoundException if the file is {@code null}
     */
    public PDBTunnelExporter(File file) throws FileNotFoundException {
        super(file);
    }

    /**
     * Converts a specified tunnel into a PDB representation.
     *
     * @param tunnel the tunnel to export
     *
     * @return the PDB representation
     */
    public String export(Tunnel tunnel) {
        StringBuilder sb = new StringBuilder();

        sb.append("HEADER\tTUNNEL\n");
        sb.append(String.format("COMPND\t%s\n", tunnel.getStructure().toString()));

        int counter = 0;
        for (int t = 0; t < tunnel.getTunnelSnapshots().size(); t++) {
            TunnelSnapshot ts = tunnel.getTunnelSnapshots().get(t);
            sb.append(export(tunnel, ts, tunnel.getId(), counter));
            if (t < tunnel.getTunnelSnapshots().size() - 1) {
                sb.append(" \n");
            }
            counter += ts.getSphereCount();
        }

        return sb.toString();
    }

    /**
     * Stores a tunnel into a file that was specified when this exporter was constructed.
     *
     * @param tunnel the tunnel to store
     */
    public void saveToFile(Tunnel tunnel) {
        String data = export(tunnel);
        stream.println(data);
    }

    /**
     * Converts a specified tunnel snapshot into a PDB representation.
     *
     * @param tunnel the tunnel to export
     *
     * @return the PDB representation
     */
    private String export(Tunnel tunnel, TunnelSnapshot ts, int tunnelID, int shift) {
        StringBuilder sb = new StringBuilder();

        for (String ir : tunnel.getIncludedItems()) {
            sb.append(String.format("EREST %s\n", ir));
        }

        for (int i = 0; i < ts.getSphereCount(); i++) {
            Vector4f sphere = ts.getSpheres().get(i);

            sb.append(String.format(this.formatOfLine + "\n", "ATOM",
                    (i + shift) + 1,
                    "H",
                    " ",
                    "FIL",
                    "T",
                    tunnelID,
                    ' ',
                    sphere.x,
                    sphere.y,
                    sphere.z,
                    "",
                    sphere.w,
                    "",
                    ""));

            if (i > 0) {
                sb.append(String.format("CONECT%5d%5d\n", i + shift, i + shift + 1));
            }
        }

        return sb.toString();
    }
}
