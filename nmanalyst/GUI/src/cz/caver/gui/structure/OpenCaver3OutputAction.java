package cz.caver.gui.structure;

import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import javax.swing.JFileChooser;

//@ActionID(category = "File", id = "cz.caver.gui.structure.OpenCaver3OutputAction")
//@ActionRegistration(iconBase = "resources/structure_open.png", displayName = "Open Caver 3 Output...")
//@ActionReferences({
//    @ActionReference(path = "Menu/File", position = 39)
//})
public final class OpenCaver3OutputAction implements ActionListener {

    @Override
    public void actionPerformed(ActionEvent e) {
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        int code = fileChooser.showDialog(null, "Select Caver 3 Output Directory");
        if (code == JFileChooser.APPROVE_OPTION) {
            File selectedDir = fileChooser.getSelectedFile();

            // TODO:
        }
    }
}
