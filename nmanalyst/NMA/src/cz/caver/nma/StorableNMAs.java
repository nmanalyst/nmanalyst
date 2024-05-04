/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma;

import com.caversoft.structure.chemistry.ResidueType;
import com.caversoft.structure.primary.Residue;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.nma.model.ModeType;
import cz.caver.nma.model.NMAs;
import cz.caver.workspace.annotation.WorkspaceType;
import java.io.File;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.SortedSet;
import java.util.TreeSet;

/**
 *
 * @author Pierre
 */
@WorkspaceType(uuid = "18f4c12f-f962-41f2-bc38-6ee904067072",
        fieldOrder = {"storableNmas", "modesFile", "eigenvalues", "aaLetters", "modeType",
            "computedForChainList", "residueMassMap", "residueMassList", "residueMassHashMap",
            "storableNmaResult"})
public class StorableNMAs {

    @XStreamAlias("storableNmas")
    public SortedSet<StorableNMA> storableNmas;

    @XStreamAlias("modesFile")
    public File modesFile;

    @XStreamAlias("eigenvalues")
    ArrayList<Double> eigenvalues;

    @XStreamAlias("aaLetters")
    public List<String> aaLetters;

    @XStreamAlias("modeType")
    public ModeType modeType;

    @XStreamAlias("computedForChainList")
    public List<String> computedForChainList;

    @XStreamAlias("residueMassMap")
    public ArrayList<AbstractMap.SimpleEntry<ResidueType, Double>> residueMassMap;

    @XStreamAlias("residueMassList")
    public List<Double> residueMassList;

    @XStreamAlias("residueMassHashMap")
    public Map<Residue, Double> residueMassHashMap;

    @XStreamAlias("storableNmaResult")
    public StorableNMAResult storableNmaResult;

    public StorableNMAs(NMAs nmas, StorableNMAResult storableNMAResult) {
        storableNmas = new TreeSet<>();
        modesFile = nmas.getModesFile();
        eigenvalues = nmas.getEigenvalues();
        aaLetters = nmas.getAaLetters();
        modeType = nmas.getType();
        computedForChainList = nmas.getComputedForChainList();
        residueMassMap = nmas.getResidueMassMap();
        residueMassList = nmas.getResidueMassList();
        residueMassHashMap = nmas.getResidueMassHashMap();
        storableNmaResult = storableNMAResult;
    }
}
