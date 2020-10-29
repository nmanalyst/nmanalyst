package cz.caver.controller.algorithm.alignment;

import com.caversoft.console.Console;
import com.caversoft.console.gui.ConsoleCallbackComponent;
import com.caversoft.structure.Structure;
import java.awt.EventQueue;
import org.openide.util.Lookup;
import org.openide.windows.WindowManager;

/**
 * This sequence alignment is used to reset any previously applied sequence
 * alignment.
 * 
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class NoneSequenceAlignment extends AlignmentBase {

    public NoneSequenceAlignment(Structure s1, Structure s2) {
        super(s1, s2);
    }

    @Override
    public void load() {
        loadSequences(s1.getResidues(), s2.getResidues());
    }
    
    /**
     * Performs alignment.
     */
    @Override
    public void align() {
        alignment = new SequenceAlignment(sequence1, sequence2, sequence1, sequence2, 0);
    }

    /**
     * Prints alignment to console.
     */
    @Override
    public void printAlignment() {
        EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                Console c = new Console();
                WindowManager wm = Lookup.getDefault().lookup(WindowManager.class);
                ConsoleCallbackComponent tc = (ConsoleCallbackComponent) wm.findTopComponent("ConsoleTopComponent");
                c.setCallback(tc);
                c.println("Alignment reset");
            }
        });
    }

    /**
     * Applies alignment to CAVER.GUI.
     */
    @Override
    public void applyAlignment() {               
        applyAligmentToStructure("", s1);        
        applyAligmentToStructure("", s2);        
    }
    
}
