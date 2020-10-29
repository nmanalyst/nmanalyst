package com.caversoft.caverapi.caver2.importexport;

import com.caversoft.color.Color;
import com.caversoft.tunnel.model.Gate;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import com.caversoft.structure.Structure;
import java.io.*;
import java.text.ParseException;
import java.util.*;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;

/**
 * Class which enabling importing of channels from .txt file created by
 * {@link TXTExporter}.
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class TXTImporter {

    //private Structure structure = null;
    private short numOfTunnels = 0;
    private Vector3f bindingSite;
    private Set<String> includedResidueTypes = new HashSet<String>();
    private Map<String, Tunnel> tunnels = new HashMap<String, Tunnel>();

    /**
     *
     * @param struct
     */
    public TXTImporter(/*Structure struct*/) {
        //this.structure = struct;

    }

    /**
     * Gets the binding site of the protein.
     *
     * @return Position of the binding site.
     */
    public Vector3f getBindingSite() {
        return this.bindingSite;
    }

    /**
     *
     * @return
     */
    public Set<String> getIncludedResidueTypes() {
        return this.includedResidueTypes;
    }

    /**
     *
     * @param block
     */
    private void processBlock(short block, List<String> data) throws Exception {
        switch (block) {
            case 0:
                this.processInputParameters(data);
                break;
            case 1:
                this.processTunnels(data);
                break;
            case 2:
                this.processAtoms(data);
                break;
            case 3:
                this.processGeometry(data);
                break;
        }
    }

    public List<Tunnel> loadFromFile(File f) throws FileNotFoundException, IOException, Exception {
        return loadFromFile(new FileInputStream(f));
    }

    /**
     *
     * @param file
     * @return
     * @throws FileNotFoundException
     * @throws IOException
     * @throws Exception
     */
    public List<Tunnel> loadFromFile(InputStream in) throws FileNotFoundException, IOException, Exception {

        BufferedReader reader = new BufferedReader(new InputStreamReader(in));

        List<String> lines = new ArrayList<>();

        String line;

        while ((line = reader.readLine()) != null) {
            lines.add(line);
        }

        reader.close();

        // zpracuju vstupni data
        List<String> tmp = new ArrayList<String>();
        short inBlock = -1;
        for (int i = 0; i < lines.size(); i++) {

            line = lines.get(i);

            if (line.length() < 5) // pokud mam mene nez 10 znaku, tak pokracuju. proc 5? empiricky
            {
                continue;
            }

            if (line.charAt(0) == '*') {
                // narazil jsem uz na dalsi blok, tak musim zpracovat doposud nactena data
                if (inBlock >= 0) {
                    processBlock(inBlock, tmp);
                }

                // rozhodnu v jake casti souboru jsem
                inBlock = -1;
                if (line.startsWith("* Input parameters")) {
                    inBlock = 0;
                } else if (line.startsWith("* Tunnels")) {
                    inBlock = 1;
                } else if (line.startsWith("* ") && line.contains("atoms")) {
                    inBlock = 2;
                } else if (line.startsWith("* ") && line.contains("geometry")) {
                    inBlock = 3;
                }

                if (inBlock >= 0) {
                    tmp.clear();
                    tmp.add(line);
                }
            } else if (inBlock >= 0) {
                tmp.add(line);
            }

        }

        if (tmp.size() > 0) {
            this.processBlock(inBlock, tmp);
        }

        return new ArrayList<>(this.tunnels.values());
    }

    /**
     *
     * @param lines
     * @throws Exception
     */
    private void processInputParameters(List<String> lines) throws Exception {
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);

            if (line.startsWith(" PDB ID")) { // kontrola jestli je soubor exportovan ze soucasne molekuly
                String pdb = line.substring(" PDB ID: ".length());

                /*if (!pdb.toUpperCase().equals(this.structure.getCode().toUpperCase())) {
                 throw new Exception(pdb);
                 }*/
            } else if (line.startsWith(" Number of tunnels: ")) { // zjistim si pocet tunelu ulozenych v TXT souboru
                this.numOfTunnels = Short.parseShort(line.substring(" Number of tunnels: ".length()));
            } else if (line.startsWith(" Starting point: ")) {
                line = line.substring(line.indexOf("[") + 1, line.indexOf("]"));
                String[] splits = line.split(", ");

                this.bindingSite = new Vector3f(Float.parseFloat(splits[0]), Float.parseFloat(splits[1]), Float.parseFloat(splits[2]));
            } else if (line.startsWith(" Included residue type: ")) {
                line = line.substring(" Included residue type: ".length());

                this.includedResidueTypes.addAll(Arrays.asList(line.split(", ")));
            }
        }
    }

    /**
     *
     * @param lines
     */
    private void processTunnels(List<String> lines) {
        if (lines.size() < 3) {
            return;
        }

        for (int i = 3; i < lines.size(); i++) {
            String line = lines.get(i);

            if (!line.startsWith("-")) {
                Scanner scanner = new Scanner(line);
                scanner.useDelimiter("\\p{javaWhitespace}+");

                Tunnel tunnel = new Tunnel();
                // FIXME use color controller and color profile
//                tunnel.setColor(Color.GREEN);
                tunnel.setName(scanner.next());
                this.tunnels.put(tunnel.getName(), tunnel);
                TunnelSnapshot snapshot = new TunnelSnapshot(0);
                tunnel.addTunnelSnapshot(snapshot);
            }
        }
    }

    /**
     *
     * @param lines
     */
    private void processAtoms(List<String> lines) {
        String line = lines.get(0);

        String tunnelKey = line.substring("* ".length(), line.indexOf(" atoms"));

        int gateID = 0;
        String chain;
        int aa_id = 0;
        String aa_name;
        int atomSerialNumber;
        String atom_name;

        Scanner scanner;

        int dataLines = 0;
        for (int i = 0; i < lines.size(); i++) {
            line = lines.get(i);

            if (!Character.isDigit(line.charAt(0))) {
                continue;
            }

            scanner = new Scanner(line);
            scanner.useDelimiter("\\p{javaWhitespace}+");

            gateID = scanner.nextInt();
            chain = scanner.next();
            aa_id = scanner.nextInt();
            aa_name = scanner.next();
            atomSerialNumber = scanner.nextInt();
            atom_name = scanner.next();

            Gate gate;
            if (dataLines % 3 == 0) {
                gate = new Gate();
                gate.setVertices(new int[3]);

                // po nacteni vsech bran je vlozim do tunelu
                this.tunnels.get(tunnelKey).getTunnelsInSnapshot(0).get(0).addGate(gate);
            }

            gate = this.tunnels.get(tunnelKey).getTunnelsInSnapshot(0).get(0).getGate((int) Math.floor(dataLines / 3));
            gate.setVertex(dataLines % 3, atomSerialNumber); // this.structure.getAtom(atomSerialNumber).getId());            
            dataLines++;
        }
    }

    /**
     *
     * @param lines
     */
    private void processGeometry(List<String> lines) throws ParseException {
        String line = lines.get(0);

        String tunnelKey = line.substring("* ".length(), line.indexOf(" geometry"));

        int sphereID = 0;
        float x, y, z, w;

        Scanner scanner;

        TunnelSnapshot snap = this.tunnels.get(tunnelKey).getTunnelsInSnapshot(0).get(0);

        for (int i = 0; i < lines.size(); i++) {
            if (!Character.isDigit(lines.get(i).charAt(0))) {
                continue;
            }

            scanner = new Scanner(lines.get(i));
            scanner.useDelimiter("\\p{javaWhitespace}+");

            sphereID = scanner.nextInt();
            String str = scanner.next();
            x = Parser.ParseFloat(str);
            str = scanner.next();
            y = Parser.ParseFloat(str);
            str = scanner.next();
            z = Parser.ParseFloat(str);
            str = scanner.next();
            w = Parser.ParseFloat(str);

            snap.addSphere(new Vector4f(x, y, z, w));
        }
    }
}
