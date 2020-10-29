package cz.caver.renderer.filter;

import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.controller.StructureModificationListener;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Bond;
import com.caversoft.structure.primary.Chain;
import cz.caver.renderer.RenderingRefresher;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;

/**
 * Manages structure filters in order to quickly show/hide atoms of a structure
 * while not removing them.
 * <p>
 * TODO non-filtered atoms/bonds can be also cached.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@ServiceProvider(service = StructureFilterManager.class)
public class StructureFilterManager implements StructureListener, StructureModificationListener {
    
    /**
     * Structure filters.
     */
    private Map<Structure, Set<AtomFilter>> filters = new HashMap<>();
    /**
     * Cached filtered atoms.
     */
    private Map<Structure, Set<Atom>> filteredAtomsCache = new HashMap<>();
    /**
     * Listeners.
     */
    private List<StructureFilterListener> listeners = new ArrayList<>();

    public StructureFilterManager() {
        StructureController sc = Lookup.getDefault().lookup(StructureController.class);
        sc.addStructureListener(this);
        sc.addStructureModificationListener(this);
        // add filters for previously added structures
        for (Structure s : sc.getStructures()) {
            filters.put(s, EnumSet.noneOf(AtomFilter.class));
        }
    }
    
    public boolean isFilterEnabled(Structure structure, AtomFilter filter) {
        return filters.get(structure).contains(filter);
    }
    
    public void setFilterEnabled(Structure structure, AtomFilter filter, boolean enabled) {
        Set<AtomFilter> sf = filters.get(structure);
        int oldSize = sf.size();
        if (enabled) {
            sf.add(filter);
        } else {
            sf.remove(filter);
        }
        if (oldSize != sf.size()) { // this is ok as long as one filter is manipulated at a time
            clearFilteredAtomsCache(structure);
            fireFiltersChanged(structure);
        }
        RenderingRefresher.requestRefresh();
    }
    
    public List<Atom> filterAtoms(Structure structure) {
        return filterAtoms(structure, structure.getAtoms());
    }
    
    public List<Atom> filterAtoms(Structure structure, Collection<Atom> atoms) {
        Set<Atom> filtered = getFilteredAtoms(structure);
        
        return atoms.stream()
                .filter(a -> !filtered.contains(a))
                .collect(Collectors.toList());
    }
    
    /**
     * Filters bonds in the structure. Order of chains <b>is</b> retained.
     * 
     * @param structure
     * 
     * @return 
     */
    public Map<Chain, Set<Bond>> filterBonds(Structure structure) {
        Set<Atom> filtered = getFilteredAtoms(structure);
        
        Map<Chain, Set<Bond>> bonds = new LinkedHashMap<>();
        for (Chain ch : structure.getChains()) {
            Set<Bond> chb = new LinkedHashSet<>();
            for (Bond b : ch.getBonds()) {
                if (!filtered.contains(b.getFirstAtom()) && !filtered.contains(b.getSecondAtom())) {
                    chb.add(b);
                }
            }
            bonds.put(ch, chb);
        }
        
        return bonds;
    }

    /**
     * Filters a subset of bonds from the structure. Order of bonds <b>is not</b>
     * retained.
     * 
     * @param structure
     * @param bonds
     * 
     * @return 
     */
    public Set<Bond> filterBonds(Structure structure, Set<Bond> bonds) {
        Set<Atom> filtered = getFilteredAtoms(structure);
        
        return bonds.stream()
                .filter(b -> !filtered.contains(b.getFirstAtom()) && !filtered.contains(b.getSecondAtom()))
                .collect(Collectors.toSet());
    }
    
    public Set<Atom> getFilteredAtoms(Structure structure) {
        Set<Atom> filtered = filteredAtomsCache.get(structure);
        if (filtered != null) {
            // return cached
            return filtered;
        }
        
        // compute and cache
        filtered = new HashSet<>();
        for (AtomFilter f : filters.get(structure)) {
            structure.getAtoms().stream()
                    .filter(f)
                    .forEach(filtered::add);
        }
        filteredAtomsCache.put(structure, filtered);
        
        return filtered;
    }
    
    public void addFilterListener(StructureFilterListener l) {
        listeners.add(l);
    }
    
    public void removeFilterListener(StructureFilterListener l) {
        listeners.remove(l);
    }
    
    /**
     * Clears filtered atoms cache.
     */
    private void clearFilteredAtomsCache(Structure structure) {
        filteredAtomsCache.remove(structure);
    }
    
    private void fireFiltersChanged(Structure structure) {
        for (StructureFilterListener l : listeners) {
            l.structureFiltersChanged(structure);
        }
    }
    
    @Override
    public void structureAdded(StructureEvent e) {
        filters.put(e.getStructure(), EnumSet.noneOf(AtomFilter.class));
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        filters.remove(e.getStructure());
        clearFilteredAtomsCache(e.getStructure());
    }

    @Override
    public void structureChanged(StructureEvent e) {
        // nothing
    }

    @Override
    public void structureElementsAdded(Structure structure, List<? extends StructureElement> addedElements) {
        clearFilteredAtomsCache(structure);
    }

    @Override
    public void structureElementsRemoved(Structure structure, List<? extends StructureElement> removedElements) {
        clearFilteredAtomsCache(structure);
    }
    
}
