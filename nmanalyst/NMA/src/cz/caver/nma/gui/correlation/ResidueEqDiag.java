/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma.gui.correlation;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Residue;

/**
 *
 * @author Pierre
 */
public final class ResidueEqDiag {

    private static final com.caversoft.log.Log LOG = new com.caversoft.log.Log(ResidueEqDiag.class);

    public static void compare(String label, Residue r1, Residue r2) {
        LOG.debug("[EQDIAG] " + label);
        LOG.debug("  r1: " + pretty(r1));
        LOG.debug("  r2: " + pretty(r2));
        LOG.debug("  equals: " + safeEquals(r1, r2));
        LOG.debug("  hash1 : " + safeHash(r1));
        LOG.debug("  hash2 : " + safeHash(r2));
    }

    private static boolean safeEquals(Residue a, Residue b) {
        try { return a.equals(b); } catch (Throwable t) { return false; }
    }
    private static int safeHash(Residue a) {
        try { return a.hashCode(); } catch (Throwable t) { return 0; }
    }
    private static String pretty(Residue r) {
        if (r == null) return "null";
        Structure s = r.getStructure();
        String sid = (s == null) ? "null" : (s.getName() + "#" + System.identityHashCode(s));
        return "Struct=" + sid +
               " Chain=" + r.getChainSequenceIdef()+
               " Seq="   + r.getSequenceNumber() +
               " Ins="   + String.valueOf(r.getInsertionCode());
    }
}