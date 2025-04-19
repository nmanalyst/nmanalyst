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
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.openide.util.Lookup;

/**
 *
 * @author Guest
 */
public class Loading implements AutoCloseable {

    private static Log log = new Log(Loading.class);

    private static final Pattern EIGENVALUE_PATTERN = Pattern.compile("^(-?[0-9]+\\.[0-9]+ )+(-?[0-9]+\\.[0-9]+)");
    private static final Pattern AA_PATTERN = Pattern.compile("^([A-Z]\\.[A-Z][a-z]{2}[0-9]*+\\s)([A-Z]\\.[A-Z][a-z]{2}[0-9]*+\\s)*+([A-Z]\\.[A-Z][a-z]{2}[0-9]*+)$");
    private static final Pattern AA2_PATTERN = Pattern.compile("^([A-Z]\\.[A-Z][A-Z]{2}[0-9]*+\\s)([A-Z]\\.[A-Z][A-Z]{2}[0-9]*+\\s)*+([A-Z]\\.[A-Z][A-Z]{2}[0-9]*+)$");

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
        this.nmaResult.setNMAs(new NMAs(nmaController.generateNMAsId(), this.nmaResult, ModeType.WEBNMA));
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

        Boolean isModesLines = false;

        while ((modeLine = in.readLine()) != null) {
            while (!isModesLines && modeLine != null) {
                if (!modeLine.startsWith(newline) && !modeLine.startsWith(returnLine)) {
                    // line containing all eigenvalues
                    Matcher matcher = null;
                    try {
                        matcher = EIGENVALUE_PATTERN.matcher(modeLine.trim());
                    } catch (Exception ex) {
                        throw new java.io.IOException("Loaded with wrong mode file!");
                    }
                    if (matcher.matches()) {
                    } else {
                        // line containing all amino acids used  
                        Matcher matcherAa;
                        try {
                            matcherAa = AA_PATTERN.matcher(modeLine.trim());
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
                            Matcher matcherAa2;
                            try {
                                matcherAa2 = AA2_PATTERN.matcher(modeLine.trim());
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

        String modeLine;
        int lineCount = 0;

        while ((modeLine = in.readLine()) != null) {
            if (Thread.interrupted()) {
                throw new InterruptedException();
            }

            lineCount++;
            String trimmed = modeLine.trim();

            if (lineCount == 5) {
                processEigenvalueLine(trimmed);
                nmaResult.getNMAs().setModesFile(this.file);
                nmaController.setNmaListByStruct(struct, modeList);
            } else if (lineCount == 6) {
                processAaLine(trimmed);
            } else if (lineCount >= 7) {
                processModeValues(trimmed, lineCount - 7);
            }
        }

        if (lineCount < 7) {
            throw new IncompleteDataException("File too short: missing mode vectors or header lines");
        }

        nmaController.getMassesDataByStruct(struct);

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
                NMA t = new NMA(nmaController.generateNMAId(), cpt, nmaResult.getNMAs());
                nmaResult.getNMAs().add(t);
                modeList.add(t);
            }

            // Update the state
            GUIState updatedState = nmaController.getGuiStateByStruct(struct).withAllAvailableModeList(modeList);
            nmaController.setGuiStateByStruct(updatedState, struct);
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
            GUIState updatedState = nmaController.getGuiStateByStruct(struct).withComputedForChains(chainList);
            nmaController.setGuiStateByStruct(updatedState, struct);

            this.nmaResult.getNMAs().setComputedForChainList(chainList);
        } catch (NumberFormatException nfe) {
            log.error(nfe);
        }
    }

    private void processModeValues(String modeLine, int lineIndex) throws IncompleteDataException {
        if (modeLine == null || modeLine.isEmpty()) {
            throw new IncompleteDataException("Empty mode line at index " + lineIndex);
        }

        String[] modeValues = modeLine.trim().split("\\s+");
        int modeIndex = lineIndex % 3;
        int atomIndex = lineIndex / 3;

        List<NMA> nmaList = nmaResult.getNMAs().getNMAList();

        if (nmaList == null || nmaList.isEmpty()) {
            throw new IncompleteDataException("No NMA modes initialized before line " + (lineIndex + 7));
        }

        if (modeValues.length != nmaList.size()) {
            throw new IncompleteDataException(
                    "Mismatch at line " + (lineIndex + 7) + ": "
                    + "Expected " + nmaList.size() + " values, but found " + modeValues.length
            );
        }

        for (int i = 0; i < nmaList.size(); i++) {
            float value;
            try {
                value = Float.parseFloat(modeValues[i]);
            } catch (NumberFormatException e) {
                throw new IncompleteDataException(
                        "Invalid float at line " + (lineIndex + 7) + ", column " + i + ": " + modeValues[i]
                );
            }

            NMA n = nmaList.get(i);
            switch (modeIndex) {
                case 0:
                    n.setX(atomIndex, value);
                    break;
                case 1:
                    n.setY(atomIndex, value);
                    break;
                case 2:
                    n.setZ(atomIndex, value);
                    break;
                default:
                    throw new IllegalStateException("Invalid mode index: " + modeIndex);
            }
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
