/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.bioprodict;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class LiteraturePosition3dm {
    
    private int number;
    private int mutations;
    private String sFamId;
    
    public LiteraturePosition3dm(String sFamId, int number, int mutations) {
        this.sFamId = sFamId;
        this.number = number;
        this.mutations = mutations;
    }
    
    public String getSFamId() {
        return this.sFamId;
    }
    
    public int getNumber() {
        return this.number;
    }
    
    public int getMutations() {
        return this.mutations;
    }
       
}
