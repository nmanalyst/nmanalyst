package com.caversoft.core.gui;

import com.caversoft.core.utilities.CodeUtils;
import java.util.Collection;
import java.util.ConcurrentModificationException;
import javax.swing.DefaultComboBoxModel;

/**
 * This combo box model implementation enables to add elements in a batch such
 * that its listeners are notified about item selection change <b>after</b> all
 * elements from the batch were added.
 * <p>
 * <b>NOTE:<b> This class prevents {@link ConcurrentModificationException} when
 * data elements are being added in a loop and an addition causes additional
 * modification of the data.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class BatchComboBoxModel<E> extends DefaultComboBoxModel<E> {

    private boolean selectionEnabled = true;
    
    /**
     * This method is used when adding a collection of elements to a combo box
     * and the selection changed event is wanted only after adding all items.
     * 
     * @param elements 
     */
    public void addElements(Collection<E> elements) {
        CodeUtils.requireNonNull(elements, "elements");
        
        // disable item selection
        selectionEnabled = false;
        try {
            elements.forEach(this::addElement);
        } finally {
            // re-enabled item selection
            selectionEnabled = true;
        }
        
        // select first item
        E first = elements.stream().findFirst().orElse(null);
        if (first != null) {
            super.setSelectedItem(first);
        }
    }
    
    @Override
    public void setSelectedItem(Object anObject) {
        if (selectionEnabled) {
            super.setSelectedItem(anObject);
        }
    }
    
}
