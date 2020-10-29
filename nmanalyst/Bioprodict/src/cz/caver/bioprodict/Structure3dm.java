/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.bioprodict;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class Structure3dm {
    
    private String name;
    private int proteinid;
    private int alnseqid;
    private String data;
    
    public Structure3dm(String name, int id, int alnseqid, String data) {
        this.name = name;
        this.proteinid = id;
        this.alnseqid = alnseqid;
        this.data = data;
    }
    
    public String getName() {
        return this.name;
    }
    
    public int getProteinId() {
        return this.proteinid;
    }
    
    public int getAlnseqid() {
        return this.alnseqid;
    }
    
    public String getData() {
        return this.data;
    }
}
