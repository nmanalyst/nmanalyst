package com.caversoft.loader.gui.dynamics;

import com.caversoft.loader.StructureFileFormat;
import java.awt.Component;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import javax.swing.JComponent;
import javax.swing.event.ChangeListener;
import org.openide.WizardDescriptor;
import org.openide.util.ImageUtilities;

public final class OpenStructureWizardIterator implements WizardDescriptor.Iterator<WizardDescriptor> {

    private int index;
    private List<WizardDescriptor.Panel<WizardDescriptor>> panels;
    private Set<String> omitted = null;
    
    public OpenStructureWizardIterator() {
        
    }
    
    public OpenStructureWizardIterator(Set<String> omitted) {
        this.omitted = omitted;
    }
    
    /**
     * Initialize panels representing individual wizard's steps and sets various
     * properties for them influencing wizard appearance.
     */
    private List<WizardDescriptor.Panel<WizardDescriptor>> getPanels() {
        if (panels == null) {
            if (omitted == null) {
                panels = new ArrayList<>();
                panels.add(new OpenStructureWizardPanel());
                panels.add(new OpenStructureWizardPanelPDB());
                panels.add(new OpenStructureWizardPanelGromacs());
                panels.add(new OpenStructureWizardPanelAmber());
                panels.add(new OpenStructureWizardPanelCHARMM());
            } else {
                List<WizardDescriptor.Panel<WizardDescriptor>> selectedPanels = new ArrayList<>();
                selectedPanels.add(new OpenStructureWizardPanel(omitted));
                
                //if(!omitted.contains("pdb"))
                    selectedPanels.add(new OpenStructureWizardPanelPDB());
                
                //if(!omitted.contains("gromacs"))
                    selectedPanels.add(new OpenStructureWizardPanelGromacs());
                
                //if(!omitted.contains("amber"))
                    selectedPanels.add(new OpenStructureWizardPanelAmber());
                
                //if(!omitted.contains("charmm"))
                    selectedPanels.add(new OpenStructureWizardPanelCHARMM());
                
                panels = selectedPanels;
            }
            
            String[] steps = {"Select Format", "Select Files"};//new String[panels.length];
            //String[] steps = {"Select Files"};//new String[panels.length];
            for (int i = 0; i < panels.size(); i++) {
                Component c = panels.get(i).getComponent();
                // Default step name to component name of panel.
                //steps[i] = c.getName();
                if (c instanceof JComponent) { // assume Swing components
                    JComponent jc = (JComponent) c;
                    // Sets step number of a component
                    // steps in left wizard panel are 1 and 2
                    jc.putClientProperty("WizardPanel_contentSelectedIndex", i == 0 ? 0 : 1);
                    // Sets steps names for a panel
                    jc.putClientProperty("WizardPanel_contentData", steps);
                    // Turn on subtitle creation on each step
                    jc.putClientProperty("WizardPanel_autoWizardStyle", Boolean.TRUE);
                    // Show steps on the left side with the image on the background
                    jc.putClientProperty("WizardPanel_contentDisplayed", Boolean.TRUE);
                    // Turn on numbering of all steps
                    jc.putClientProperty("WizardPanel_contentNumbered", Boolean.TRUE);
                    // Custom background image is set
                    jc.putClientProperty(WizardDescriptor.PROP_IMAGE, ImageUtilities.loadImage("resources/wizard_background.png", true));
                }
            }
        }

        return panels;
    }

    @Override
    public WizardDescriptor.Panel<WizardDescriptor> current() {
        return getPanels().get(index);
    }

    @Override
    public String name() {
        return "step " + (index < 1 ? 1 : 2) + " of 2";
        //return "step " + (index < 1 ? 1 : 2) + " of 1";
    }

    @Override
    public boolean hasNext() {
        // warning: all indices are evaluated by one instance, this means that each
        // second step (indices 2,3,4 do not have next step, therefore
        // all except state 0 should return false
        // = this is true unless one of the input format requires more than two steps

        // only first step has next screen
        if (index == 0) {
            return true;
        }
        return false;
    }

    @Override
    public boolean hasPrevious() {
        return index > 0;
    }

    @Override
    public void nextPanel() {
        nextPanel(null);
    }
    
    public void nextPanel(StructureFileFormat format) {
        if (!hasNext()) {
            throw new NoSuchElementException();
        }
        if (index == 0) { // from first step
            if (format == null) {
                // set file format according to user choice
                format = ((OpenStructureVisualPanel) panels.get(0).getComponent()).getSelectedFormat();
            }
            if (format == StructureFileFormat.PDB) {
                index = 1;
            } else if (format == StructureFileFormat.AMBER) {
                index = 3;
            } else if (format == StructureFileFormat.GROMACS) {
                index = 2;
            } else if (format == StructureFileFormat.CHARMM) {
                index = 4;
            }
        }
    }

    @Override
    public void previousPanel() {
        if (!hasPrevious()) {
            throw new NoSuchElementException();
        } else if (index == 2) { //back from amber
            index = 0;
        } else if (index == 3) { //back from gromacs
            index = 0;
        } else if (index == 4) { //back from charmm
            index = 0;
        } else {
            //    index--;
            index = 0;
        }
    }

    // If nothing unusual changes in the middle of the wizard, simply:
    @Override
    public void addChangeListener(ChangeListener l) {
    }

    @Override
    public void removeChangeListener(ChangeListener l) {
    }
    // If something changes dynamically (besides moving between panels), e.g.
    // the number of panels changes in response to user input, then uncomment
    // the following and call when needed: fireChangeEvent();
    /*
     private Set<ChangeListener> listeners = new HashSet<ChangeListener>(1); // or can use ChangeSupport in NB 6.0
     public final void addChangeListener(ChangeListener l) {
     synchronized (listeners) {
     listeners.add(l);
     }
     }
     public final void removeChangeListener(ChangeListener l) {
     synchronized (listeners) {
     listeners.remove(l);
     }
     }
     protected final void fireChangeEvent() {
     Iterator<ChangeListener> it;
     synchronized (listeners) {
     it = new HashSet<ChangeListener>(listeners).iterator();
     }
     ChangeEvent ev = new ChangeEvent(this);
     while (it.hasNext()) {
     it.next().stateChanged(ev);
     }
     }
     */
}
