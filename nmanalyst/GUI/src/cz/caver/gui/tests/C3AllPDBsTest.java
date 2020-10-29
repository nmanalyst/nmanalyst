package cz.caver.gui.tests;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public final class C3AllPDBsTest /*implements Runnable*/ {
//    final StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
//    final TunnelController channelController = Lookup.getDefault().lookup(TunnelController.class);
//    final PDBStructureLoader pdbsl = Lookup.getDefault().lookup(PDBStructureLoader.class);
//    final RenderManager renderManager = Lookup.getDefault().lookup(RenderManager.class);
//    final TopComponent tc = WindowManager.getDefault().findTopComponent("VisualizationTopComponent");
//    final DisplayManager dm = Lookup.getDefault().lookup(DisplayManager.class);
//    private File idsPdbCodesFile;
//    private File targetRootDir;
//
//    public C3AllPDBsTest(File idsPdbCodesFile, File targetRootDir) {
//        this.idsPdbCodesFile = idsPdbCodesFile;
//        this.targetRootDir = targetRootDir;
//    }
//
//    @Override
//    public void run() {
//        try {
//            // process the test
//            this.run(this.idsPdbCodesFile, this.targetRootDir);
//
//            // create a HTML
//            String htmlData = this.buildHTML(this.targetRootDir);
//
//            // save HTML file
//            this.saveTextFile(new File(targetRootDir.getAbsoluteFile() + File.separator + "index.html"), htmlData);
//
//            File exportDir = new File("D:/PDBTestExport" + File.separator + "export");
//            exportDir.mkdir();
//            this.prepareExportFolder(this.targetRootDir, exportDir);
//        } catch (Exception exc) {
//            System.out.println("ERROR\n" + exc.toString());
//        }
//    }
//
//    private void run(File idsPdbCodesFile, File targetRootDir) throws IOException {
////        List<String> pdbCodes = this.getPDBCodesFromIdxFile(idsPdbCodesFile);
////
////        // for each PDB code
////        for (String pdbCode : pdbCodes) {
////
////            System.out.println("*** " + pdbCode.toUpperCase() + " ***");
////
////            try {
////                // 1. create a directory for the results
////                File targetDir = new File(targetRootDir.getAbsoluteFile() + File.separator + pdbCode);
////
////                if (!targetDir.exists()) {
////                    targetDir.mkdirs();
////                }
////
////                // 2. download a structure
////                File downloadedPDB = this.downloadStructure(pdbCode, targetDir);
////
////                if (downloadedPDB == null) {
////                    System.out.println("   download of " + pdbCode + " failed");
////                } else {
////                    System.out.println("   " + pdbCode + " downloaded");
////                }
////
////                // 3. saves HTML file
////
////                // 4. open the file
////                List<Structure> structures = this.openPDBStructure(new File[]{downloadedPDB});
////
////                if (structures.isEmpty()) {
////                    continue;
////                }
////
////                structureController.modelElementAdded(new ModelEvent(this, structures.get(0)));
////                final Structure cStructure = structureController.getActiveStructures().get(0);
////
////                cStructure.removeWaterResidues();
////                cStructure.removeLigands();
////
////                // 5. setting a binding site
////                System.out.print("   getting a binding site: ");
////                Map<String, BindingSite> sites = DataModel.getBindingSites(cStructure.getStructure());
////                BindingSite bs = null;
////
////                if (sites.size() > 0) {
////                    bs = sites.values().iterator().next();
////                    bs.recalculatePosition();
////                } else {
////                    bs = new BindingSite(1, cStructure.getStructure());
////                }
////                System.out.println(bs.toString() + " - " + bs.getPosition().toString());
////                channelController.setActiveBindingSite(bs);
////
////                // 6. get all information for further processing
////                System.out.print("   getting atoms: ");
////                Set<String> includedItems = new HashSet<String>();
////                includedItems.add("AA");
////
////                channelController.setIncludedResidueTypes(includedItems);
////                List<Atom> atoms = channelController.getIncludedAtoms();
////                List<Integer> ids = new ArrayList<Integer>();
////                ids.add(0);
////                System.out.println(atoms.size() + " atoms");
////
////                // get positions of all atoms
////                List<List<Vector3f>> positions = new ArrayList<List<Vector3f>>();
////                for (Integer snapID : ids) {
////                    List<Vector3f> snapPos = new ArrayList<Vector3f>();
////                    for (Atom a : atoms) {
////                        snapPos.add(a.getPosition(snapID));
////                    }
////                    positions.add(snapPos);
////                }
////
////
////                // 7. create a directory for CAVER 3 output
////                File c3OutDir = new File(targetDir.getAbsoluteFile() + File.separator + "_c3Out");
////                System.out.println("   creating output directory: " + c3OutDir.getAbsolutePath());
////                c3OutDir.mkdir();
////
////                // screenshots of the structure - different visualization styles
////                this.takeStrategiesSnapshots(cStructure, targetDir);
////
////                // 8. process it with CAVER 3.0 and store tunnels
////                Caver3Params params = new Caver3Params();
////                params.setTunnelCount(5);
////                params.setPreferedTargetDir(c3OutDir);
////
////                System.out.println("   running CAVER 3");
////                Caver3 c3 = new Caver3();
////                TunnelResult tr = new TunnelResult(0, bs, includedItems);
////                c3.compute(tr, atoms, ids, positions, bs.getPosition(), null, params, pdbCode);
////
////                // 8.1 saves the information about tunnels
////                this.saveInfo(new File(targetDir.getAbsoluteFile() + File.separator + "info.txt"), tr);
////
////                // 9. set the result to the UI
////                System.out.println("   setting result: " + tr.getTunnelCount() + " tunnels found");
////                if (tr.getTunnelCount() > 0) {
////                    channelController.addTunnelResult(cStructure, tr, null);
////                    channelController.clearActiveTunnels();
////                }
////
////                // 10. take screens and stores them into the directory
////                System.out.println("   taking snapshots");
////                File tunnelsDir = new File(targetDir.getAbsoluteFile() + File.separator + "tunnels");
////                if (!tunnelsDir.exists()) {
////                    tunnelsDir.mkdir();
////                }
////                List<File> snaps = this.takeSnapshots(cStructure, tunnelsDir, cStructure.getStructure().getName() + "_" + "tunnels");
////
////                // 11. create a gif :-)
////                System.out.println("   creating a gif file");
////                GifFactory.createGif(snaps, new File(targetDir.getAbsolutePath() + File.separator + cStructure.getStructure().getName().toLowerCase() + "_tunnels.gif"));
////
////                // 12. clean-up what's necessary
////                structureController.removeStructure(cStructure.getStructure());
////
////
////            } catch (Exception exc) {
////                System.out.println("   PROCESSING FAILED!!!" + exc.toString());
////            }
////        }
//    }
//
//    /**
//     *
//     * @param tr
//     */
//    private void saveInfo(File targetFile, TunnelResult tr) throws UnsupportedEncodingException {
//        StringBuilder sb = new StringBuilder();
//
//        int counter = 1;
//        sb.append(String.format("%s\t%s\t%s\t%s\t%s\t%s\n", "tunnel", "length", "width", "avg. width", "curvature", "color"));
//
//        for (Tunnel t : tr.getTunnels()) {
//            TunnelSnapshot ts = t.getTunnelSnapshots().get(0);
//
//            sb.append(String.format("%d\t%d\t%.3f\t%.3f\t%.3f\t%s\n",
//                    counter++,
//                    ts.getSphereCount(),
//                    ts.getRadius(),
//                    ts.getAverageWidth(),
//                    ts.getCurvature(),
//                    this.colorToHTML(t.getColor())));
//        }
//
//        this.saveTextFile(targetFile, sb.toString());
//    }
//
//    /**
//     *
//     * @param rootDir
//     */
//    private String buildHTML(File rootDir) throws IOException {
//        String htmlTemplate = this.loadFileContent(new File(rootDir.getAbsoluteFile() + File.separator + "structure_template.html"));
//        StringBuilder indexFile = new StringBuilder();
//
//        for (File subDir : rootDir.listFiles()) {
//            if (subDir.isDirectory()) {
//                // HTML for the structure
//                String htmlData = htmlTemplate;
//                File htmlFile = new File(subDir.getAbsoluteFile() + File.separator + subDir.getName().toLowerCase() + ".html");
//
//                // gets the size of images
//                String imagePath = subDir.getName().toLowerCase() + "_vdw_0.png";
//                BufferedImage img = ImageIO.read(new File(subDir.getAbsoluteFile() + File.separator + imagePath));
//                float ratio = (float) img.getHeight() / img.getWidth();
//                img.flush();
//
//                htmlData = htmlData.replace("#name#", subDir.getName());
//                htmlData = htmlData.replace("#width#", "500");
//                htmlData = htmlData.replace("#height#", Integer.toString((int) (500 * ratio)));
//                htmlData = htmlData.replace("#gif_width#", "400");
//                htmlData = htmlData.replace("#gif_height#", Integer.toString((int) (400 * ratio)));
//                htmlData = htmlData.replace("#img_path#", imagePath);
//                String proteinInfo = this.loadProteinInfo(new File(subDir.getAbsolutePath() + File.separator + "info.txt"));
//                htmlData = htmlData.replace("#protein_info#", this.textInfoToHTML(proteinInfo));
//                htmlData = htmlData.replace("#tunnels_gif_path#", subDir.getName().toLowerCase() + "_tunnels.gif");
//                htmlData = htmlData.replace("#cartoon_gif_path#", subDir.getName().toLowerCase() + "_cartoon.gif");
//
//                this.saveTextFile(htmlFile, htmlData);
//
//                // building index HTML
//                indexFile.append(String.format("<tr><td>%s</td><td><a href=\"%s\"><img width=\"%d\" height=\"%d\" src=\"%s%s%s\" /></a></td></tr>\n",
//                        subDir.getName(),
//                        subDir.getName() + File.separator + subDir.getName().toLowerCase() + ".html",
//                        200,
//                        (int) (200 * ratio),
//                        subDir.getName(),
//                        File.separator,
//                        imagePath));
//            }
//        }
//
//        // saving the index file
//        return String.format("<html>\n<body>\n<table>\n%s\n</table>\n</body>\n</html>", indexFile.toString());
//    }
//
//    /**
//     *
//     * @param file
//     * @return
//     */
//    private String loadProteinInfo(File file) throws IOException {
//        if (file.exists()) {
//            return this.loadFileContent(file);
//        } else {
//            return "";
//        }
//    }
//
//    /**
//     *
//     * @param targetFile
//     * @param data
//     */
//    private void saveTextFile(File targetFile, String data) throws UnsupportedEncodingException {
//        try {
//            Writer writer = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(targetFile), "UTF8"));
//            writer.write(data);
//            writer.close();
//        } catch (UnsupportedEncodingException e) {
//        } catch (IOException e) {
//        }
//    }
//
//    /**
//     *
//     * @param rootDir
//     * @return
//     */
//    private String loadFileContent(File file) throws IOException {
//        StringBuilder fileData = new StringBuilder(1000);
//        BufferedReader reader = new BufferedReader(new FileReader(file.getAbsoluteFile()));
//        char[] buf = new char[1024];
//        int numRead = 0;
//        while ((numRead = reader.read(buf)) != -1) {
//            String readData = String.valueOf(buf, 0, numRead);
//            fileData.append(readData);
//            buf = new char[1024];
//        }
//
//        reader.close();
//        return fileData.toString();
//    }
//
//    /**
//     *
//     * @param clr
//     * @return
//     */
//    private String colorToHTML(Color clr) {
//        return "#" + String.format("%02X%02X%02X", clr.getRed(), clr.getGreen(), clr.getBlue());
//    }
//
//    /**
//     *
//     * @param str
//     * @return
//     */
//    private String textInfoToHTML(String str) {
//        StringBuilder sb = new StringBuilder();
//        sb.append("<table>\n");
//
//        String[] lines = str.split("\n");
//
//        int counter = 0;
//        for (String line : lines) {
//
//            // start of the line
//            sb.append("<tr>");
//
//            String[] data = line.split("\t");
//
//            // cells within
//            if (counter++ == 0) { // header row
//                for (int i = 0; i < data.length - 1; i++) {
//                    String d = data[i];
//                    sb.append("<th style=\"{ text-align: center; width:\"150px\"; }\">").append(d).append("</th>");
//                }
//            } else {
//                String color = data[data.length - 1];
//                for (int i = 0; i < data.length - 1; i++) {
//                    String d = data[i];
//                    sb.append(String.format("<td style=\"{ background-color: %s; text-align: center; width:\"150px\";  }\">", color));
//                    sb.append(d).append("</td>");
//                }
//            }
//
//            // end of the line
//            sb.append("</tr>\n");
//        }
//
//        sb.append("</table>\n");
//
//        return sb.toString();
//    }
//
//    /**
//     *
//     * @param sourceFiles
//     */
//    private List<Structure> openPDBStructure(final File[] sourceFiles) {
//        final List<Structure> structures = new ArrayList<>();
//
//        for (File f : sourceFiles) {
//            try {
//                structures.addAll(pdbsl.loadStructureFile(f));
//            } catch (Exception exc) {
//                System.out.println("   failed to load: " + f.getAbsolutePath());
//            }
//        }
//
//        for (final Structure structure : structures) {
//            // computation of bonds which were not present in the PDB file
//            BondComputation.computeBonds(structure);
//            try {
//                DSSP.computeAllSnapshots(structure);
//            } catch (InterruptedException e) {
//                break;
//            }
//        }
//
//        return structures;
//    }
//
//    /**
//     *
//     * @param cs
//     * @param targetDir
//     * @return
//     */
//    private List<File> takeStrategiesSnapshots(Structure cs, File targetDir) throws InterruptedException, IOException, Exception {
//        List<File> files = new ArrayList<>();
//
//        // deactivation of current rendering strategy
//        this.renderManager.deactivateStructureRenderingType(StructureRenderingType.STRUCTURE_LINES);
//
//        // activation of VDW rendering strategy and storing a set of snapshots
//        File vdwDir = new File(targetDir.getAbsoluteFile() + File.separator + "VDW");
//        vdwDir.mkdir();
//        this.renderManager.activateStructureRenderingType(StructureRenderingType.STRUCTURE_VDW_AO);
//        this.renderManager.refresh();
//        List<File> vdwFiles = this.takeSnapshots(cs, vdwDir, cs.getName() + "_" + "vdw");
//        GifFactory.createGif(vdwFiles, new File(targetDir.getAbsolutePath() + File.separator + cs.getName().toLowerCase() + "_vdw.gif"));
//        this.renderManager.deactivateStructureRenderingType(StructureRenderingType.STRUCTURE_VDW_AO);
//
//        // saves the first snap into structure root directory
//        C3AllPDBsTest.copyFile(vdwFiles.get(0), new File(targetDir.getAbsoluteFile() + File.separator + vdwFiles.get(0).getName()));
//
//        // activation of Cartoon rendering strategy and storing a set of snapshots
//        File secondaryDir = new File(targetDir.getAbsoluteFile() + File.separator + "cartoon");
//        secondaryDir.mkdir();
//        this.renderManager.activateStructureRenderingType(StructureRenderingType.STRUCTURE_CARTOON);
//        this.renderManager.refresh();
//        List<File> secondaryFiles = this.takeSnapshots(cs, secondaryDir, cs.getName() + "_" + "cartoon");
//        GifFactory.createGif(secondaryFiles, new File(targetDir.getAbsolutePath() + File.separator + cs.getName().toLowerCase() + "_cartoon.gif"));
//        this.renderManager.deactivateStructureRenderingType(StructureRenderingType.STRUCTURE_CARTOON);
//
//        this.renderManager.activateStructureRenderingType(StructureRenderingType.STRUCTURE_LINES);
//        this.renderManager.refresh();
//
//        return files;
//    }
//
//    /**
//     *
//     * @param targetDir
//     * @return
//     */
//    private List<File> takeSnapshots(Structure cs, File targetDir, String prefix) throws InterruptedException {
//        Camera camera = dm.getCamera(DisplayType.DEFAULT);
//
//        List<Float> snapsPos = new ArrayList<>();
//        int pointsCount = 16;
//        float cx = 0, cy = 0, radius = 10;
//        float angle = (float) ((2 * Math.PI) / pointsCount);
//
//        int width = 500;
//        int height = (width * tc.getSize().height) / tc.getSize().width;
//
//        List<File> snapshots = new ArrayList<>();
//        for (int i = 0; i < pointsCount; i++) {
//            camera.addHorizontalAngle(angle);
//            camera.computeFromAngles();
//            this.renderManager.fitCameraOnStructure(cs);
//            camera.moveForward(13);
//
//            File snap = new File(targetDir.getAbsoluteFile() + File.separator + prefix.toLowerCase() + "_" + i + ".png");
//            snapshots.add(snap);
//
//            renderManager.requestScreenshot(snap, "png", width, height);
//
//            renderManager.refresh();
//        }
//
//        // time for system to save all snapshots
//        Thread.sleep(2000);
//
//        renderManager.resetScene();
//
//        return snapshots;
//    }
//
//    /**
//     *
//     * @param filename
//     * @return
//     */
//    private List<String> getPDBCodesFromIdxFile(File idxFile) {
//        // author.idx z PDB Protein Databank
//        // IDCODE; AUTHOR
//        // 3UBK ; (EFI) ENZYME FUNCTION INITIATIVE
//        /*
//         Path path = idxFile.toPath();
//
//         List<String> pdbs = new ArrayList<String>();
//         try {
//         BufferedReader reader = Files.newBufferedReader(path, Charset.defaultCharset());
//
//         String line = null;
//         while ((line = reader.readLine()) != null) {
//         if (line.contains(" ;")) {
//         String[] sep = line.split(" ;");
//
//         pdbs.add(sep[0].replace(" ", ""));
//         }
//         }
//         } catch (Exception exc) {
//         }
//
//         return pdbs;
//         */
//        return null;
//    }
//
//    /**
//     *
//     * @param pdbCode
//     */
//    private File downloadStructure(String pdbCode, File targetDir) {
//        PDBStructureLoader pdbLoader = new PDBStructureLoader();
//        File pdbFile = null;
//
//        // try to download PDB - if it fails, then skip to another PDB
//        try {
//            pdbFile = pdbLoader.downloadStructureFile(pdbCode.toLowerCase(), targetDir.getAbsolutePath());
//        } catch (Exception ex) {
//            System.out.println("FAILED to download structure: " + pdbCode);
//            return null;
//        }
//
//        return pdbFile;
//    }
//
//    /**
//     * Copy all necessary files for HTML transport.
//     *
//     * @param sourceDir
//     * @param targetDir
//     */
//    private void prepareExportFolder(File sourceDir, File targetDir) throws IOException {
//        // index HTML file
//        File indexHTML = new File(sourceDir.getAbsoluteFile() + File.separator + "index.html");
//        File targetFile = new File(targetDir.getAbsoluteFile() + File.separator + "index.html");
//        C3AllPDBsTest.copyFile(indexHTML, targetFile);
//
//        // all files in subdirectories
//        for (File subDir : sourceDir.listFiles()) {
//            if (!subDir.isDirectory()) {
//                continue;
//            }
//
//            File targetSubDir = new File(targetDir.getAbsoluteFile() + File.separator + subDir.getName());
//
//            if (!targetSubDir.exists()) {
//                targetSubDir.mkdir();
//            }
//
//            for (File file : subDir.listFiles()) {
//                if (file.isDirectory()) {
//                    continue;
//                }
//
//                C3AllPDBsTest.copyFile(file, new File(targetSubDir.getAbsoluteFile() + File.separator + file.getName()));
//            }
//        }
//    }
//
//    /**
//     *
//     * @param source
//     * @param dest
//     * @throws IOException
//     */
//    public static void copyFile(File source, File dest) throws IOException {
//        if (!dest.exists()) {
//            dest.createNewFile();
//        }
//        InputStream in = null;
//        OutputStream out = null;
//        try {
//            in = new FileInputStream(source);
//            out = new FileOutputStream(dest);
//
//            // Transfer bytes from in to out
//            byte[] buf = new byte[1024];
//            int len;
//            while ((len = in.read(buf)) > 0) {
//                out.write(buf, 0, len);
//            }
//        } finally {
//            if (in != null) {
//                in.close();
//            }
//            if (out != null) {
//                out.close();
//            }
//        }
//    }
}
