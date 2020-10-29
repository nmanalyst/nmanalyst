package com.caversoft.caverapi.caver3.api;

import chemistry.Atom;
import chemistry.AtomRadii;
import chemistry.PeriodicTable;
import chemistry.Residue;
import chemistry.ResidueId;
import com.caversoft.structure.chemistry.Chemistry;
import caver.api.AtomFactory;
import java.util.ArrayList;
import java.util.List;
import java.util.SortedSet;
import java.util.TreeSet;
import javax.vecmath.Vector3f;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author Adam Jurcik
 */
public class AnalystToCaver3Convertor {

    private static PeriodicTable periodicTable = null;
    private static AtomRadii atomRadii = null;

    public static void setPeriodicTable(PeriodicTable pt) {
        AnalystToCaver3Convertor.periodicTable = pt;
    }

    public static void setAtomRadii(AtomRadii ar) {
        AnalystToCaver3Convertor.atomRadii = ar;
    }

    /**
     * *
     *
     * @param c3Res
     * @return
     */
    public static Residue convert(com.caversoft.structure.primary.Residue residue, SortedSet<Atom> customAtoms) {
        Residue res;

        if (customAtoms != null) {
            res = new Residue(createResidueId(residue), residue.getIdentifier(), customAtoms);
        } else {
            SortedSet<Atom> set = new TreeSet<>();
            set.addAll(convert(residue.getAtoms()));
            res = new Residue(createResidueId(residue), residue.getIdentifier(), set);
        }

        return res;
    }

    /**
     *
     * @param a
     * @param position
     * @return
     */
    public static Atom convert(com.caversoft.structure.primary.Atom a, Vector3f p) {
        ResidueId rId = createResidueId(a.getResidue());

        if (Character.isWhitespace(rId.getInsertionCode())) {
            rId = createResidueId(a.getResidue());
        }

        // xjurc: atomRadii are null, unless radii.txt are put to caver3/bin dir
        return new AtomFactory(periodicTable, atomRadii).createAtom(
                a.getName(),
                rId,
                Chemistry.getAtomType(a.getElement()).getIdentifier(),
                a.getResidue().getIdentifier(),
                a.getSerialNumber(),
                p.x,
                p.y,
                p.z,
                a.getTemperatureFactor());
    }

    /**
     *
     * @param a
     * @return
     */
    public static Atom convert(com.caversoft.structure.primary.Atom a) {
        Vector3f p = a.getPosition();

        return convert(a, p);
    }

    /**
     * *
     *
     * @param c3At
     * @return
     */
    public static List<Atom> convert(List<com.caversoft.structure.primary.Atom> atoms) {
        List<Atom> c3Atoms = new ArrayList<>();
        
        for (com.caversoft.structure.primary.Atom a : atoms) {
            c3Atoms.add(convert(a));
        }
        
        return c3Atoms;
    }

    /**
     *
     * @param res
     * @return
     */
    public static ResidueId createResidueId(com.caversoft.structure.primary.Residue res) {
//        ChainId cId = createChainId(res);
        String resIdef = Integer.toString(res.getSequenceNumber());
        char insertionCode = res.getInsertionCode();
        if (insertionCode == 0) {
            // xjurc: fix for structures without insertion codes, e.g., from PQR
            insertionCode = ResidueId.EMPTY_INSERTION_CODE;
        }
        return new ResidueId(res.getChain().getIdentifier().charAt(0) /*cId*/, resIdef, insertionCode);
    }

    /**
     *
     * @param res
     * @return
     */
//    public static ChainId createChainId(com.caversoft.structure.primary.Residue res) {        
//        ChainId c3ChId = new ChainId(res.getChain().getIdentifier());
//
//        return c3ChId;
//    }
    
}
