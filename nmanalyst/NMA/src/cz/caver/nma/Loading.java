package cz.caver.nma;

import com.caversoft.caverapi.caver3.api.IncompleteDataException;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import cz.caver.nma.gui.GUIState;
import cz.caver.nma.model.ModeType;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.NMAs;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.ListIterator;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Collectors;
import org.openide.util.Lookup;

/**
 *
 * @author Guest
 */
public class Loading implements AutoCloseable {

    private static Log log = new Log(Loading.class);
    private final NMAController nmaController = Lookup.getDefault().lookup(NMAController.class);
    /**
     * Input.
     */
    private BufferedReader in;
    NMAResult nmaResult;
    private ArrayList<NMA> modeList = new ArrayList<>();
    Structure struct;
    private File file;

    public Loading(File file, Structure struct) throws IncompleteDataException, FileNotFoundException {
        this.file = file;
        this.in = new BufferedReader(new FileReader(file));
        this.nmaResult = new NMAResult(nmaController.generateNMAResultId(), struct);
        this.nmaResult.setNMAs(new NMAs(this.nmaResult, ModeType.WEBNMA));
        this.struct = struct;
        if (!nmaController.getActiveModeFileStructMap().values().contains(struct)) {
            nmaController.getActiveModeFileStructMap().put(new AbstractMap.SimpleEntry(file.hashCode(), file), struct);
        }
        //nmaController.addActiveNMAResult(struct, nmaResult);
    }

    public static void readAaLine(File file, Structure struct) throws IOException, InterruptedException, IncompleteDataException {
        BufferedReader in = new BufferedReader(new FileReader(file));
        if (in == null) {
            throw new IllegalStateException("Reader was closed");
        }
        String newline = "\n";
        String returnLine = "\r\n";
        String modeLine;
        String previousLine = new String();

        Boolean isModesLines = false;
        String regex = "^(-?[0-9]+.[0-9]+ )+(-?[0-9]+.[0-9]+)";
        String regexAa = "^([A-Z].[A-Z][a-z]{2}[0-9]*+\\s)([A-Z].[A-Z][a-z]{2}[0-9]*+\\s)*+([A-Z].[A-Z][a-z]{2}[0-9]*+)$";
        String regexAa2 = "^([A-Z].[A-Z][A-Z]{2}[0-9]*+\\s)([A-Z].[A-Z][A-Z]{2}[0-9]*+\\s)*+([A-Z].[A-Z][A-Z]{2}[0-9]*+)$";
        while ((modeLine = in.readLine()) != null) {
            while (!isModesLines && modeLine != null) {
                previousLine = modeLine;
                if (!modeLine.startsWith(newline) && !modeLine.startsWith(returnLine)) {
                    // line containing all eigenvalues
                    Pattern pattern;
                    Matcher matcher = null;
                    try {
                        pattern = Pattern.compile(regex, 0);
                    } catch (PatternSyntaxException ex) {
                        throw new java.io.IOException("Loaded with wrong mode file!");
                    }
                    try {
                        matcher = pattern.matcher(modeLine.trim());
                    } catch (Exception ex) {
                        throw new java.io.IOException("Loaded with wrong mode file!");
                    }
                    if (matcher.matches()) {
                    } else {
                        // line containing all amino acids used  
                        Pattern patternAa;
                        Matcher matcherAa;
                        try {
                            patternAa = Pattern.compile(regexAa, 0);
                        } catch (PatternSyntaxException ex) {
                            throw new java.io.IOException("Loaded with wrong mode file!");
                        }
                        try {
                            matcherAa = patternAa.matcher(modeLine.trim());
                        } catch (Exception ex) {
                            throw new java.io.IOException("Loaded with wrong mode file!");
                        }
                        try {
                            matcherAa.matches();
                        } catch (java.lang.StackOverflowError ex) {
                            throw new StackOverflowError(ex.getMessage());
                        }
                        if (matcherAa.matches()) {
                            processAaLine(file, modeLine.trim(), struct);
                            isModesLines = true;
                        } else {
                            // Try for capitalized residue codes (from webnma3)
                            Pattern patternAa2;
                            Matcher matcherAa2;
                            try {
                                patternAa2 = Pattern.compile(regexAa2, 0);
                            } catch (PatternSyntaxException ex) {
                                throw new java.io.IOException("Loaded with wrong mode file!");
                            }
                            try {
                                matcherAa2 = patternAa2.matcher(modeLine.trim());
                            } catch (Exception ex) {
                                throw new java.io.IOException("Loaded with wrong mode file!");
                            }
                            if (matcherAa2.matches()) {
                                processAaLine(file, modeLine.trim(), struct);
                                isModesLines = true;
                            }
                        }
                    }
                }
                modeLine = in.readLine();
            }
        }
    }

