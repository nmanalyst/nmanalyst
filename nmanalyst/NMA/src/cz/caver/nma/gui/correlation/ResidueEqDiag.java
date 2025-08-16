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
    public static void compare(String label, Residue r1, Residue r2) {
        System.out.println("[EQDIAG] " + label);
        System.out.println("  r1: " + pretty(r1));
        System.out.println("  r2: " + pretty(r2));
        System.out.println("  equals: " + safeEquals(r1, r2));
        System.out.println("  hash1 : " + safeHash(r1));
        System.out.println("  hash2 : " + safeHash(r2));
        System.out.flush();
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