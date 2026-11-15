package cz.caver.nma.model;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import javax.vecmath.Vector3f;

/**
 * The nodes of the elastic network: the one place for the rule. A residue is a node when it is in the chosen chains,
 * its name is an amino acid of the residue table, it has a carbon named exactly CA in its preferred alternate location,
 * and it belongs to the polymer: an atom from an ATOM record, or a peptide bond (C to N under 1.8 A) to the residue
 * before or after it in its chain. The node's position is its first such CA, the atom {@link Residue#getAlphaCarbon()}
 * answers; a residue the reader merged from two insertion codes is one node.
 * <p>
 * The class keeps no state: every caller asks it each time.
 */
public final class NetworkNodes {

    /** The longest C to N distance read as a peptide bond, in A. */
    public static final float PEPTIDE_BOND_MAX = 1.8f;

    private NetworkNodes() {
    }

    /**
     * Whether the residue is a node of the network computed for the chains.
     *
     * @param residue the residue
     * @param chains the identifiers of the chosen chains
     * @return true when the residue is a node
     */
    public static boolean isNode(Residue residue, Collection<String> chains) {
        return residue != null && chains != null && residue.getChain() != null
                && chains.contains(residue.getChain().getIdentifier()) && isPolymerResidueWithCa(residue);
    }

    /**
     * The rule without its chain: a residue of the polymer, named as an amino acid, with a CA. A residue that fails it
     * (substrate, heme, water, a modified residue, a residue without a CA) is no node in any chain and is no wall in a
     * deformed frame.
     *
     * @param residue the residue
     * @return true when the residue would be a node if its chain were chosen
     */
    public static boolean isPolymerResidueWithCa(Residue residue) {
        if (residue == null || !residue.isAminoAcid() || nodeCa(residue) == null) {
            return false;
        }
        return isPolymer(residue);
    }

    /**
     * The node's CA: the first carbon named exactly CA among the residue's atoms of its preferred alternate location.
     *
     * @param residue the residue
     * @return the atom, or null when there is none
     */
    public static Atom nodeCa(Residue residue) {
        return named(residue, "CA");
    }

    /**
     * Whether the atom is the CA of a node of the chains.
     *
     * @param atom the atom
     * @param chains the identifiers of the chosen chains
     * @return true when the atom is its residue's node CA and the residue a node
     */
    public static boolean isNodeCa(Atom atom, Collection<String> chains) {
        return isCaName(atom) && atom == nodeCa(atom.getResidue()) && isNode(atom.getResidue(), chains);
    }

    /**
     * Whether the atom is the CA of a residue that passes the rule without its chain.
     *
     * @param atom the atom
     * @return true when the atom is its residue's node CA and the residue of the polymer
     */
    public static boolean isPolymerCa(Atom atom) {
        return isCaName(atom) && atom == nodeCa(atom.getResidue()) && isPolymerResidueWithCa(atom.getResidue());
    }

    /**
     * Whether a side-chain window may take the atom: the node CA of a residue that is a node of the network (a modified
     * residue inside the chain is none); a free residue's atoms, a merged residue's second CA and the atoms a loader flags
     * for "CA" in their name do not.
     *
     * @param atom the atom
     * @return true when the atom is the CA of a network node
     */
    public static boolean isChainCa(Atom atom) {
        return isCaName(atom) && atom == nodeCa(atom.getResidue()) && isPolymerResidueWithCa(atom.getResidue());
    }

    /**
     * The nodes of the chains, in the structure's residue order.
     *
     * @param structure the structure
     * @param chains the identifiers of the chosen chains
     * @return the node residues
     */
    public static List<Residue> nodeResidues(Structure structure, Collection<String> chains) {
        List<Residue> nodes = new ArrayList<>();
        for (Residue residue : structure.getResidues()) {
            if (isNode(residue, chains)) {
                nodes.add(residue);
            }
        }
        return nodes;
    }

    /**
     * The residues the reader merged from two insertion codes: polymer residues with two CA atoms or more. Each is one
     * node, on its first CA.
     *
     * @param structure the structure
     * @return the line to log, or null when there is none
     */
    public static String mergedResiduesLine(Structure structure) {
        List<String> merged = new ArrayList<>();
        for (Residue residue : structure.getResidues()) {
            if (isPolymerResidueWithCa(residue) && countNamed(residue, "CA") > 1) {
                merged.add(name(residue));
            }
        }
        return merged.isEmpty() ? null : "Residues merged from insertion codes, each one node on its first CA, in "
                + structure.getName() + ": " + String.join(", ", merged);
    }

