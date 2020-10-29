/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.bioprodict;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public enum Compound3dmType {
    STRUCTURE, DRUG, UNKNOWN;
    
    public static Compound3dmType parseFromName(String name) {
        switch(name.toLowerCase()) {
            case "structure":
                return Compound3dmType.STRUCTURE;
            case "drug":
                return Compound3dmType.DRUG;
            default:
                return Compound3dmType.UNKNOWN;
        }
    }
}
