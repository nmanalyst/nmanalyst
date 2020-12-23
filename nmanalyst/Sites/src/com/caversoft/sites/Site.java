package com.caversoft.sites;

import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;

/**
 * Representation of a site of interest inside structure.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class Site implements Comparable<Site>, Cloneable {

    private SiteController siteController = Lookup.getDefault().lookup(SiteController.class);
    /**
     * Internal ID of the site. Unique within structure.
     */
    private int id;
    /**
     * External ID within a database (for example CSA)
     */
    private int externalId;
    /**
     * Type of the site.
     */
    private SiteType type;
    /**
     * Source of origin of the site (PDB source file, CSA, Uniprot...).
     */
    private SiteSource source;
    /**
     * Name of the site (original name in source).
     */
    private String name;
    /**
     * Related structure.
     */
    //TODO ControlalbleStructure & final
    private Structure structure;
    /**
     * List of atoms forming the site.
     */
    private List<Atom> atoms;
    /**
     * List of residues forming the site.
     */
    private List<Residue> residues;
    /**
     * Position coordinates of the site.
     */
    private Vector3f position;

    /**
     * Creates a new empty site.
     *
     * @param structure related structure
     * @param source
     */
    //TODO name & siteType
    public Site(Structure structure, /*String name, SiteType type, */ SiteSource source) {
        this.id = siteController.generateSiteId(structure);
        this.externalId = -1;
        //this.name = name;
        //this.type = type;
        this.source = source;
        this.structure = structure;
        atoms = new ArrayList<>();
        residues = new ArrayList<>();
        position = new Vector3f(0.0f, 0.0f, 0.0f);
    }

    /**
     * Creates a copy of the site (for custom modifications)
     *
     * @param site
     */
    @Deprecated
    public Site(Site site) {
        this.id = site.getId();
        this.externalId = site.getExternalId();
        this.source = site.getSource();
        this.structure = site.getStructure();
        this.atoms = new ArrayList<>(site.getAtoms());
        this.residues = new ArrayList<>(site.getResidues());
        this.position = new Vector3f(site.getPosition());
    }

    /**
     * Gets the ID of this site.
     *
     * @return ID of the site
     */
    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public SiteType getType() {
        return type;
    }

    public SiteSource getSource() {
        return source;
    }

    public int getExternalId() {
        return externalId;
    }

    public void setExternalId(int id) {
        this.externalId = id;
    }

    //TODO ControlalbleStructure
    public Structure getStructure() {
        return structure;
    }

    /**
     * Gets the atoms forming the site.
     *
     * @return atoms defining the site
     */
    public List<Atom> getAtoms() {
        return atoms;
    }

    /**
     * Gets serial numbers of atoms forming the site.
     *
     * @return serial numbers of atoms defining the site
     */
    public Set<Integer> getAtomsSerialNumbers() {
        Set<Integer> atomsSerialNumbers = new HashSet<>();

        for (Atom atom : atoms) {
            atomsSerialNumbers.add(atom.getSerialNumber());
        }

        return atomsSerialNumbers;
    }

    public void setAtoms(List<Atom> atoms) {
        this.atoms = atoms;
    }

    /**
     * Adds an atom to thie site definition.
     *
     * @param atom atom to be added
     */
    public void addAtom(Atom atom) {
        atoms.add(atom);
    }

    public void removeAtom(Atom atom) {
        atoms.remove(atom);
    }

    /**
     * Gets the residues forming the site.
     *
     * @return residues defining the site
     */
    public List<Residue> getResidues() {
        return residues;
    }

    /**
     * Gets sequence identifiers od residues forming the site.
     *
     * @return defining residues' of the site sequence identifiers
     */
    public Set<String> getResiduesSequenceIdefs() {
        Set<String> resCodes = new HashSet<>();

        for (Residue resid : this.residues) {
            resCodes.add(resid.getChainSequenceIdef()); // Integer.toString(resid.getSequenceNumber()));
        }

        return resCodes;
    }

    public void setResidues(List<Residue> residues) {
        this.residues = residues;
    }

    /**
     * Adds a residue to the site definition.
     *
     * @param residue residue to be added
     */
    public void addResidue(Residue residue) {
        residues.add(residue);
    }

    public void removeResidue(Residue residue) {
        residues.remove(residue);
    }

    /**
     * Adds structure elements - items defining the site.
     *
     * @param items
     */
    public void addItems(List<? extends StructureElement> items) {
        for (StructureElement element : items) {
            if (element instanceof Atom) {
                atoms.add((Atom) element);
            }
            if (element instanceof Residue) {
                residues.add((Residue) element);
            }
        }
    }

    /**
     * Removes all items defining the site.
     */
    public void removeItems() {
        atoms.clear();
        residues.clear();
    }

    /**
     * States whether the site has no defining items.
     *
     * @return true if the site has any defining items, false otherwise.
     */
    public boolean isEmpty() {
        return atoms.isEmpty() && residues.isEmpty();
    }

    public Vector3f getPosition() {
        return position;
    }

    public void setPosition(Vector3f position) {
        this.position = position;
    }

    /**
     * Computes coordinates of the center point of the site in current snapshot.
     *
     * @return the computed position
     */
    public Vector3f calculatePosition() {
        return calculatePosition(structure.getCurrentKeyFrameSafe());
    }

    /**
     * Computes coordinates of the center point of the site in the specified
     * snapshot.
     *
     * @param snapshotId given number of snapshot of the related structure
     * @return the computed position
     */
    public Vector3f calculatePosition(int snapshotId) {
        if (!isEmpty()) {
            // atoms defining the site are gathered
            List<Atom> definingAtoms = new ArrayList<>();
            for (Residue residue : residues) {
                definingAtoms.addAll(residue.getAtoms());
            }
            definingAtoms.addAll(atoms);

            // center point is calculated
            if (!definingAtoms.isEmpty()) {
                int n = 0;
                float x = 0, y = 0, z = 0;
                for (Atom atom : definingAtoms) {
                    Vector3f atomPosition = atom.getPosition(snapshotId);
                    x += atomPosition.x;
                    y += atomPosition.y;
                    z += atomPosition.z;
                    n++;
                }
                // average position of all atoms in the residues
                position = new Vector3f(x / n, y / n, z / n);
            } else {
                position = new Vector3f(0f, 0f, 0f);
            }
        }
        return position;
    }

    public String getPositionDescription() {
        return "[" + String.format(Locale.US, "%.3f", position.x) + ", " + String.format(Locale.US, "%.3f", position.y) + ", " + String.format(Locale.US, "%.3f", position.z) + "]";
    }

    public String getDefiningItemsDescription() {
        String desc = "";
        if (!residues.isEmpty() || !atoms.isEmpty()) {
            desc += "(";
            for (Residue residue : residues) {
                desc += residue + " " + residue.getChain().getIdentifier() + ", ";
            }
            for (Atom atom : atoms) {
                desc += atom + ", ";
            }
            desc = desc.substring(0, desc.length() - 2) + ")";
        } else {
            return null;
        }
        return desc;
    }

    public String getDescription() {
        if (getDefiningItemsDescription() == null) {
            return getPositionDescription();
        }
        return getDefiningItemsDescription();
    }

    @Override
    public String toString() {
        if (atoms.isEmpty() && residues.isEmpty()) {
            return "Custom starting point #" + id;
        }
        return "Site #" + (externalId > -1 ? externalId : id) + " (" + source + ")";
    }

    @Override
    public Site clone() {
        try {
            Site bs = (Site) super.clone();
//            bs.id = siteController.generateSiteId(bs.structure);
            bs.atoms = new ArrayList<>(this.atoms);
            bs.residues = new ArrayList<>(this.residues);
            bs.position = new Vector3f(this.position);
            return bs;
        } catch (CloneNotSupportedException ex) {
            return null;
        }
    }

    @Override
    public int compareTo(Site o) {
        if (this.getSource() == o.getSource()) {
            if (this.externalId > -1 && o.externalId > -1) {
                return this.externalId - o.externalId;
            }
        }

        return this.id - o.id;
    }

    @Override
    public int hashCode() {
        int hash = 7;
        hash = 71 * hash + this.id;
        hash = 71 * hash + Objects.hashCode(this.structure);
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

        final Site other = (Site) obj;

        if (!this.structure.equals(other.structure)) {
            return false;
        }

        if (this.source == other.getSource()) {
            if (this.externalId > -1 && other.externalId > -1) {
                return this.externalId == other.externalId;
            }
        }

        return this.id == other.id;
    }
    
}
