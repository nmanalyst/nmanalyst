/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.bioprodict;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class SuperFamily3dm {
    
    private String id;
    private String name;
    
    public SuperFamily3dm(String id, String name) {
        this.id = id;
        this.name = name;
    }
    
    public String getId()
    {
        return this.id;
    }
    
    public String getName()
    {
        return this.name;   
    }
    
    @Override
    public String toString() {
        return this.name + " (" + this.id + ")";
    }
}
