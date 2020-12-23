package com.caversoft.structure.primary;

import com.caversoft.color.Color;
import com.caversoft.structure.AbstractStructureElement;
import com.caversoft.structure.Structure;
import com.caversoft.structure.chemistry.AmberAminoAcids;
import com.caversoft.structure.chemistry.AtomType;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.chemistry.ResidueType;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.color.StructureColorProfile;
import com.caversoft.structure.color.StructureColoringGroup;
import java.util.Arrays;
import java.util.Collections;
import java.util.Set;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.openide.util.Lookup;

/**
 * Representation of a single atom in the structure.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author <a href="mailto:author25@nmanalyst.invalid">Barbora Kozlíková</a>
 */
public class Atom extends AbstractStructureElement implements Comparable<Atom> {

    /**
     * Atom ID (may not start from 1 and contain voids).
     */
    private int serialNumber;
    /**
     * Atom element's atomic number.
     */
    private byte element;
    /**
     * Atom identification string (e.g. PDB name).
     */
    private String name;
    /**
     * Atom alternate location indicator. (0 if unknown, default)
     */
    private char alternateLocation = 0;
    /**
     * Atom occupancy (usual value 1.00).
     */
    private float occupancy;
    /**
     * Atom B-factor (temperature factor). When undefined, value is -1.0
     */
    private float temperatureFactor;
    /**
     * Atom segment ID.
     */
    private char[] segmentID;
    /**
     * Atom charge (PDB, optional).
     */
    private String charge;
    /**
     * Atom partial charge.
     */
    private float partialCharge;
    /**
     * Atom hetero flag.
     */
    private boolean hetero;
    /**
     * Atom C-alhpa flag.
     */
    private boolean alphaCarbon;
    /**
     * Atom's custom radii. If not set, leave it NULL and radii from DataModel will be used..
     */
    private Float customRadius = null;
    /**
     * Residue, to which the atom belongs.
     */
    private Residue residue;

    /**
     * Creates an empty atom.
     */
    public Atom() {
        serialNumber = 0;
        element = 0;
        name = "";
        occupancy = 0;
        // temperature factor is set as undefined
        temperatureFactor = -1f;
        segmentID = new char[4];
        charge = "";
        partialCharge = 0f;
        hetero = false;
        alphaCarbon = false;
    }

    /**
     * Factory method to create copy of an atom with new parent.
     *
     * @param other atom to copied
     * @param residue parent of the new atom
     * @return copy of atom with new parent
     */
    public static Atom newInstance(Atom other, Residue residue) {
        Atom atom = new Atom();
        atom.id = other.id;
        atom.residue = residue;
        atom.serialNumber = other.serialNumber;
        atom.element = other.element;
        atom.name = other.name; // Arrays.copyOf(other.name, other.name.length);
        atom.alternateLocation = other.alternateLocation;
        atom.occupancy = other.occupancy;
        atom.temperatureFactor = other.temperatureFactor;
        atom.segmentID = Arrays.copyOf(other.segmentID, other.segmentID.length);
        atom.charge = other.charge; // Arrays.copyOf(other.charge, other.charge.length);
        atom.hetero = other.hetero;
        atom.alphaCarbon = other.alphaCarbon;
        return atom;
    }

    public int getSerialNumber() {
        return serialNumber;
    }

    public void setSerialNumber(int serialNumber) {
        this.serialNumber = serialNumber;
    }

    /**
     * Gets atom element's atomic number.
     *
     * @return atom element's atomic number.
     */
    public byte getElement() {
        return element;
    }

    public void setElement(byte element) {
        if (element != 0) {
            this.element = element;
        }
    }

    public AtomType getType() {
        return Chemistry.getAtomType(element);
    }

    /**
     * Gets the atom's identification string (e.g. PDB name).
     *
     * @return atom's identification string
     */
    public String getName() {
        return this.name;
    }

    /**
     * Sets the atom's identification string.
     *
     * @param name specified identification string (e.g. PDB name)
     */
    public void setName(String name) {
        this.name = name.trim();
    }

    public char getAlternateLocation() {
        return alternateLocation;
    }

    public void setAlternateLocation(char alternateLocation) {
        this.alternateLocation = alternateLocation;
    }

    public float getOccupancy() {
        return occupancy;
    }

    public void setOccupancy(float occupancy) {
        this.occupancy = occupancy;
    }

