/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.bioprodict;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class LiteratureMutation3dm {
    
    private String articleType;
    private String articleIdef;
    private String mutant;
    private String protein;
    private String accession;
    private int alignmentPos;
    
    public LiteratureMutation3dm(String articleType, String articleIdef, String mutant, String protein, String accession, int alignmentPos) {
        this.articleType = articleType;
        this.articleIdef = articleIdef;
        this.mutant = mutant;
        this.protein = protein;
        this.accession = accession;
        this.alignmentPos = alignmentPos;
    }
    
    @Override
    public String toString() {
        return this.mutant + ": " + this.alignmentPos;
    }
}
