package cz.caver.nma.model;

import com.caversoft.structure.Structure;
import com.caversoft.structure.chemistry.ResidueType;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import cz.caver.nma.NMAController;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import org.openide.modules.InstalledFileLocator;
import org.openide.util.Lookup;

/**
 *
 * @author Guest
 */
public class NMAs implements Comparable<NMAs> {

    private int id;
    private SortedSet<NMA> nmas_ = new TreeSet<NMA>();
    private ArrayList<NMA> list = null;
    private File modesFile;
    private ArrayList<Double> eigenvalues;
    private List<String> aaLetters;
    private final ModeType type;
    private List<String> computedForChainList = new ArrayList<>();
    private Universe universe;
    private final ArrayList<AbstractMap.SimpleEntry<ResidueType, Double>> residueMassMap = new ArrayList();
    private final NMAController nmaController = Lookup.getDefault().lookup(NMAController.class);
    private final List<Double> residueMassList = new ArrayList<>();
    private final Map<ResidueKey, Double> residueMassHashMap = new HashMap<>();
    private final NMAResult nmaResult;

    private volatile boolean massDataLoaded = false;

    // Class to def Modes
    public NMAs(int id, NMAResult nmaRes, ModeType modeType) throws IncompleteDataException {
        this.id = id;
        this.eigenvalues = new ArrayList<>();
        this.modesFile = null;
        this.aaLetters = new ArrayList<>();
        this.type = modeType;
        this.universe = new Universe();
        this.nmaResult = nmaRes;
    }

    public int filter(int n) {
        int out = nmas_.size() - n;
        if (out < 0) {
            out = 0;
        }

        nmas_.clear();
        list = null;

        return out;
    }

    public void add(NMA t) {
        if (nmas_.contains(t)) {
            Logger.getLogger(NMAs.class.getName()).log(Level.WARNING,
                    "NMA {0} already exists.", t.getNumber());
        }
        nmas_.add(t);
        list = null;
    }

    public void addAll(List<NMA> t) {
        if (t == null || t.isEmpty()) {
            return;
        }

        // For maximum performance with large datasets
        if (nmas_.isEmpty()) {
            // If the set is empty, we can add all without checking
            nmas_.addAll(t);
            list = null;
            return;
        }

        // For better performance, we'll collect duplicates first
        // then log them all at once, rather than checking each individually
        List<NMA> duplicates = null;
        int addedCount = 0;

        // Use bulk operation for better performance
        for (NMA nma : t) {
            if (!nmas_.add(nma)) {
                // Only create the list if we actually have duplicates
                if (duplicates == null) {
                    duplicates = new ArrayList<>();
                }
                duplicates.add(nma);
            } else {
                addedCount++;
            }
        }

        // Log duplicates if any (single log operation is more efficient)
        if (duplicates != null && !duplicates.isEmpty()) {
            if (duplicates.size() == 1) {
                Logger.getLogger(NMAs.class.getName()).log(Level.WARNING,
                        "NMA {0} already exists.", duplicates.get(0).getNumber());
            } else {
                // For multiple duplicates, create a summary message
                StringBuilder sb = new StringBuilder("NMAs already exist: ");
                for (int i = 0; i < Math.min(10, duplicates.size()); i++) {
                    if (i > 0) {
                        sb.append(", ");
                    }
                    sb.append(duplicates.get(i).getNumber());
                }
                if (duplicates.size() > 10) {
                    sb.append(" and ").append(duplicates.size() - 10).append(" more");
                }
                Logger.getLogger(NMAs.class.getName()).log(Level.WARNING, sb.toString());
            }
        }

        // Invalidate cached list only if we actually added something
        if (addedCount > 0) {
            list = null;
        }
    }

    public int size() {
        return nmas_.size();
    }

    public boolean isEmpty() {
        return nmas_.isEmpty();
    }

    public List<NMA> getNMAList() {
        if (list == null) {
            list = new ArrayList<>(nmas_);
        }
        return list;
    }

    public void setEigenvalues(ArrayList<Double> eigenvalues) {
        this.eigenvalues = eigenvalues;
    }

    public int getEigenvaluesLen() {
        if (this.eigenvalues != null) {
            return this.eigenvalues.size();
        } else {
            return 0;
        }
    }

    public ArrayList<Double> getEigenvalues() {
        return this.eigenvalues;
    }

    public int getAminoAcidsLen() {
        if (this.aaLetters != null) {
            return this.aaLetters.size();
        } else {
            return 0;
        }
    }

    public void setAaLetters(List<String> aaLetters) {
        this.aaLetters = aaLetters;
    }

    public List<String> getAaLetters() {
        return this.aaLetters;
    }

    public List<String> getChainsFromAa() {
        String newChar = this.aaLetters.get(0).split("\\.")[0];
        List<String> charList = new ArrayList<>();
        charList.add(newChar);
        this.aaLetters.stream().map((item) -> item.split("\\.")[0]).filter((first) -> (!first.equals(newChar))).forEachOrdered((first) -> {
            charList.add(first);
        });
        return charList;
    }

    public void setAaAddedItem(String item) {
        this.aaLetters.add(item);
    }

