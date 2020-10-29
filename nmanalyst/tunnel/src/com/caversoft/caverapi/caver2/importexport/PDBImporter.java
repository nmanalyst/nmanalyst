package com.caversoft.caverapi.caver2.importexport;

import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.vecmath.Vector4f;

/**
 * 
 * @author <a href="mailto:author07@nmanalyst.invalid">Ondrej Strnad</a>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class PDBImporter {

    /**
     *
     * @param file
     * @return
     * @throws FileNotFoundException
     * @throws IOException
     * @throws Exception
     */
    public static Tunnel loadTunnel(File file) throws FileNotFoundException, IOException, Exception {
        int tunnelID = -1;

        // Caver3 produces filenames in this pattern "tun_cl_007_1.pdb"
        // if filename matches this pattern we can obtain the tunnel ID
        if (file.getName().matches("tun_cl_\\d+_\\d+.pdb")) {
            String[] splitted = file.getName().split("[_.]");

            if (splitted.length > 2) {
                tunnelID = Integer.parseInt(splitted[splitted.length - 3]);
            }
        }

        Set<String> includedItems = new HashSet<>();
        List<List<Vector4f>> snaps = loadTunnelSnapshots(file, includedItems);

        Tunnel tunnel = new Tunnel(tunnelID);
        tunnel.setIncludedResiduesTypes(includedItems);
        tunnel.setName(file.getName().substring(0, file.getName().length() - 4));
        int counter = -1;
        for (List<Vector4f> snap : snaps) {
            counter++;
            if (!snap.isEmpty()) {
                TunnelSnapshot ts = new TunnelSnapshot(counter, counter);
                for (Vector4f sphere : snap) {
                    ts.addSphere(sphere);
                }
                tunnel.addTunnelSnapshot(ts);
            }
        }

        return tunnel;
    }

    /**
     *
     * @return
     * @throws FileNotFoundException
     * @throws IOException
     * @throws Exception
     */
    public static List<List<Vector4f>> loadTunnelSnapshots(File file, Set<String> includedItems) throws FileNotFoundException, IOException, Exception {
        BufferedReader reader = new BufferedReader(new FileReader(file));
        String line;

        List<List<Vector4f>> snaps = new ArrayList<>();
        List<Vector4f> snap = new ArrayList<>();

        boolean modelMode = false; // defines type of sepparator used for individual timesteps in pdb file
        int snapID = 0;
        while ((line = reader.readLine()) != null) {
            line = line.trim();
            if (line.startsWith("MODEL")) {
                // starts model mode
                modelMode = true;
                String[] data = line.split("\\s+");
                snapID = Integer.parseInt(data[1]);
            } else if (line.startsWith("ENDMDL")) {
                // ends model mode
                modelMode = false;
                // indexes in file produces by CAVER are starting from 1
                while (snaps.size() < snapID - 1) {
                    // add needed number of empty timesteps
                    snaps.add(new ArrayList<Vector4f>());
                }
                // I believe that CAVER is using list of same spheres to mark an empty snapshot
                if (snap.get(0).equals(snap.get(snap.size() - 1))) {
                    snap.clear();
                }
                snaps.add(snap);
                snap = new ArrayList<>();
            } else if (line.startsWith("EREST")) { // included residue type
                includedItems.add(line.split(" ")[1]);
            } else if (line.startsWith("ATOM") || line.startsWith("HETATM")) {
                String val = line.substring(30, 38);
                float x = Float.parseFloat(val);
                val = line.substring(38, 46);
                float y = Float.parseFloat(val);
                val = line.substring(46, 54);
                float z = Float.parseFloat(val);
                val = line.substring(61, 66);
                float w = Float.parseFloat(val); // TODO: check this index!

                snap.add(new Vector4f(x, y, z, w));
            } else if (line.isEmpty() && !modelMode) {
                if (!snap.isEmpty()) {
                    snaps.add(snap);
                    snap = new ArrayList<>();
                }
            }
        }

        if (!snap.isEmpty()) {
            snaps.add(snap);
        }

        return snaps;
    }

    public static String getStructurePdb(File file) throws FileNotFoundException, IOException {
        BufferedReader reader = new BufferedReader(new FileReader(file));
        String line, pdbCode = "";

        while ((line = reader.readLine()) != null) {
            if (line.startsWith("COMPND")) {
                pdbCode = line.replace("COMPND", "").trim();
            }
        }

        return pdbCode;
    }
}