    public NMAs readMMTKModes() throws IOException, InterruptedException,
            IncompleteDataException, ExecutionException, StackOverflowError {
        if (in == null) {
            throw new IllegalStateException("Reader was closed");
        }
        String newline = "\n";
        String returnLine = "\r\n";
        String modeLine;
        String previousLine = new String();
        int num_line = 0;
        int line_cpt = 0;
        Boolean isModesLines = false;
        String regex = "^(-?[0-9]+.[0-9]+ )+(-?[0-9]+.[0-9]+)";
        String regexAa = "^([A-Z].[A-Z][a-z]{2}[0-9]*+\\s)([A-Z].[A-Z][a-z]{2}[0-9]*+\\s)*+([A-Z].[A-Z][a-z]{2}[0-9]*+)$";
        String regexAa2 = "^([A-Z].[A-Z][A-Z]{2}[0-9]*+\\s)([A-Z].[A-Z][A-Z]{2}[0-9]*+\\s)*+([A-Z].[A-Z][A-Z]{2}[0-9]*+)$";
        while ((modeLine = in.readLine()) != null) {
            // check for cancellation
            if (Thread.interrupted()) {
                throw new InterruptedException();
            }
//            // check srtucture names
//            if (allLinecpt == 0) {
//                String pdbid = modeLine.substring(27, 31);
//                if (!pdbid.toLowerCase().equals(struct.getName().toLowerCase())) {
//                    int answer = JOptionPane.showConfirmDialog(null,
//                            "The name of the structure used for normal mode calculations doesn't match the one of the selected structure, do you want to proceed?",
//                            "Proceed?",
//                            JOptionPane.YES_NO_OPTION,
//                            JOptionPane.QUESTION_MESSAGE);
//                    if (answer == JOptionPane.YES_OPTION) {
//                        assert true;
//                    } else {
//                        return null;
//                    }
//                }
//            }
//            allLinecpt++;

            while (!isModesLines && modeLine != null) {
                previousLine = modeLine;
                if (!modeLine.startsWith(newline) && !modeLine.startsWith(returnLine)) {
                    // line containing all eigenvalues
                    Pattern pattern;
                    Matcher matcher = null;
                    try {
                        pattern = Pattern.compile(regex, 0);
                    } catch (PatternSyntaxException ex) {
                        throw new java.io.IOException("Loaded with wrong mode file!");
                    }
                    try {
                        matcher = pattern.matcher(modeLine.trim());
                    } catch (Exception ex) {
                        throw new java.io.IOException("Loaded with wrong mode file!");
                    }
                    if (matcher.matches()) {
                        processEigenvalueLine(modeLine.trim());
                        nmaResult.getNMAs().setModesFile(this.file);
                        nmaController.setNmaListByStruct(struct, modeList);
                    } else {
                        // line containing all amino acids used  
                        Pattern patternAa;
                        Matcher matcherAa;
                        try {
                            patternAa = Pattern.compile(regexAa, 0);
                        } catch (PatternSyntaxException ex) {
                            throw new java.io.IOException("Loaded with wrong mode file!");
                        }
                        try {
                            matcherAa = patternAa.matcher(modeLine.trim());
                        } catch (Exception ex) {
                            throw new java.io.IOException("Loaded with wrong mode file!");
                        }
                        try {
                            matcherAa.matches();
                        } catch (java.lang.StackOverflowError ex) {
                            throw new StackOverflowError(ex.getMessage());
                        }
                        if (matcherAa.matches()) {
                            processAaLine(modeLine.trim());
                            isModesLines = true;
                        } else {
                            // Try for capitalized residue codes (from webnma3)
                            Pattern patternAa2;
                            Matcher matcherAa2;
                            try {
                                patternAa2 = Pattern.compile(regexAa2, 0);
                            } catch (PatternSyntaxException ex) {
                                throw new java.io.IOException("Loaded with wrong mode file!");
                            }
                            try {
                                matcherAa2 = patternAa2.matcher(modeLine.trim());
                            } catch (Exception ex) {
                                throw new java.io.IOException("Loaded with wrong mode file!");
                            }
                            if (matcherAa2.matches()) {
                                processAaLine(modeLine.trim());
                                isModesLines = true;
                            }
                        }
                    }
                }
                modeLine = in.readLine();
            }
            // lines containing modes values
            line_cpt += 1;
            num_line += 1;
            if (modeLine != null) {
                if (!modeLine.isEmpty()) {
                    if (nmaResult.getNMAs().getNMAList().get(0).getModeArraySize() == 0) {
                        Throwable ex = new java.lang.IllegalArgumentException("Error in mode loading!");
                        throw new ExecutionException(ex);
                    } else {
                        if (modeLine.trim().split("\\s+").length == nmaResult.getNMAs().getEigenvaluesLen()) {
                            List<String> modeLineList = Arrays.asList(modeLine.trim().split("\\s+"));

                            // Change 03072018: From meeting with Jan. Parsing Mmtk mode file
                            switch (num_line) {
                                case 1:
                                    // set X for the objects Vec3f
                                    for (final ListIterator<String> it = modeLineList.listIterator(); it.hasNext();) {
                                        NMA n = nmaResult.getNMAs().getNMAList().get(it.nextIndex());
                                        n.setX((int) ((line_cpt - 1) / 3), Float.parseFloat(it.next()));
                                    }
                                    break;
                                case 2:
                                    for (final ListIterator<String> it = modeLineList.listIterator(); it.hasNext();) {
                                        NMA n = nmaResult.getNMAs().getNMAList().get(it.nextIndex());
                                        n.setY((int) ((line_cpt - 1) / 3), Float.parseFloat(it.next()));
                                    }
                                    break;
                                case 3:
                                    for (final ListIterator<String> it = modeLineList.listIterator(); it.hasNext();) {
                                        NMA n = nmaResult.getNMAs().getNMAList().get(it.nextIndex());
                                        n.setZ((int) ((line_cpt - 1) / 3), Float.parseFloat(it.next()));
                                    }
                                    num_line = 0;
                                    break;
                                default:
                                    break;
                            }
                        }
                    }
                } else {
                    throw new java.lang.IllegalArgumentException("Loaded with emtpy mode file!");
                }
            }
            //else {
            //    throw new java.io.IOException("Loaded with wrong mode file!");
            //}
        }
        return nmaResult.getNMAs();
    }

