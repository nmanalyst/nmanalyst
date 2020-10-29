/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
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
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class PyMolImporter {

    /**
     *
     * @param f
     * @return
     * @throws FileNotFoundException
     * @throws IOException
     * @throws Exception
     */
    public static Tunnel loadTunnel(File f) throws FileNotFoundException, IOException, Exception {
        int tunnelID = 1;

        // Caver3 produces filenames in this pattern "tun_cl_007_1.pdb"
        String[] splitted = f.getName().split("[_.]");

        if (splitted.length > 2) {
            tunnelID = Integer.parseInt(splitted[splitted.length - 3]);
        }

        Set<String> includedItems = new HashSet<>();
        List<List<Vector4f>> snaps = loadTunnelSnapshots(f);

        Tunnel tunnel = new Tunnel(tunnelID);
        tunnel.setIncludedResiduesTypes(includedItems);
        int counter = 0;
        for (List<Vector4f> snap : snaps) {
            TunnelSnapshot ts = new TunnelSnapshot(counter++);
            for (Vector4f sphere : snap) {
                ts.addSphere(sphere);
            }
            tunnel.addTunnelSnapshot(ts);
        }

        return tunnel;
    }

    /**
     *
     * @param in
     * @param tunnelID
     * @return
     * @throws FileNotFoundException
     * @throws IOException
     * @throws Exception
     */
    public static List<List<Vector4f>> loadTunnelSnapshots(File file) throws FileNotFoundException, IOException, Exception {
        BufferedReader reader = new BufferedReader(new FileReader(file));
        String line;

        List<List<Vector4f>> snaps = new ArrayList<List<Vector4f>>();

        List<Vector4f> snap = new ArrayList<Vector4f>();

        while ((line = reader.readLine()) != null) {

            if (line.startsWith("at.vdw=")) {
                line = line.replace("at.vdw=", "");
                float w = Float.parseFloat(line);
                snap.add(new Vector4f(0, 0, 0, w));
            } else if (line.startsWith("at.coord=")) {
                String val = line.replace("at.coord=[", "").replace("]", "").replace(" ", "");
                String[] splitted = val.split(",");
                float x = Float.parseFloat(splitted[0]);
                float y = Float.parseFloat(splitted[1]);
                float z = Float.parseFloat(splitted[2]);

                Vector4f sphere = snap.get(snap.size() - 1);
                sphere.x = x;
                sphere.y = y;
                sphere.z = z;
            } else if (line.isEmpty()) {
                if (!snap.isEmpty()) {
                    snaps.add(snap);
                    snap = new ArrayList<Vector4f>();
                }
            }
        }

        if (!snap.isEmpty()) {
            snaps.add(snap);
        }

        return snaps;
    }
}
