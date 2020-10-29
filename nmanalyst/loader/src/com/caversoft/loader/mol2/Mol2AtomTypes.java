package com.caversoft.loader.mol2;

import com.caversoft.structure.chemistry.AtomType;
import com.caversoft.structure.chemistry.Chemistry;
import java.util.HashMap;
import java.util.Map;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class Mol2AtomTypes {    
    //Code	Definition                                          Code	Definition
    //C.3	carbon sp3                                          H           hydrogen
    //C.2	carbon sp2                                          H.spc	hydrogen in Single Point Charge (SPC) water model
    //C.1	carbon sp                                           H.t3p	hydrogen in Transferable intermolecular Potential (TIP3P) water model
    //C.ar	carbon aromatic                                     LP	lone pair
    //C.cat	carbocation (C+) used only in a guadinium group     Du	dummy atom
    //N.3	nitrogen sp3                                        Du.C	dummy carbon
    //N.2	nitrogen sp2                                        Any	any atom
    //N.1	nitrogen sp                                         Hal	halogen
    //N.ar	nitrogen aromatic                                   Het	heteroatom = N, O, S, P
    //N.am	nitrogen amide                                      Hev	heavy atom (non hydrogen)
    //N.pl3	nitrogen trigonal planar                            Li	lithium
    //N.4	nitrogen sp3 positively charged                     Na	sodium
    //O.3	oxygen sp3                                          Mg	magnesium
    //O.2	oxygen sp2                                          Al	aluminum
    //O.co2	oxygen in carboxylate and phosphate groups          Si	silicon
    //O.spc	oxygen in Single Point Charge (SPC) water model     K	potassium
    //O.t3p	oxygen in Transferable Intermolecular Potential (TIP3P) water model	Ca	calcium
    //S.3	sulfur sp3                                          Cr.th	chromium (tetrahedral)
    //S.2	sulfur sp2                                          Cr.oh	chromium (octahedral)
    //S.O	sulfoxide sulfur                                    Mn	manganese
    //S.O2	sulfone sulfur                                      Fe	iron
    //P.3	phosphorous sp3                                     Co.oh	cobalt (octahedral)
    //F         fluorine                                            Cu	copper
    //Cl	chlorine                                            Zn	zinc
    //Br	bromine                                             Se	selenium
    //I         iodine                                              Mo	molybdenum
    //                                                              Sn	tin

    private final static Map<String, AtomType> table = new HashMap<>();
    
    static {
        table.put("C.1", Chemistry.getAtomType("C"));
        table.put("C.2", Chemistry.getAtomType("C"));
        table.put("C.3", Chemistry.getAtomType("C"));
        table.put("C.ar", Chemistry.getAtomType("C"));
        table.put("C.cat", Chemistry.getAtomType("C"));
        table.put("N.1", Chemistry.getAtomType("N"));
        table.put("N.2", Chemistry.getAtomType("N"));
        table.put("N.3", Chemistry.getAtomType("N"));
        table.put("N.ar", Chemistry.getAtomType("N"));
        table.put("N.am", Chemistry.getAtomType("N"));
        table.put("N.pl3", Chemistry.getAtomType("N"));
        table.put("N.4", Chemistry.getAtomType("N"));
        table.put("O.3", Chemistry.getAtomType("O"));
        table.put("O.2", Chemistry.getAtomType("O"));
        table.put("O.co2", Chemistry.getAtomType("O"));
        table.put("O.spc", Chemistry.getAtomType("O"));
        table.put("O.t3p", Chemistry.getAtomType("O"));
        table.put("S.3", Chemistry.getAtomType("S"));
        table.put("S.2", Chemistry.getAtomType("S"));
        table.put("S.O", Chemistry.getAtomType("S"));
        table.put("S.O2", Chemistry.getAtomType("S"));
        table.put("P", Chemistry.getAtomType("P"));
        table.put("F", Chemistry.getAtomType("F"));
        table.put("Cl", Chemistry.getAtomType("Cl"));
        table.put("Br", Chemistry.getAtomType("Br"));
        table.put("I", Chemistry.getAtomType("I"));
        table.put("H", Chemistry.getAtomType("H"));     
        table.put("H.spc", Chemistry.getAtomType("H"));    
        table.put("H.t3p", Chemistry.getAtomType("H"));    
        
        // TBD
    }
    
    public static AtomType getType(String sybylType) {
        if(table.containsKey(sybylType)) {
            return table.get(sybylType);
        }
        
        return null;
    }
}
