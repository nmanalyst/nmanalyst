package com.caversoft.core.gui.util;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class SelectableGroup {
    
    private Selectable selected;

    public Selectable getSelected() {
        return selected;
    }
    
    public void setSelected(Selectable selected) {
        if (this.selected != null) {
            this.selected.setSelected(false);
        }
        this.selected = selected;
        if (this.selected != null) {
            this.selected.setSelected(true);
        }
    }
    
    public void clearSelection() {
        setSelected(null);
    }
    
}
