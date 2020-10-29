/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.bioprodict;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class Compound3dm {
    
    private Compound3dmType type;
    private String idef;    
    
    public Compound3dm(Compound3dmType type, String idef) {
        this.idef = idef;     
        this.type = type;
    }
    
    public String getIdef()
    {
        return this.idef;
    }    
    
    @Override
    public String toString() {
        return this.type + ": " + this.idef;
    }
}