    public float getTemperatureFactor() {
        return temperatureFactor;
    }

    public void setTemperatureFactor(float temperatureFactor) {
        this.temperatureFactor = temperatureFactor;
    }

    public String getSegmentID() {
        return (String.valueOf(segmentID[0]) + segmentID[1] + segmentID[2] + segmentID[3]).trim();
    }

    public void setSegmentID(String segID) {
        for (int i = 0; i < segID.length(); i++) {
            this.segmentID[i] = segID.charAt(i);
        }
    }

    public String getCharge() {
        return charge;
    }

    public void setCharge(String charge) {
        this.charge = charge.trim();
    }

    /**
     * Returns partial charge of the atom.
     *
     * @return partial charge of the atom if it is set, 0 otherwise since it is
     *   a default value
     * 
     * @deprecated very rought partial charge estimation, use
     *   {@link com.caversoft.structure.chemistry.AmberAminoAcids#getCharge}
     *   instead
     */
    @Deprecated
    public float getPartialCharge() {
        return partialCharge;
    }

    /**
     * Sets the partial charge of the atom. Use -1.0f for undefined.
     *
     * @param partialCharge
     */
    public void setPartialCharge(float partialCharge) {
        this.partialCharge = partialCharge;

        if (residue != null) {
            getStructure().setMinMaxPartialCharge(partialCharge);
        }
    }

    public Float getCustomRadius() {
        return this.customRadius;
    }

    public void setCustomRadius(float value) {
        this.customRadius = value;
    }

    /**
     * Indicates whether atom is a Hetero atom.
     *
     * @return true if atom is a Hetero atom, false otherwise
     */
    public boolean isHetero() {
        return hetero;
    }

    public void setHetero(boolean hetero) {
        this.hetero = hetero;
    }

    /**
     * Returns whether the atom is a hydrogen.
     *
     * @return {@code true} if atom is a hydrogen, {@code false} otherwise
     */
    public boolean isHydrogen() {
        return (element == 1);
    }

    /**
     * Returns whether the atom is a carbon.
     *
     * @return {@code true} if atom is a carbon, {@code false} otherwise
     */
    public boolean isCarbon() {
        return (element == 6);
    }
    
    /**
     * Returns whether the atom is an oxygen.
     *
     * @return {@code true} if atom is an oxygen, {@code false} otherwise
     */
    public boolean isOxygen() {
        return (element == 8);
    }

    /**
     * Indicates whether atom is an Alpha Carbon.
     *
     * @return true if atom is an Alpha Carbon, false otherwise
     */
    public boolean isAlphaCarbon() {
        return alphaCarbon;
    }

    /**
     * Indicates whether an atom is an donor.
     *
     * @return true if atom is an donor
     */
    public boolean isDonor() {
        if (this.getResidue() != null && this.getResidue().getType() != null && this.residue.getType().getDonors() != null && this.residue.getType().getDonors().contains(this.getName())) {
            return true;
        } else {
            return false;
        }
    }

    /**
     * Indicates whether an atom is an acceptor.
     *
     * @return true if atom is an acceptor
     */
    public boolean isAcceptor() {
        if (this.getResidue() != null && this.getResidue().getType() != null && this.residue.getType().getAcceptors() != null && this.residue.getType().getAcceptors().contains(this.getName())) {
            return true;
        } else {
            return false;
        }
    }

    /**
     * Sets the Alpha Carbon indicator flag.
     *
     * @param isAlphaCarbon
     */
    public void setAlphaCarbon(boolean isAlphaCarbon) {
        if (isCarbon()) {
            this.alphaCarbon = isAlphaCarbon;
        } else {
            throw new IllegalStateException("Cannot set as aplha carbon, atom is not a carbon!");
        }
    }

    /**
     * Gets the residue to which the atom belongs.
     *
     * @return residue to which atom belongs
     */
    public Residue getResidue() {
        return residue;
    }

    public void setResidue(Residue residue) {
        this.residue = residue;
    }

    /**
     * Gets the chain to which the atom belongs.
     *
     * @return chain to which atom belongs
     */
    public Chain getChain() {
        return getResidue().getChain();
    }

    /**
     * Gets the structure to which the atom belongs.
     *
     * @return structure to which atom belongs
     */
    @Override
    public Structure getStructure() {
        return getChain().getStructure();
    }

