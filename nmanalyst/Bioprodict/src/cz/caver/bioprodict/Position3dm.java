/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.bioprodict;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class Position3dm {
    
    private int resNumber;
    private int alignPos;
    private float value;
    private String sFamId;
    
    public Position3dm(String sFamId, int resNumber, int alignPos, float value) {
        this.sFamId = sFamId;
        this.resNumber = resNumber;
        this.alignPos = alignPos;
        this.value = value;                 
    }
    
    public String getSFamId() {
        return this.sFamId;
    }
    
    public int getResidueNumber() {
        return this.resNumber;
    }
    
    public int getAligmentPosition() {
        return this.alignPos;
    }
    
    public float getValue() {
        return this.value;
    }
}
