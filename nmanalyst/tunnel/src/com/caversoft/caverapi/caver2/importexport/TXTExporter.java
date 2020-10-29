package com.caversoft.caverapi.caver2.importexport;

import com.caversoft.tunnel.model.Gate;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.tunnel.model.TunnelSnapshot;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import com.caversoft.structure.Structure;
import java.io.File;
import java.io.FileNotFoundException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import javax.swing.table.TableModel;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;

/**
 * Exports into .txt file format.
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class TXTExporter extends Exporter {

    /**
     *
     */
    private boolean formatOutput = true;

    /**
     *
     * @return
     */
    public boolean isFormatOutput() {
        return formatOutput;
    }

    /**
     *
     * @param formatOutput
     */
    public void setFormatOutput(boolean formatOutput) {
        this.formatOutput = formatOutput;
    }

    /**
     *
     * @param filename
     * @throws FileNotFoundException
     */
    public TXTExporter(String filename) throws FileNotFoundException {
        super(filename);
    }

    /**
     *
     * @param file
     * @throws FileNotFoundException
     */
    public TXTExporter(File file) throws FileNotFoundException {
        super(file);
    }

    /**
     *
     * @param result
     * @param m
     * @param includedItems
     * @param aSite
     */
    public void exportStatic(TunnelResult result, Structure struct, Set<String> includedItems, Vector3f aSite) {
        this.exportStatic(result.getTunnels(), struct, includedItems, aSite);
    }

    /**
     *
     * @param result
     * @param m
     */
    public void exportStatic(TunnelResult result, Structure struct) {
        this.exportStatic(result.getTunnels(), struct, result.getIncludedItems(), result.getBindingSite().getPosition());
    }

    /**
     *
     * @param channel
     * @param m
     * @param includedItems
     * @param aSite
     */
    public void exportStatic(Tunnel channel, Structure struct, Set<String> includedItems, Vector3f aSite) {
        List<Tunnel> channels = new ArrayList<Tunnel>();
        channels.add(channel);

        this.exportStatic(channels, struct, includedItems, aSite);
    }

    public void exportStatic(List<Tunnel> channels, Structure struct, Set<String> includedItems, Vector3f aSite) {
        int currFrame = struct.getCurrentKeyframe();
        exportStatic(channels, struct, includedItems, aSite, currFrame);
    }

    /**
     *
     * @param channels
     * @param includedItems
     * @param m
     * @param aSite
     */
    public void exportStatic(List<Tunnel> channels, Structure struct, Set<String> includedItems, Vector3f aSite, int currFrame) {

        if (includedItems.isEmpty()) {
            includedItems.add("AA");
        }

        // zjistim si atomy, ktere byly pouzity k vypoctu
        List<Atom> atomsInComputation = new ArrayList<Atom>();
        for (Atom atom : struct.getAtoms()) {
            for (String item : includedItems) {
                if (item.equals("AA")) {
                    if ((Chemistry.verifyResidue(atom.getResidue().getIdentifier())) && (!atom.getResidue().isSolvent())) {
                        atomsInComputation.add(atom);
                    }
                } else if (atom.getResidue().getIdentifier().equals(item)) {
                    atomsInComputation.add(atom);
                }
            }
        }



        //***********************
        stream.println("--------------------------------------------------------------------------------");
        stream.println("*");
        stream.println("*  CAVER - secure caving in the world of biomolecules - CAVER");
        stream.println("*");
        stream.println("--------------------------------------------------------------------------------");
        stream.println("--------------------------------------------------------------------------------");
        stream.println("*");
        stream.println("* Web pages: www.caver.cz");
        stream.println("*");
        stream.println("*");
        stream.println("* References:");
        stream.println("*");
        stream.println("* Chovancova, E., Pavelka, A., Benes, P., Strnad, O., Brezovsky, J.,");
        stream.println("* Kozlikova, B., Gora, A., Sustr, V., Klvana, M., Medek, P.,");
        stream.println("* Biedermannova, L., Sochor, J. Damborsky, J. (2012) CAVER 3.0: A Tool");
        stream.println("* for the Analysis of Transport Pathways in Dynamic Protein Structures.");
        stream.println("* PLoS Comput Biol 8: e1002708. doi:10.1371/journal.pcbi.1002708");
        stream.println("*");
        stream.println("--------------------------------------------------------------------------------");
        stream.println("");
        stream.println("--------------------------------------------------------------------------------");
        stream.println("* Input parameters");
        stream.println("--------------------------------------------------------------------------------");
        stream.println(" PDB file: " + (!struct.getSources().isEmpty() ? struct.getSourceFileName(0) : ""));
        stream.println(" PDB ID: " + struct.getPDBId());
        stream.println(" Starting point: [" + aSite.x + ", " + aSite.y + ", " + aSite.z + "]");
        stream.println(" Number of tunnels: " + channels.size()); //result.getGroupCount());
        stream.println(" Ignore waters: True"); //p.println(" Ignore waters: " + (m.ignoreWaters() ? "yes" : "no"));

        String included = "";
        for (String val : includedItems) {
            included += val + ", ";
        }

        stream.print(" Included residue type: ");
        if (included.length() > 0 && included.lastIndexOf(", ") > - 1) {
            included = included.substring(0, included.lastIndexOf(", "));   // abych nekoncil carkou

            stream.println(included);
        } else {
            stream.println("[no information]");
        }
        stream.println("");
        stream.println("--------------------------------------------------------------------------------");
        stream.println("* Tunnels");
        stream.println("--------------------------------------------------------------------------------");
        String format = "%1$-10s %2$-15s%3$-15s%4$-15s%5$-15s\n";
        stream.format(format, "tunnel_id", "width", "length", "curv", "avg_width");
        //p.println(" tunnel_id  width    length   curv    avg_width");

        //for (int i = 0; i < result.getGroupCount(); i++) {        
        for (int i = 0; i < channels.size(); i++) {
            Tunnel ch = channels.get(i); //result.getGroup(i).getChannel(0);
            TunnelSnapshot ts = ch.getTunnelsInSnapshot(currFrame).get(0);
            if (this.formatOutput) {
                stream.format(format, ch.getName().replace(" ", "_"), ts.getBottleneckRadius(), ts.getGateSize(), ts.getCurvature(), ts.getAverageWidth());
            } else {
                stream.println(ch.getName().replace(" ", "_") + " " + ts.getBottleneckRadius() + " " + ts.getGateSize() + " " + ts.getCurvature() + " " + ts.getAverageWidth() + " ");
            }
        }

        stream.println("");

        // detaily pro kazdy tunel
        //for (int i = 0; i < result.getGroupCount(); i++) {
        for (int i = 0; i < channels.size(); i++) {
            //cut                
            Tunnel channel = channels.get(i); //group.getChannel(0);

            List<TunnelSnapshot> snaps = channel.getTunnelsInSnapshot(currFrame);

            if (!snaps.isEmpty()) {
                TunnelSnapshot ts = snaps.get(0);

                stream.println("--------------------------------------------------------------------------------");
                stream.println("* " + channels.get(i).getName().replace(" ", "_") + " residues");
                stream.println("--------------------------------------------------------------------------------");
                format = "%1$-10s%2$-10s%3$-10s\n";
                stream.format(format, "chain", "aa_id", "aa_name");
                //p.println(" chain  aa_id  aa_name");
                // A      123    Ala

                if (ts.getGates() != null) {
                    List<Residue> residues = new ArrayList<>();
                    for (int g = 0; g < ts.getGateSize(); g++) {
                        Gate gate = ts.getGate(g);
                        int[] vert = gate.getVertices();

                        for (int gv = 0; gv < vert.length; gv++) {
                            //if (moleculeAtoms m.getAtom(vert[gv]) == null) {
                            //    continue;
                            //}

                            Atom atom = atomsInComputation.get(vert[gv]);
                            if (atom == null) {
                                continue;
                            }

                            Residue residue = atom.getResidue(); // m.getAtom(vert[gv]).getResidue();
                            if (!residues.contains(residue)) {
                                residues.add(residue);

                                if (this.formatOutput) {
                                    stream.format(format, residue.getChain().getIdentifier(), residue.getSequenceNumber(), residue.getIdentifier());
                                } else {
                                    stream.println("* " + residue.getChain().getIdentifier() + " " + residue.getSequenceNumber() + " " + residue.getIdentifier());
                                }
                            }
                        }
                    }
//
                    residues.clear();
                }

                stream.println("");
                stream.println("--------------------------------------------------------------------------------");
                stream.println("* " + channels.get(i).getName().replace(" ", "_") + " atoms (and gates)");
                stream.println("--------------------------------------------------------------------------------");
                //p.println("gate_id  Chain  aa_id  aa_name  atom_id  atom_name");
                // 1        A      123    Ala      1233     CB
                format = "%1$-10s%2$-15s%3$-15s%4$-15s%5$-15s%6$-15s\n";
                stream.format(format, "gate_id", "chain", "aa_id", "aa_name", "atom_id", "atom_name");

                //cut
                int gsize = ts.getGateSize(); //result.getGroup(i).getChannel(0).getGateSize();
                for (int j = 0; j < gsize; j++) { // j >= 0; j--) {
                    Gate gate = ts.getGate(j); //result.getGroup(i).getChannel(0).getGate(j);
                    int[] verts = gate.getVertices();

                    for (int a = 0; a < 3; a++) {
                        Atom atom = atomsInComputation.get(verts[a]);

                        if (atom == null) {
                            continue;
                        }

                        if (this.formatOutput) {
                            stream.format(format, (j + 1), atom.getChain().getIdentifier(), atom.getResidue().getSequenceNumber(), atom.getResidue().getIdentifier(), atom.getSerialNumber(), atom.getName());
                        } else {
                            stream.println((j + 1) + " " + atom.getChain().getIdentifier() + " " + atom.getResidue().getSequenceNumber() + " " + atom.getResidue().getIdentifier() + " " + atom.getSerialNumber() + " " + atom.getName());
                        }

                    }
                }
            }
//


            stream.println("");
            stream.println("--------------------------------------------------------------------------------");
            stream.println("* " + channels.get(i).getName().replace(" ", "_") + " geometry (positions on spheres representing the tunnel)");
            stream.println("--------------------------------------------------------------------------------");
            format = "%1$-10s%2$-15s%3$-15s%4$-15s%5$-15s\n";
            stream.format(format, "sphere_no", "x", "y", "z", "r");

            int ssize = channel.getTunnelsInSnapshot(currFrame).get(0).getSphereCount();
            for (int j = 0; j < ssize; j++) { // - 1; j >= 0; j--) {
                Vector4f sphere = channel.getTunnelsInSnapshot(currFrame).get(0).getSphere(j); //result.getGroup(i).getChannel(0).getSphere(j);

                if (formatOutput) {
                    stream.format(format, j + 1, sphere.x, sphere.y, sphere.z, sphere.w);
                } else {
                    stream.println((j + 1) + " " + Parser.ExportFloat(sphere.x) + " " + Parser.ExportFloat(sphere.y) + " " + Parser.ExportFloat(sphere.z) + " " + sphere.w);
                }
            }
        }

    }

    /**
     *
     * @param model
     */
    public void exportRawData(TableModel model, String separator) {
        String[] header = Exporter.getModelHeader(model);
        Object[][] data = Exporter.getModelData(model);

        this.exportRawData(header, data, separator);
    }

    /**
     * Exports separated row data into simple text file.
     *
     * @param header
     * @param data
     * @param separator
     */
    public void exportRawData(String[] header, Object[][] data, String separator) {
        if (header != null) {
            for (int c = 0; c < header.length; c++) {
                if (c > 0) {
                    stream.print(separator);
                }

                stream.print(header[c]);
            }
            stream.println();
        }

        for (int r = 0; r < data.length; r++) {
            for (int c = 0; c < data[r].length; c++) {
                if (c > 0) {
                    stream.print(separator);
                }

                stream.print(data[r][c]);
            }
            stream.println();
        }
    }
}
