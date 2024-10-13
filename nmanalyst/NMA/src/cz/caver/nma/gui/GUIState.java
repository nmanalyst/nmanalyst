package cz.caver.nma.gui;

import cz.caver.nma.model.NMA;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public class GUIState implements Comparable<GUIState> {

    private final int id;
    private final List<NMA> nmaListSel;
    private final Set<Integer> selectedNmaListSelIndices;
    private final List<String> computedForChains;
    private final List<String> chainCompSelList;
    private final Set<Integer> selectedChainCompSelListIndices;
    private final List<Integer> selectedChainIndices; // chains of chainList for computing trajectories
    private final List<String> chainList;
    private final List<String> chainFluctuationsList;
    private final List<NMA> nmaList;
    private final int modeRangeSliderValueLower;
    private final int modeRangeSliderValueUpper;

    public GUIState() {
        this.id = System.identityHashCode(this);
        this.selectedChainIndices = new ArrayList<>();
        this.selectedNmaListSelIndices = new HashSet<>();
        this.computedForChains = new ArrayList<>();
        this.chainCompSelList = new ArrayList<>();
        this.selectedChainCompSelListIndices = new HashSet<>();
        this.chainList = new ArrayList<>();
        this.chainFluctuationsList = new ArrayList<>();
        this.nmaList = new ArrayList<>();
        this.nmaListSel = new ArrayList<>();
        this.modeRangeSliderValueLower = 0;
        this.modeRangeSliderValueUpper = 0;
    }

    // Deep copy constructor
    public GUIState(GUIState other) {
        this.id = other.id;
        this.selectedChainIndices = new ArrayList<>(other.selectedChainIndices);
        this.selectedNmaListSelIndices = new HashSet<>(other.selectedNmaListSelIndices);
        this.computedForChains = new ArrayList<>(other.computedForChains);
        this.chainCompSelList = new ArrayList<>(other.chainCompSelList);
        this.selectedChainCompSelListIndices = new HashSet<>(other.selectedChainCompSelListIndices);
        this.chainList = new ArrayList<>(other.chainList);
        this.chainFluctuationsList = new ArrayList<>(other.chainFluctuationsList);
        this.nmaList = new ArrayList<>(other.nmaList);
        this.nmaListSel = new ArrayList<>(other.nmaListSel);
        this.modeRangeSliderValueLower = other.modeRangeSliderValueLower;
        this.modeRangeSliderValueUpper = other.modeRangeSliderValueUpper;
    }

    // Private constructor used by with-methods
    private GUIState(
            int id,
            List<Integer> selectedChainIndices,
            Set<Integer> selectedNmaListSelIndices,
            List<String> computedForChains,
            List<String> chainCompSelList,
            Set<Integer> selectedChainCompSelListIndices,
            List<String> chainList,
            List<String> chainFluctuationsList,
            List<NMA> nmaList,
            List<NMA> nmaListSel,
            int modeRangeSliderValueLower,
            int modeRangeSliderValueUpper
    ) {
        this.id = id;
        this.selectedChainIndices = new ArrayList<>(selectedChainIndices);
        this.selectedNmaListSelIndices = new HashSet<>(selectedNmaListSelIndices);
        this.computedForChains = new ArrayList<>(computedForChains);
        this.chainCompSelList = new ArrayList<>(chainCompSelList);
        this.selectedChainCompSelListIndices = new HashSet<>(selectedChainCompSelListIndices);
        this.chainList = new ArrayList<>(chainList);
        this.chainFluctuationsList = new ArrayList<>(chainFluctuationsList);
        this.nmaList = new ArrayList<>(nmaList);
        this.nmaListSel = new ArrayList<>(nmaListSel);
        this.modeRangeSliderValueLower = modeRangeSliderValueLower;
        this.modeRangeSliderValueUpper = modeRangeSliderValueUpper;
    }

    // Getters
    public List<Integer> getSelectedChainIndices() {
        return new ArrayList<>(selectedChainIndices);
    }

    public Set<Integer> getSelectedNmaListSelIndices() {
        return new HashSet<>(selectedNmaListSelIndices);
    }

    public List<String> getComputedForChains() {
        return new ArrayList<>(computedForChains);
    }

    public List<String> getChainCompSelList() {
        return new ArrayList<>(chainCompSelList);
    }

    public List<Integer> getSelectedChainCompSelListIndices() {
        return new ArrayList<>(selectedChainCompSelListIndices);
    }

    public List<String> getChainList() {
        return new ArrayList<>(chainList);
    }

    public List<String> getChainFluctuationsList() {
        return new ArrayList<>(chainFluctuationsList);
    }

    public List<NMA> getNmaList() {
        return new ArrayList<>(nmaList);
    }

    public List<NMA> getNmaListSel() {
        return new ArrayList<>(nmaListSel);
    }

    public int getModeRangeSliderValueLower() {
        return modeRangeSliderValueLower;
    }

    public int getModeRangeSliderValueUpper() {
        return modeRangeSliderValueUpper;
    }

    // With-methods for each field
    public GUIState withSelectedChainIndices(List<Integer> newSelectedChainIndices) {
        return new GUIState(
                this.id,
                newSelectedChainIndices,
                this.selectedNmaListSelIndices,
                this.computedForChains,
                this.chainCompSelList,
                this.selectedChainCompSelListIndices,
                this.chainList,
                this.chainFluctuationsList,
                this.nmaList,
                this.nmaListSel,
                this.modeRangeSliderValueLower,
                this.modeRangeSliderValueUpper
        );
    }

    public GUIState withSelectedNmaListSelIndices(Set<Integer> newSelectedNmaListSelIndices) {
        return new GUIState(
                this.id,
                this.selectedChainIndices,
                newSelectedNmaListSelIndices,
                this.computedForChains,
                this.chainCompSelList,
                this.selectedChainCompSelListIndices,
                this.chainList,
                this.chainFluctuationsList,
                this.nmaList,
                this.nmaListSel,
                this.modeRangeSliderValueLower,
                this.modeRangeSliderValueUpper
        );
    }

    public GUIState withComputedForChains(List<String> newComputedForChains) {
        return new GUIState(
                this.id,
                this.selectedChainIndices,
                this.selectedNmaListSelIndices,
                newComputedForChains,
                this.chainCompSelList,
                this.selectedChainCompSelListIndices,
                this.chainList,
                this.chainFluctuationsList,
                this.nmaList,
                this.nmaListSel,
                this.modeRangeSliderValueLower,
                this.modeRangeSliderValueUpper
        );
    }

    public GUIState withChainCompSelList(List<String> newChainCompSelList) {
        return new GUIState(
                this.id,
                this.selectedChainIndices,
                this.selectedNmaListSelIndices,
                this.computedForChains,
                newChainCompSelList,
                this.selectedChainCompSelListIndices,
                this.chainList,
                this.chainFluctuationsList,
                this.nmaList,
                this.nmaListSel,
                this.modeRangeSliderValueLower,
                this.modeRangeSliderValueUpper
        );
    }

    public GUIState withSelectedChainCompSelListIndices(Set<Integer> newSelectedChainCompSelListIndices) {
        return new GUIState(
                this.id,
                this.selectedChainIndices,
                this.selectedNmaListSelIndices,
                this.computedForChains,
                this.chainCompSelList,
                newSelectedChainCompSelListIndices,
                this.chainList,
                this.chainFluctuationsList,
                this.nmaList,
                this.nmaListSel,
                this.modeRangeSliderValueLower,
                this.modeRangeSliderValueUpper
        );
    }

    public GUIState withChainList(List<String> newChainList) {
        return new GUIState(
                this.id,
                this.selectedChainIndices,
                this.selectedNmaListSelIndices,
                this.computedForChains,
                this.chainCompSelList,
                this.selectedChainCompSelListIndices,
                newChainList,
                this.chainFluctuationsList,
                this.nmaList,
                this.nmaListSel,
                this.modeRangeSliderValueLower,
                this.modeRangeSliderValueUpper
        );
    }

    public GUIState withChainFluctuationsList(List<String> newChainFluctuationsList) {
        return new GUIState(
                this.id,
                this.selectedChainIndices,
                this.selectedNmaListSelIndices,
                this.computedForChains,
                this.chainCompSelList,
                this.selectedChainCompSelListIndices,
                this.chainList,
                newChainFluctuationsList,
                this.nmaList,
                this.nmaListSel,
                this.modeRangeSliderValueLower,
                this.modeRangeSliderValueUpper
        );
    }

    public GUIState withNmaList(List<NMA> newNmaList) {
        return new GUIState(
                this.id,
                this.selectedChainIndices,
                this.selectedNmaListSelIndices,
                this.computedForChains,
                this.chainCompSelList,
                this.selectedChainCompSelListIndices,
                this.chainList,
                this.chainFluctuationsList,
                newNmaList,
                this.nmaListSel,
                this.modeRangeSliderValueLower,
                this.modeRangeSliderValueUpper
        );
    }

    public GUIState withNmaListSel(List<NMA> newNmaListSel) {
        return new GUIState(
                this.id,
                this.selectedChainIndices,
                this.selectedNmaListSelIndices,
                this.computedForChains,
                this.chainCompSelList,
                this.selectedChainCompSelListIndices,
                this.chainList,
                this.chainFluctuationsList,
                this.nmaList,
                newNmaListSel,
                this.modeRangeSliderValueLower,
                this.modeRangeSliderValueUpper
        );
    }

    public GUIState withModeRangeSliderValues(int newLower, int newUpper) {
        return new GUIState(
                this.id,
                this.selectedChainIndices,
                this.selectedNmaListSelIndices,
                this.computedForChains,
                this.chainCompSelList,
                this.selectedChainCompSelListIndices,
                this.chainList,
                this.chainFluctuationsList,
                this.nmaList,
                this.nmaListSel,
                newLower,
                newUpper
        );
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

        final GUIState otherState = (GUIState) obj;

        return Objects.equals(selectedChainIndices, otherState.selectedChainIndices)
                && Objects.equals(selectedNmaListSelIndices, otherState.selectedNmaListSelIndices)
                && Objects.equals(computedForChains, otherState.computedForChains)
                && Objects.equals(chainCompSelList, otherState.chainCompSelList)
                && Objects.equals(selectedChainCompSelListIndices, otherState.selectedChainCompSelListIndices)
                && Objects.equals(chainList, otherState.chainList)
                && Objects.equals(chainFluctuationsList, otherState.chainFluctuationsList)
                && Objects.equals(nmaList, otherState.nmaList)
                && Objects.equals(nmaListSel, otherState.nmaListSel)
                && modeRangeSliderValueLower == otherState.modeRangeSliderValueLower
                && modeRangeSliderValueUpper == otherState.modeRangeSliderValueUpper;
    }

    @Override
    public int compareTo(GUIState o) {
        return Integer.compare(id, o.id);
    }
}
