package cz.caver.bioprodict.gui.literature;

import com.caversoft.core.gui.dialog.Dialogs;
import com.caversoft.structure.Structure;
import cz.caver.bioprodict.BioprodictHelper;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.Arrays;
import java.util.List;
import org.openide.awt.*;

@ActionID(category = "3DM", id = "cz.caver.bioprodict.gui.EnantioSelectivityAction")
@ActionRegistration(displayName = "Enantio Selectivity")
@ActionReferences({
    @ActionReference(path = "Menu/3DM/Literature Hotspots", position = 20)})
public final class EnantioSelectivityAction implements ActionListener {

    public EnantioSelectivityAction() {
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        if(!BioprodictHelper.checkLicence()) {            
            return;
        }
        
        Structure structure = BioprodictHelper.getActiveStructure();
        
        if (structure == null) {
            Dialogs.activeStructureMissing();
            return;
        }
        
        // let the user to select structures
        List<Structure> structures = Arrays.asList(structure);

        LiteratureHelper.show(structures, "enantio selectivity", "Hotspots: Enantio Selectivity");
    }
}
