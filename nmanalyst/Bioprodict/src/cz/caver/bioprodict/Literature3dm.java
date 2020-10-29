/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.bioprodict;

import java.util.List;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class Literature3dm {
    
    private String keyword;
    List<Article3dm> articles;
    List<LiteraturePosition3dm> positions;
    
    public Literature3dm(String keyword, List<Article3dm> articles, List<LiteraturePosition3dm> positions) {
        this.keyword = keyword;
        this.articles = articles;
        this.positions = positions;
    }
    
    public String getKeyword() {
        return this.keyword;
    }
    
    public List<Article3dm> getArticles() {
        return this.articles;
    }
    
    public List<LiteraturePosition3dm> getPositions() {
        return this.positions;
    }    
}
