package cz.caver.gui.structure.sequence;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import cz.caver.controller.selection.SelectionController;
import cz.caver.gui.utilities.LookAndFeelUtils;
import cz.caver.gui.utilities.StayOpenCheckBoxMenuItemUI;
import cz.caver.gui.utilities.StayOpenGTKCheckBoxMenuItemUI;
import java.awt.Font;
import java.awt.event.ActionEvent;
import javax.swing.JCheckBoxMenuItem;
import org.openide.util.Lookup;

/**
 * Menu item representing one atom in the residue popup menu.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class ResiduePopupMenuItem extends JCheckBoxMenuItem {

    public ResiduePopupMenuItem(Atom atom, Structure structure) {
        super(atom.getName());
        
        if (LookAndFeelUtils.isGTKLookAndFeel()) {
            setUI(new StayOpenGTKCheckBoxMenuItemUI());
        } else {
            setUI(new StayOpenCheckBoxMenuItemUI());
        }
        
        setFont(new Font(Font.DIALOG, Font.BOLD, 11));
        setToolTipText(atom.getToolTipText());

        SelectionController selectionController = Lookup.getDefault().lookup(SelectionController.class);
        setSelected(selectionController.isSelected(atom));

        addActionListener((ActionEvent e) -> {
            selectionController.invert(atom);
        });
    }
    
}