    /**
     * Adds a bond for this atom.
     *
     * @param bond given bond
     */
    public void addBond(Bond bond) {
        getChain().addBond(bond);
    }

    /**
     * Gets set of all bonds of the atom.
     *
     * @return Unmodifiable set of all bonds in atom
     */
    public Set<Bond> getBonds() {
        return Collections.unmodifiableSet(getChain().getBonds(this));
    }

    /**
     * Determines, if atom has any bonds.
     *
     * @return true if atom has any bonds, false otherwise
     */
    public boolean hasBonds() {
        return getChain().hasBonds(this);
    }

    /**
     * Determines, if atom is bonded to given atom.
     *
     * @param atom
     * @return true if bond between this atom and given atom exists, false otherwise
     */
    public boolean hasBondTo(Atom atom) {
        return (getChain().getBond(this, atom) != null);
    }

    /**
     * Gets set of all hydrogen bonds of the atom.
     *
     * @return unmodifiable set of all hydrogen bonds in atom
     */
    public Set<Bond> getHydrogenBonds() {
        return Collections.unmodifiableSet(getStructure().getHydrogenBonds(this));
    }

    /**
     * Determines, if atom has any hydrogen bonds.
     *
     * @return true if atom has any bonds, false otherwise
     */
    public boolean hasHydrogenBonds() {
        return getStructure().hasHydrogenBonds(this);
    }

    /**
     * Determines, if atom is bonded to given atom by hydrogen bond.
     *
     * @param atom
     * @return true if hydrogen bond between this atom and given atom exists, false otherwise
     */
    public boolean hasHydrogenBondTo(Atom atom) {
        return (getStructure().getHydrogenBond(this, atom) != null);
    }

    /**
     * Updates atom position.
     *
     * @param position New atom positon
     */
    public void setPosition(Vector3f position) {
        getStructure().setAtomPosition(this, 0, position);
    }

    /**
     * Updates atom position in given snapshot.
     *
     * @param snapshotId
     * @param position New atom positon
     */
    public void setPosition(int snapshotId, Vector3f position) {
        getStructure().setAtomPosition(this, snapshotId, position);
    }

    /**
     * Returns the atom's position in given snapshot.
     *
     * @param snapshotId snapshot in which the atom position is required
     * @return Vector3f position of the atom in snapshot
     */
    public Vector3f getPosition(int snapshotId) {
        return getStructure().getAtomPosition(this, snapshotId);
    }

    /**
     * Returns the atom's position in first snapshot.
     *
     * @return Vector3f position of the atom in the first snapshot
     */
    public Vector3f getFirstSnapshotPosition() {
        return getStructure().getAtomPosition(this, 0);
    }

    /**
     * Returns the atom's position in current snapshot.
     *
     * @return Vector3f position of the atom in snapshot
     */
    public Vector3f getPosition() {
        return getStructure().getAtomPosition(this);
    }