    public int getId() {
        return this.id;
    }

    public ModeType getType() {
        return this.type;
    }

    public Universe getUniverse() {
        return this.universe;
    }

    public File getModesFile() {
        return modesFile;
    }

    public void setModesFile(File modesFile) {
        this.modesFile = modesFile;
    }

    /**
     * Resolves the residue mass-data directory ("data/residues"). Prefers the copy bundled in the
     * application cluster (NMA/release/data/residues -&gt; cluster) via {@link InstalledFileLocator},
     * which is working-directory independent and therefore resolves in the frozen build; falls back
     * to the historical suite-root location (cz.caver.nma/Data/residues) for source/dev runs.
     */
    public static File resolveResiduesDir() {
        File located = InstalledFileLocator.getDefault().locate("data/residues/alanine", "cz.caver.nma", false);
        if (located != null && located.getParentFile() != null && located.getParentFile().isDirectory()) {
            return located.getParentFile();
        }
        // Fallback: working-directory-relative source-tree path (dev checkout).
        File currentDirectory = new File("");
        String myPath = currentDirectory.getAbsolutePath();
        List<String> myPathList = new LinkedList<>(Arrays.asList(myPath.split(Pattern.quote(File.separator))));
        if (!myPathList.get(myPathList.size() - 1).equals("caver_analyst")) {
            myPathList.remove(myPathList.size() - 1);
        }
        myPathList.add("cz.caver.nma");
        myPath = String.join(File.separator, myPathList);
        File dir = new File(myPath + File.separator + "Data" + File.separator + "residues");
        if (dir.isDirectory()) {
            return dir;
        }
        return new File(myPath + File.separator + "data" + File.separator + "residues");
    }

    public void loadMassesDataFromFile() throws FileNotFoundException, IOException {
        File dir = resolveResiduesDir();
        File[] directoryListing = dir.listFiles();
        int fileCpt = 0;
        if (directoryListing != null) {
            // the nodes of these modes: of the chains they were computed for, else the residues their vectors stand on
            Structure structure = this.getNMAResult().getStructure();
            List<String> chains = getComputedForChainList();
            List<Residue> nodes = new ArrayList<>();
            if (chains != null && !chains.isEmpty()) {
                nodes = NetworkNodes.nodeResidues(structure, chains);
            } else if (list != null && !list.isEmpty() && list.get(0).getModeAtomMap() != null) {
                for (Atom atom : list.get(0).getModeAtomMap().keySet()) {
                    if (!nodes.contains(atom.getResidue())) {
                        nodes.add(atom.getResidue());
                    }
                }
                nodes.sort(null);
            }
            for (Residue res : nodes) {
                for (File child : directoryListing) {
                    // Do something with child
                    if (res.getType().getName().toLowerCase().replaceAll(" ", "_").equals(child.getName())) {
                        try (BufferedReader br = new BufferedReader(new FileReader(child))) {
                            String line;
                            while ((line = br.readLine()) != null) {
                                // process the line.
                                if (line.startsWith("mass")) {
                                    Double sub = Double.parseDouble(line.replaceAll("[^0-9?!\\.]", ""));
                                    //residueMassMap.add(new AbstractMap.SimpleEntry(res.getType(), sub));
                                    residueMassList.add(sub);
                                    residueMassHashMap.put(new ResidueKey(res), sub);
                                    fileCpt += 1;
                                }
                            }
                        }
                    }
                }
                if (fileCpt == 0) {
                    Logger.getLogger(NMAs.class.getName()).severe(res.toString());
                }
                fileCpt = 0;
            }
        } else {
            // dir is not a directory.
            // Checking dir.isDirectory() not be sufficient to avoid race conditions
        }
    }

    public List<Double> getResidueMassList() {
        return this.residueMassList;
    }

    public Double getMassForResidue(Residue residue) {
        return residueMassHashMap.get(new ResidueKey(residue));
    }

    public Map<ResidueKey, Double> getResidueMassHashMap() {
        return residueMassHashMap;
    }

    public ArrayList<Double> omegaSqToLambda(ArrayList<Double> omegaSq) {
        ArrayList<Double> lambda = new ArrayList<>();
        for (Double omgsq : omegaSq) {
            lambda.add(Math.sqrt(Math.abs(omgsq)) / (2 * Math.PI));
        }
        return lambda;
    }

    public NMAResult getNMAResult() {
        return this.nmaResult;
    }

    public List<String> getComputedForChainList() {
        return computedForChainList;
    }

    public void setComputedForChainList(List<String> computedForChainList) {
        this.computedForChainList = computedForChainList;
    }

    @Override
    public int hashCode() {
        int hash = 5;
        hash = 89 * hash + this.id;
        return hash;
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == null) {
            return false;
        }
        if (getClass() != obj.getClass()) {
            return false;
        }

        final NMAs other = (NMAs) obj;

        return this.eigenvalues.equals(other.eigenvalues)
                && this.aaLetters.equals(other.aaLetters)
                && this.type == other.type
                && this.computedForChainList.equals(other.computedForChainList);

    }

    @Override
    public int compareTo(NMAs o) {
        return Integer.compare(id, o.id);
    }
}