    // chops a list into non-view sublists of length L
    static <T> List<List<T>> chopped(List<T> list, final int L) {
        List<List<T>> parts = new ArrayList<List<T>>();
        final int N = list.size();
        for (int i = 0; i < N; i += L) {
            parts.add(new ArrayList<T>(
                    list.subList(i, Math.min(N, i + L)))
            );
        }
        return parts;
    }

    private void processEigenvalueLine(String modeLine) throws IncompleteDataException {
        try {
            List<String> modeLineList = Arrays.asList(modeLine.split(" "));

            ArrayList<Double> listEigenval = (ArrayList<Double>) modeLineList
                    .stream()
                    .map(a -> Double.parseDouble(a))
                    .collect(Collectors.toList());
            nmaResult.getNMAs().setEigenvalues(listEigenval);
            for (int cpt = 0; cpt < nmaResult.getNMAs().getEigenvaluesLen(); cpt++) {
                NMA t = new NMA(cpt, nmaResult.getNMAs());
                nmaResult.getNMAs().add(t);
                modeList.add(t);
            }

            // Update the state
            GUIState updatedState = nmaController.getState().withNmaList(modeList);
            nmaController.setState(updatedState);
        } catch (NumberFormatException nfe) {
            log.error(nfe);
        }
    }

    private static void processAaLine(File file, String modeLine, Structure struct) {
        NMAController nmaController = Lookup.getDefault().lookup(NMAController.class);
        try {
            List<String> modeLineList = Arrays.asList(modeLine.split(" "));

            ArrayList<Integer> tempList = new ArrayList<>();
            modeLineList.stream().map((st) -> Integer.parseInt(st.replaceAll("[^0-9]", ""))).forEachOrdered((tst) -> {
                tempList.add(tst);
            });
            List compareList = struct.getAminoAcidResidues().stream().map(r -> r.getSequenceNumber()).collect(Collectors.toList());
            if (!tempList.equals(compareList) && nmaController.getListMissingMap().isEmpty()) {
//                JOptionPane.showMessageDialog(null, "The selected Normal Mode file has the wrong amino acid sequence for the selected structure!",
//                        "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }

            // Set the chains for which the modes have initially been computed
            /*List<String> chainList = nmaResult.getNMAs().getNMAList().get(0).getModeAtomMap().entrySet()
                    .stream().map(x -> x.getKey().getChain().getIdentifier()).collect(Collectors.toList());*/
            List<String> chainList = new ArrayList<>();
            for (String aaletters : modeLineList) {
                String chainStr = aaletters.split("\\.")[0];
                String resSeqNb = aaletters.replaceAll("\\D+", "");
                String resLetters = aaletters.split("\\.")[1].replaceAll("\\d", "");
                chainList.add(chainStr);
            }
            Set<String> set = new HashSet<>(chainList);

            nmaController.getComputedForChainFileListMap().put(file, new ArrayList<>(set));
        } catch (NumberFormatException | NullPointerException nfe) {
            log.error(nfe);
        }
    }

    private void processAaLine(String modeLine) {
        try {
            List<String> modeLineList = Arrays.asList(modeLine.split(" "));
            nmaResult.getNMAs().setAaLetters(modeLineList);

            if (nmaResult.getNMAs().getAminoAcidsLen() != struct.getAminoAcidResidueCount() && nmaController.getListMissingMap().isEmpty()) {
//                JOptionPane.showMessageDialog(null, "The selected Normal Mode file has the wrong amino acid sequence for the selected structure!",
//                        "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
            ArrayList<Integer> tempList = new ArrayList<>();
            modeLineList.stream().map((st) -> Integer.parseInt(st.replaceAll("[^0-9]", ""))).forEachOrdered((tst) -> {
                tempList.add(tst);
            });
            List compareList = struct.getAminoAcidResidues().stream().map(r -> r.getSequenceNumber()).collect(Collectors.toList());
            if (!tempList.equals(compareList) && nmaController.getListMissingMap().isEmpty()) {
//                JOptionPane.showMessageDialog(null, "The selected Normal Mode file has the wrong amino acid sequence for the selected structure!",
//                        "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }

            // Build the Vec3f list for each residue of the mode object
            nmaResult.getNMAs().getNMAList().forEach((mode) -> {
                mode.initModeArray(nmaResult.getNMAs().getAminoAcidsLen());
                mode.initModeAtomMap(nmaResult.getNMAs().getAaLetters());
            });
            // Set the chains for which the modes have initially been computed
            List<String> chainList = nmaResult.getNMAs().getNMAList().get(0).getModeAtomMap().entrySet()
                    .stream().map(x -> x.getKey().getChain().getIdentifier()).collect(Collectors.toList());
            nmaController.setTempComputedForChainListByStruct(struct, chainList);
            Set<String> set = new HashSet<>(nmaController.getTempComputedForChainListByStruct(struct));
            nmaController.getTempComputedForChainListByStruct(struct).clear();
            nmaController.getTempComputedForChainListByStruct(struct).addAll(set);
            nmaController.getComputedForChainFileListMap().put(file, chainList);

            // Update the state
            GUIState updatedState = nmaController.getState().withComputedForChains(chainList);
            nmaController.setState(updatedState);

            this.nmaResult.getNMAs().setComputedForChainList(chainList);
        } catch (NumberFormatException nfe) {
            log.error(nfe);
        }
    }

    @Override
    public void close() throws Exception {
        if (in != null) {
            in.close();
            in = null;
        }
    }

}