    /**
     * Assembles tooltip information about the atom.
     *
     * @return tooltip string or <b>null</b> when color profile is not available
     */
    public String getToolTipText() {
        StructureColorController colorController = Lookup.getDefault().lookup(StructureColorController.class);
        StructureColorProfile colorProfile =
                (StructureColorProfile) colorController.getColorProfile(StructureColoringGroup.ATOMS_AND_BONDS, getStructure());

        if (colorProfile == null) {
            // color profile probably not loaded yet
            return null;
        }

        StringBuilder toolTipText = new StringBuilder();
        toolTipText.append("<html>");
        
        // atom
        Color atomColor = colorProfile.getColor(this);
        toolTipText.append("<div style='margin-top: 3px; padding: 1px; height: 20px; background-color: rgb(")
                .append(atomColor.getRed()).append(",").append(atomColor.getGreen()).append(",").append(atomColor.getBlue()).append(");");
        if ((Color.pythDist(atomColor, Color.BLACK)
                < 280) && (atomColor.getGreen() < 180)) {
            toolTipText.append("color: WHITE;");
        }
        toolTipText.append("'><b>").append(serialNumber).append(" ").append(getName()).append("</b> (")
                .append(getType().getIdentifier()).append(", ").append(getType().getName()).append(")");

        // hetatm
        if (isHetero()) {
            toolTipText.append("<i>, Hetatm</i>");
        }
        toolTipText.append("</div><hr>");
        
        // residue
        ResidueType rt = residue.getType();
        String rtName;
        if (rt != null) {
            rtName = " (" + rt.getName() + ")";
        } else {
            rtName = " (Unknown/Ligand)";
        }
        Color resColor = colorProfile.getColor(StructureColorController.getDefault().RESIDUE_COLORING_TYPE, residue.getTypeId());
        toolTipText.append("<p><i>Residue:</i> <span style='padding: 1px; background-color: rgb(")
                .append(resColor.getRed()).append(", ").append(resColor.getGreen()).append(", ").append(resColor.getBlue()).append("); ");
        if ((Color.pythDist(resColor, Color.BLACK)
                < 280) && (resColor.getG() < 180)) {
            toolTipText.append("color: WHITE;");
        }
        toolTipText.append("'><b> ").append(residue.getSequenceNumber()).append(" ").append(residue.getIdentifier()).append("</b>").append(rtName).append("</span><br>");
        
        // structure
        toolTipText.append("<i>Structure:</i> ").append(residue.getStructure().getName()).append("<br>");
        
        // alternate location
        if (alternateLocation != 0) {
            toolTipText.append("<i>Alternate location:</i> ").append(alternateLocation).append("<br>");
        }
        // coordinates
        toolTipText.append("<i>Position coordinates (Å):</i> ").append(getPosition()).append("<br>");
        // occupancy
        toolTipText.append("<i>Occupancy:</i> ").append(occupancy).append("<br>");
        // partial charge
        Float pc = AmberAminoAcids.getDefault().getCharge(this);
        toolTipText.append("<i>Partial charge:</i> ").append(pc != null ? pc : "N/A" /*partialCharge*/).append("<br>");
        // temperature factor
        toolTipText.append("<i>Temperature factor:</i> ").append(temperatureFactor).append("<br>");
        // charge
        if (!getCharge().isEmpty()) {
            toolTipText.append("<i>Charge:</i> ").append(getCharge()).append("<br>");
        }
        // donors & acceptors 
        toolTipText.append("<i>Donors & Acceptors:</i> ");
        if (isAcceptor() || isDonor()) {
            if (isAcceptor() && isDonor()) {
                toolTipText.append("Both");
            } else {
                toolTipText.append(isAcceptor() ? "Acceptor" : "");
                toolTipText.append(isDonor() ? "Donnor" : "");
            }
        } else {
            toolTipText.append("none/unknown");
        }
        toolTipText.append("<br>");
        // segment id
        if (!getSegmentID().isEmpty()) {
            toolTipText.append("<i>Segment ID:</i> ").append(getSegmentID()).append("<br>");
        }
        toolTipText.append("</p></html>");
        
        return toolTipText.toString();
    }

    @Override
    public String toString() {
        return serialNumber + " " + getName();
    }

    /**
     * Indicates whether some other object is an Atom and is equal to this one.
     * An Atom is equal to another one if their's internal IDs are equal.
     *
     * @param obj the reference object with which to compare
     * @return true if the atom's internal ID equals to the given atom's internal ID, false otherwise
     */
    @Override
    public boolean equals(Object obj) {
        if (obj == this) {
            return true;
        }
        if (!(obj instanceof Atom)) {
            return false;
        }
        final Atom atom = (Atom) obj;
//        if (this.id != atom.getId()) {
//            return false;
//        }
//        return getResidue().equals(atom.getResidue());
        return id == atom.id;
    }

    /**
     * <b>Warning</b>, the equals() and hashCode() contract is satisfied only
     * when <code>serialNumber</code> and <code>name</code> fields are not
     * mutated. The problem with <code>id</code> is that it is changed when
     * atoms before the atom are removed from their structure.
     * 
     * @return hash code
     */
    @Override
    public int hashCode() {
        int hash = 5;
        hash = 29 * hash + serialNumber;
        hash = 29 * hash + name.hashCode();
//        hash = 29 * hash + id;
        return hash;
    }

    public Vector4f toVector4f() {
        Vector3f pos = getPosition();
        return new Vector4f(pos.x, pos.y, pos.z, getType().getVDWRadius());
    }

    @Override
    public int compareTo(Atom o) {
//        if (!this.getResidue().equals(o.getResidue())) {
//            return this.getResidue().compareTo(o.getResidue());
//        }
//        return Integer.compare(id, o.id);
        int oid = o.id;
        return (id < oid) ? -1 : ((id == oid) ? 0 : 1); // performance optimization
    }
    
}
