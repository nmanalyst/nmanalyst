package cz.caver.nma.model;

import caver.Clock;
import com.caversoft.caverapi.caver3.api.IncompleteDataException;
import com.caversoft.structure.chemistry.ResidueType;
import com.caversoft.structure.primary.Residue;
import cz.caver.nma.NMAController;
import cz.caver.nma.compnma.api.CompnmaSettings;
import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.io.ObjectInputStream;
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
import org.openide.util.Lookup;

/**
 *
 * @author Guest
 */
public class NMAs implements Comparable<NMAs> {

    private int id;
    private SortedSet<NMA> nmas_ = new TreeSet<NMA>();
    private transient CompnmaSettings cs_;
    private File modesFile;
    private ArrayList<Double> eigenvalues;
    private List<String> aaLetters;
    private final ModeType type;
    private List<String> computedForChainList = new ArrayList<>();
    private Universe universe;
    private ArrayList<AbstractMap.SimpleEntry<ResidueType, Double>> residueMassMap = new ArrayList();
    private final NMAController nmaController = Lookup.getDefault().lookup(NMAController.class);
    private List<Double> residueMassList = new ArrayList<>();
    private Map<Residue, Double> residueMassHashMap = new HashMap<>();
    private final NMAResult nmaResult;

    // Class to def Modes
    public NMAs(NMAResult nmaRes, ModeType modeType) throws IncompleteDataException {
        this.id = System.identityHashCode(this);
        this.eigenvalues = new ArrayList<>();
        this.modesFile = null;
        this.aaLetters = new ArrayList<>();
        this.type = modeType;
        this.universe = new Universe();
        this.nmaResult = nmaRes;
    }

    public static NMAs create(File file, CompnmaSettings cs)
            throws IOException {

        Clock.start("loading NMAs");
        ObjectInputStream ois = new ObjectInputStream(
                new BufferedInputStream(
                        new FileInputStream(file)));
        Object o;
        try {
            o = ois.readObject();
            ois.close();
            NMAs ts = (NMAs) o;

            for (NMA t : ts.nmas_) {
                t.setCalculationSettings(cs);
                if (cs.swap()) {
//                    t.deleteEdges();
                }
            }
            Clock.stop("loading NMAs");
            ts.cs_ = cs;
            return ts;
        } catch (ClassNotFoundException e) {
            throw new RuntimeException(e);
        }
    }

    public int filter(int n) {
        int out = nmas_.size() - n;
        if (out < 0) {
            out = 0;
        }
        NMA[] ts = nmas_.toArray(new NMA[nmas_.size()]);
//        Arrays.sort(ts, new NMACostComparator());
        nmas_.clear();
        for (int i = 0; i < Math.min(n, ts.length); i++) {
//            add(ts[i]);
        }
        return out;
    }

    public void add(NMA t) {
        if (nmas_.contains(t)) {
            Logger.getLogger("caver").log(Level.WARNING,
                    "NMA {0} already exists.", t.getNumber());
        }
        nmas_.add(t);
    }

    public int size() {
        return nmas_.size();
    }

    public boolean isEmpty() {
        return nmas_.isEmpty();
    }

    public List<NMA> getNMAList() {
        return new ArrayList<>(nmas_);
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

    public void getMassesData() throws FileNotFoundException, IOException {
//        String myDir = System.getProperty("user.dir");
        File currentDirectory = new File("");
        String myPath = currentDirectory.getAbsolutePath();
        List<String> myPathList = new LinkedList<>(Arrays.asList(myPath.split(Pattern.quote(File.separator))));
        if (!myPathList.get(myPathList.size() - 1).equals("caver_analyst")) {
            myPathList.remove(myPathList.size() - 1);
        }
        myPathList.add("cz.caver.nma");
        myPath = String.join(File.separator, myPathList);
        File dir = new File(myPath + File.separator + "Data" + File.separator + "residues");
        File[] directoryListing = dir.listFiles();
        int fileCpt = 0;
        if (directoryListing != null) {
            for (Residue res : this.getNMAResult().getStructure().getAminoAcidResidues()) {
                for (File child : directoryListing) {
                    // Do something with child
                    if (res.getType().getName().toLowerCase().replaceAll(" ", "_").equals(child.getName())) {
                        try (BufferedReader br = new BufferedReader(new FileReader(child))) {
                            String line;
                            while ((line = br.readLine()) != null) {
                                // process the line.
                                if (line.startsWith("mass")) {
                                    Double sub = Double.parseDouble(line.replaceAll("[^0-9?!\\.]", ""));
                                    residueMassMap.add(new AbstractMap.SimpleEntry(res.getType(), sub));
                                    residueMassList.add(sub);
                                    residueMassHashMap.put(res, sub);
                                    fileCpt += 1;
                                }
                            }
                        }
                    }
                }
                if (fileCpt == 0) {
                    System.err.printf(res.toString());
                }
                fileCpt = 0;
            }
        } else {
            // dir is not a directory.
            // Checking dir.isDirectory() not be sufficient to avoid race conditions
        }
    }

    public ArrayList<AbstractMap.SimpleEntry<ResidueType, Double>> getResidueMassMap() {
        return this.residueMassMap;
    }

    public List<Double> getResidueMassList() {
        return this.residueMassList;
    }

    public Map<Residue, Double> getResidueMassHashMap() {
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
