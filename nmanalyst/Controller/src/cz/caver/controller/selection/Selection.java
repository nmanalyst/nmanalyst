package cz.caver.controller.selection;

import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import com.caversoft.sites.Site;
import java.util.Collection;

/**
 * Selection. Contains and manages selected structure elements. <<interface>>
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 */
public interface Selection {

    /**
     * Adds a structure element into selection set, saves parents into
     * appropriate paths. Optimizes the selection set e.g. if all subelements
     * from an element are selected, then the element is marked as selected and
     * its subelements are marked as deselected (spatial optimization).
     *
     * @param element structure element to be added to selection
     */
    void select(StructureElement element);

    void select(Collection<? extends StructureElement> elements);

    /**
     * Selects all elements.
     */
    void selectAll();

    /**
     * Deselects given structure element and restores optimization (see
     * select()).
     *
     * @param element
     */
    void deselect(StructureElement element);

    void deselect(Collection<? extends StructureElement> elements);

    /**
     * Removes all the elements from the selection -> deselects all selected
     * elements.
     */
    void deselectAll();

    /**
     * Inverts the selection.
     */
    void invert();

    /**
     * Checks whether given structure element is selected.
     *
     * @param element structure element to be checked for selection
     * @return true if the structure element is selected, false otherwise or
     * parameter is null
     */
    boolean isSelected(StructureElement element);

    /**
     * Gets all atoms in the selection.
     *
     * @return list of selected atoms
     */
    Collection<Atom> getAtoms();

    /**
     * Gets all residues in the selection.
     *
     * @return list of selected residues
     */
    Collection<Residue> getResidues();

    /**
     * Gets all chains in the selection.
     *
     * @return list of selected chains
     */
    Collection<Chain> getChains();

    /**
     * Converts the selection to a site (creates a new site from selected
     * elements).
     *
     * @param relatedStructure structure which the active site belongs to
     * 
     * @return new site
     */
    Site toSite(Structure relatedStructure);
    
    /**
     * Converts selection to structures. (creates new structures from selected
     * elements).
     *
     * @return new structures formed from selected elements
     */
    //Set<Structure> toStructures();
}