    /**
     * The modified residues of the chains that have a CA and are left out: residues of the polymer whose name is not an
     * amino acid of the residue table.
     *
     * @param structure the structure
     * @param chains the identifiers of the chosen chains
     * @return the line to log, or null when there is none
     */
    public static String modifiedResiduesLine(Structure structure, Collection<String> chains) {
        List<String> modified = new ArrayList<>();
        for (Residue residue : structure.getResidues()) {
            if (residue.getChain() != null && chains.contains(residue.getChain().getIdentifier())
                    && !residue.isAminoAcid() && !residue.isSolvent() && nodeCa(residue) != null && isPolymer(residue)) {
                modified.add(name(residue));
            }
        }
        return modified.isEmpty() ? null : "Modified residues with a CA left out of the network of "
                + structure.getName() + ": " + String.join(", ", modified);
    }

    /**
     * The nodes of the chains with no peptide bond to either neighbour: a free amino acid read by a loader that sets no
     * HETATM flag (mmCIF, PDBx) stays a node, as the rule cannot tell it.
     *
     * @param structure the structure
     * @param chains the identifiers of the chosen chains
     * @return the line to log, or null when there is none
     */
    public static String freeAminoAcidsLine(Structure structure, Collection<String> chains) {
        List<String> free = new ArrayList<>();
        for (Residue residue : structure.getResidues()) {
            if (isNode(residue, chains) && !bondedToANeighbour(residue)) {
                free.add(name(residue));
            }
        }
        return free.isEmpty() ? null : "Nodes with no peptide bond to a neighbour, kept as a free amino acid read without"
                + " HETATM flags would be, in " + structure.getName() + ": " + String.join(", ", free);
    }

    /**
     * The residues of the chains written as HETATM with atoms named N, CA and C that are no node (a modified residue inside
     * a chain, a free amino acid): no mode moves them. Ten are named at most.
     *
     * @param structure the structure
     * @param chains the identifiers of the chosen chains
     * @return the line to log and show, or null when there is none
     */
    public static String hetatmCaResiduesLine(Structure structure, Collection<String> chains) {
        List<String> n = new ArrayList<>();
        structure.getResidues().stream().filter(r -> r.getChain() != null && chains.contains(r.getChain().getIdentifier()) && !isNode(r, chains)
                && r.getAtoms().stream().allMatch(Atom::isHetero) && named(r, "N") != null && named(r, "CA") != null && named(r, "C") != null).forEach(r -> n.add(name(r)));
        return n.isEmpty() ? null : structure.getName() + ": " + n.size() + " HETATM residues with a C-alpha are not part of the elastic network and stay fixed: "
                + String.join(", ", n.subList(0, Math.min(10, n.size()))) + (n.size() > 10 ? " and " + (n.size() - 10) + " more" : "") + ".";
    }

    /** Chain:NAMEnumber, as the log lines name a residue. */
    private static String name(Residue residue) {
        return residue.getChain().getIdentifier() + ":" + residue.getIdentifier() + residue.getSequenceNumber();
    }

    private static boolean isPolymer(Residue residue) {
        for (Atom atom : residue.getAtoms()) {
            if (!atom.isHetero()) {
                return true;
            }
        }
        return bondedToANeighbour(residue);
    }

    private static boolean bondedToANeighbour(Residue residue) {
        if (residue.getChain() == null) {
            return false;
        }
        List<Residue> list = residue.getChain().getResidues();
        int i = list.indexOf(residue);
        return (i > 0 && peptideBond(list.get(i - 1), residue))
                || (i >= 0 && i + 1 < list.size() && peptideBond(residue, list.get(i + 1)));
    }

    private static boolean peptideBond(Residue first, Residue second) {
        Atom c = named(first, "C");
        Atom n = named(second, "N");
        if (c == null || n == null) {
            return false;
        }
        Vector3f d = new Vector3f(c.getPosition(0));
        d.sub(n.getPosition(0));
        return d.length() < PEPTIDE_BOND_MAX;
    }

    private static boolean isCaName(Atom atom) {
        return atom != null && atom.isCarbon() && "CA".equals(atom.getName()) && atom.getResidue() != null;
    }

    private static Atom named(Residue residue, String atomName) {
        for (Atom atom : residue.getAtoms()) {
            if (atomName.equals(atom.getName()) && (!"CA".equals(atomName) || atom.isCarbon())) {
                return atom;
            }
        }
        return null;
    }

    private static int countNamed(Residue residue, String atomName) {
        int count = 0;
        for (Atom atom : residue.getAtoms()) {
            if (atomName.equals(atom.getName()) && atom.isCarbon()) {
                count++;
            }
        }
        return count;
    }
}
