/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.bioprodict;

import java.util.ArrayList;
import java.util.List;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class Article3dm {
    
    private String type;
    private String idef;    
    private List<LiteratureMutation3dm> mutations = new ArrayList<>();
    
    public Article3dm(String type, String idef) {
        this.type = type;
        this.idef = idef;                     
    }
    
    public String getIdef()
    {
        return this.idef;
    }    
    
    public String getType() {
        return this.type;
    }
    
    public void addMutation(LiteratureMutation3dm mutation) {
        this.mutations.add(mutation);      
    }
    
    public List<LiteratureMutation3dm> getMutations() {
        return this.mutations;
    }
    
    @Override
    public String toString() {
        return this.type + ": " + this.idef;
    }
}
