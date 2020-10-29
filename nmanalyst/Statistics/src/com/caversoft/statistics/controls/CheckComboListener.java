/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package com.caversoft.statistics.controls;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public interface CheckComboListener {
    void beforeItemChangedListener(CheckComboItem store);
    
    void afterItemChangedListener(CheckComboItem store);
    
    void changedItemChangedListener(CheckComboItem store);
}
