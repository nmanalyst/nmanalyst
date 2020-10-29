/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.bioprodict.gui;

import cz.caver.bioprodict.Article3dm;
import cz.caver.bioprodict.LiteratureMutation3dm;
import java.util.List;
import javax.swing.table.AbstractTableModel;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class Article3dmTableModel extends AbstractTableModel {

    private List<String> columnNames;
    private List<Article3dm> articles;    
    
    public Article3dmTableModel(List<String> columns, List<Article3dm> articles) {
        this.columnNames = columns;
        this.articles = articles;        
    }
    
    public List<Article3dm> getArticles() {
        return this.articles;
    }
    
    @Override
    public int getRowCount() {
        return this.articles.size();
    }

    @Override
    public int getColumnCount() {
        return this.columnNames.size();
    }

    @Override
    public String getColumnName(int col) {
        return columnNames.get(col);
    }
     
    @Override
    public Object getValueAt(int rowIndex, int columnIndex) {
        Article3dm article = this.articles.get(rowIndex);
        
        
        switch(columnIndex) {
            case 0: 
                return article.getType();
            case 1: 
                return article.getIdef();
//            case 2: 
//                return article.getPosition();
//            case 3:
//                return article.getPubMedId();
        }
        
        return null;
    }
    
}
