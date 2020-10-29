package cz.caver.controller.pdbtester;

/**
 *
 * @author Strnad
 */
public class PDBDBTester {
//
//    private static String tmpFolder = "D:/pdbdbtest";
//    private static List<String> pdbCodes = null;
//
//    /**
//     *
//     * @param folder
//     */
//    public static void setTmpFolder(String folder) {
//        tmpFolder = folder;
//    }
//
//    /**
//     *
//     * @return @throws IOException
//     */
//    public static List<String> getPDBCodes() throws IOException {
//        List<String> codes = new ArrayList<>();
//
//        // find all known PDB codes from CSA database
//        InputStream stream = Chemistry.class.getResourceAsStream("/resources/CSA_2_2_12.dat");
//        BufferedReader reader = new BufferedReader(new InputStreamReader(stream));
//
//        // skip the first line
//        reader.readLine();
//
//        // run through CSA file and find all unique PDB codes
//        String line;
//        while ((line = reader.readLine()) != null) {
//            // array of parsed values of each line - 5 interesting values divided by ","
//            String[] data = line.split(",", 6);
//
//            // data[0] contains the PDB ID of the protein
//            String code = data[0].trim();
//            if (!codes.contains(code)) {
//                codes.add(code);
//            }
//        }
//
//        return codes;
//    }
//
//    /**
//     *
//     * @param as
//     * @param positions
//     * @param radii
//     * @return
//     */
//    private static TunnelResult computeStaticChannel(List<Atom> atoms, Site as) {
//
//        // spocitam staticky tunel
//        StaticChannelComputation statC = new StaticChannelComputation();
//        statC.setNumberOfChannels(3);
//
//        // zjistim si aktivni misto
//        as.calculatePosition(0);
//        statC.setActiveSite(as.getPosition());
//        statC.setTriangulator(new DelaunayTriangulator());
//
//        // TODO: toto je potreba doresit obecne. zjistit vsechny id snimku a nastavit
//        statC.setSnapshotIDs(new int[]{0});
//
//        Vector3f[] vectors = new Vector3f[atoms.size()];
//        float[] radiiA = new float[atoms.size()];
//        for (int i = 0; i < atoms.size(); i++) {
//            vectors[i] = new Vector3f(atoms.get(i).getPosition().x, atoms.get(i).getPosition().y, atoms.get(i).getPosition().z);
//            radiiA[i] = Chemistry.getAtomType(atoms.get(i).getElement()).getVDWRadius();
//        }
//
//        statC.setPositions(vectors);
//        statC.setRadii(radiiA);
//
//        // spustim vypocet statickych tunelu
//        TunnelResult statR = null;
//
//        try {
//            statR = statC.compute();
//        } catch (StartingPointOutsideStructureException exc) {
//        }
//
//        return statR;
//    }
//
//    /**
//     *
//     * @param struct
//     * @param as
//     * @return
//     */
//    private static TunnelResult computeResidueChannel(Structure struct, Site as) {
//        // spocitam residue tunel
//        ResidueChannelComputation resC = new ResidueChannelComputation();
//        resC.setNumberOfChannels(1);
//        resC.setActiveSite(as.getPosition());
//        resC.setResidues(struct.getResidues());
//
//        // TODO: toto je potreba doresit obecne
//        resC.setSnapshotIDs(new int[]{0});
//
//        // spustim vypocet residualnich tunelu
//        TunnelResult resR = resC.compute();
//
//        return resR;
//    }
//
//    /**
//     *
//     * @param struct
//     * @param as
//     * @return
//     */
//    private static Vector4f[] getResidueAverages(Structure struct, Site as) {
//        ResidueChannelComputation resC = new ResidueChannelComputation();
//        resC.setNumberOfChannels(1);
//        resC.setActiveSite(as.getPosition());
//
//        List<Residue> resid = struct.getResidues();
//
//        for (int i = resid.size() - 1; i >= 0; i--) {
//            if (resid.get(i).isSolvent()) {
//                resid.remove(i);
//            }
//        }
//
//        resC.setResidues(resid);
//
//        // TODO: toto je potreba doresit obecne
//        resC.setSnapshotIDs(new int[]{0});
//
//        return resC.getAverages(0);
//    }
//
//    /**
//     *
//     * @param pdbCode
//     */
//    public static List<Structure> downloadStructure(String pdbCode) {
//        PDBStructureLoader pdbLoader = new PDBStructureLoader();
//        File pdbFile = null;
//
//        String resultsFolder = tmpFolder;
//
//        String targetFolder = resultsFolder + "/" + pdbCode;
//        new File(targetFolder).mkdir();
//
//        // try to download PDB - if it fails, then skip to another PDB
//        try {
//            pdbFile = pdbLoader.downloadStructureFile(pdbCode.toLowerCase(), targetFolder);
//        } catch (Exception ex) {
//            System.out.println("FAILED to download structure: " + pdbCode);
//            return null;
//        }
//
//        // nactu si stazene soubory
//        List<Structure> structures = null;
//        try {
//            structures = pdbLoader.loadStructureFile(pdbFile);
//        } catch (Exception ex) {
//            System.out.println("FAILED to load the structures " + pdbCode);
//            return null;
//        }
//
//        return structures;
//    }
//
//    /**
//     *
//     */
//    public static List<Vector4f> runResidueTest(String pdbCode) {
//        List<Vector4f> spheres = new ArrayList<>();
//
//        List<Structure> structures = downloadStructure(pdbCode);
//
//        SiteController siteController = Lookup.getDefault().lookup(SiteController.class);
//
//        for (Structure struct : structures) {
//            //List<Float> includedAtomVDWRadii = new ArrayList<Float>();
//            //List<Vector3f> includedAtomPositions = new ArrayList<Vector3f>();
//            //for (Atom atom : struct.getAtoms()) {
//            //    // TODO: pozor!!! tady jsem to orezal oproti originalu v ChannelManager.java
//            //    //if ((dm.verifyResidue(atom.getResidue().getIdentifier())) &&
//            //            if((!atom.getResidue().getIdentifier().equals("HOH"))) {
//            //        includedAtomPositions.add(atom.getPosition());
//            //        includedAtomVDWRadii.add(DataModel.getAtomType(atom.getElement()).getVDWRadius());
//            //    }
//            //}
//
//            // zjistim si vsechna jeho aktivni mista
//            for (Site as : siteController.getSites(struct)) {
//                // start the residue channel computation
//                Vector4f[] residues = getResidueAverages(struct, as);
//
//                spheres.addAll(Arrays.asList(residues));
//
//                // chci pouze jedno aktivni misto
//                break;
//            }
//        }
//
//        return spheres;
//    }
////    /**
////     *
////     * @throws IOException
////     */
////    @SuppressWarnings("deprecation")
////    public static List<TunnelSnapshot> runTest() throws IOException {
////
////        // yet commented - in the final version, this is supposed to be uncommented
////        //pdbCodes = getPDBCodes();
////        pdbCodes = new ArrayList<String>();
////        pdbCodes.add("2had");
////        //pdbCodes.add("1vot");
////        //pdbCodes.add("1p48");
////        //pdbCodes.add("1cqw");
////
////
////        PDBStructureLoader pdbLoader = new PDBStructureLoader();
////        File pdbFile;
////
////        String resultsFolder = tmpFolder;
////
////        List<TunnelSnapshot> channels = new ArrayList<TunnelSnapshot>();
////
////        List<String> includedResidueType = new ArrayList<String>();
////        includedResidueType.add("AA");
////
////        // for each PDB and it's active site find both static and residue channel
////        for(String pdbCode : pdbCodes) {
////
////            // vytvorim si cilovy adresar
////            String targetFolder = resultsFolder + "/" + pdbCode;
////            new File(targetFolder).mkdir();
////
////            // try to download PDB - if it fails, then skip to another PDB
////            try{
////                pdbFile = pdbLoader.downloadStructureFile(pdbCode, targetFolder);
////            }catch (Exception ex) {
////                System.out.println("FAILED to download structure: " + pdbCode);
////                continue;
////            }
////
////            // nactu si stazene soubory
////            List<Structure> structures = null;
////            try {
////                structures = pdbLoader.loadStructureFile(pdbFile);
////            } catch (Exception ex) {
////                System.out.println("FAILED to load the structures " + pdbCode);
////                continue;
////            }
////
////
////            for(Structure struct : structures) {
////                // zjistim si vsechna jeho aktivni mista
////                Map<String, BindingSite> activeSites = DataModel.getBindingSites(struct);
////
////                // vyfiltruji s jakymi atomy chci pocitat
////                List<Atom> atoms = new ArrayList<Atom>();
////                for (Atom atom : struct.getAtoms()) {
////                    for (String item : includedResidueType) {
////                        if (item.equals("AA")) {
////                            if ((DataModel.verifyResidue(atom.getResidue().getIdentifier())) && (!atom.getResidue().isWater())) {
////                                atoms.add(atom);
////                            }
////                        } else if (atom.getResidue().getIdentifier().equals(item)) {
////                            atoms.add(atom);
////                        }
////                    }
////                }
////
////                String tmpFolder = targetFolder;
////
////                for(BindingSite as : activeSites.values()) {
////                    // vytvorim si adresar pro kazde aktivni misto
////                    targetFolder = tmpFolder + "/struct_" + struct.getId() + "/as_" + as.getId();
////                    new File(targetFolder).mkdirs();
////
////                    // start the static channel computation
////                    TunnelResult statR = computeStaticChannel(atoms, as);
////
////                    // ulozeni na disk
////                    if(statR.getTunnelCount() == 0) { // pokud jsem nenasel zadny tunel - DOST DIVNE - tak vytvorim soubor jako informaci o problehem vypoctu
////                        try{
////                            File f = new File(targetFolder + "/" + pdbCode + "_static_not_found.py");
////                            f.createNewFile();
////                        }catch(Exception exc){
////                            System.out.println(exc.toString());
////                        }
////                    }else {
////                        for(int i = 0; i < statR.getTunnelCount(); i++)
////                        {
////                            statR.getTunnel(i).getTunnelSnapshot(0).savePyMol(targetFolder + "/" + pdbCode + "_static_" + i + ".py", pdbCode + "_static");
////                            //for(int j = 0; j < statR.getGroup(i).getChannelCount(); j++)
////
////                        }
////                    }
////
////                    // start the residue channel computation
////                    TunnelResult resR = computeResidueChannel(struct, as);
////
////                    // ulozeni na disk
////                    if(resR.getTunnelCount() == 0) { // pokud jsem nenasel zadny tunel - DOST DIVNE - tak vytvorim soubor jako informaci o problehem vypoctu
////                        try{
////                            File f = new File(targetFolder + "/" + pdbCode + "_residue_not_found.py");
////                            f.createNewFile();
////                        }catch(Exception exc){
////                            System.out.println(exc.toString());
////                        }
////                    } else {
////                        for(int i = 0; i < resR.getTunnelCount(); i++)
////                        {
////                            for(int j = 0; j < resR.getTunnel(i).getChannelCount(); j++) {
////                                TunnelSnapshot ch = resR.getTunnel(i).getTunnelSnapshot(j);
////
////                                ch.savePyMol(targetFolder + "/" + pdbCode + "_residue.py", pdbCode + "_residue");
////                            }
////                        }
////                    }
////                }
////
////                break;
////            }
////
////            //break;
////        }
////
////
////        return channels;
////    }
////    /**
////     *
////     * @param includedResidueType
////     * @return
////     */
////    public static Map<BindingSite, List<TunnelSnapshot>> computeTunnels(Structure struct, Set<String> includedResidueType) {
////
////        Map<BindingSite, List<TunnelSnapshot>> results = new HashMap<BindingSite, List<TunnelSnapshot>>();
////
////        // zjistim si vsechna jeho aktivni mista
////        Map<String, BindingSite> activeSites = DataModel.getBindingSites(struct);
////
////        // vyfiltruji s jakymi atomy chci pocitat
////        List<Atom> atoms = new ArrayList<Atom>();
////        for (Atom atom : struct.getAtoms()) {
////            for (String item : includedResidueType) {
////                if (item.equals("AA")) {
////                    if ((DataModel.verifyResidue(atom.getResidue().getIdentifier())) && (!atom.getResidue().isWater())) {
////                        atoms.add(atom);
////                    }
////                } else if (atom.getResidue().getIdentifier().equals(item)) {
////                    atoms.add(atom);
////                }
////            }
////        }
////
////        // projdu kazde aktivni misto v databazi
////        for(BindingSite as : activeSites.values()) {
////            results.put(as, new ArrayList<TunnelSnapshot>());
////
////            // start the static channel computation
////            TunnelResult statR = computeStaticChannel(atoms, as);
////
////            // ulozeni na disk
////            if(statR.getTunnelCount() != 0) { // pokud jsem nenasel zadny tunel - DOST DIVNE - tak vytvorim soubor jako informaci o problehem vypoctu
////                for(int i = 0; i < statR.getTunnelCount(); i++)
////                {
////                    TunnelSnapshot ch = statR.getTunnel(i).getTunnelSnapshot(0);
////                    ch.setName("static tunnel " + i);
////                    ch.setId(results.size() + 1);
////                    results.get(as).add(ch);
////                }
////            }
////
////            // start the residue channel computation
////            TunnelResult resR = computeResidueChannel(struct, as);
////
////            // ulozeni na disk
////            if(resR.getTunnelCount() != 0) { // pokud jsem nenasel zadny tunel - DOST DIVNE - tak vytvorim soubor jako informaci o problehem vypoctu
////                for(int i = 0; i < resR.getTunnelCount(); i++)
////                {
////                    for(int j = 0; j < resR.getTunnel(i).getChannelCount(); j++)
////                    {
////                        TunnelSnapshot ch = resR.getTunnel(i).getTunnelSnapshot(j);
////                        ch.setName("residue tunnel " + i);
////                        ch.setId(results.size() + 1);
////                        results.get(as).add(ch);
////                    }
////                }
////            }
////        }
////
////        return results;
////    }
}
