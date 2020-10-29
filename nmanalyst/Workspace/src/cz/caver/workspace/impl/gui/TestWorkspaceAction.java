package cz.caver.workspace.impl.gui;

import com.thoughtworks.xstream.XStream;
import com.thoughtworks.xstream.io.xml.DomDriver;
import cz.caver.workspace.impl.meta.FieldMeta;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import cz.caver.workspace.impl.meta.MembersMeta;
import cz.caver.workspace.impl.migration.XStreamMigrator;
import java.awt.HeadlessException;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Arrays;
import javax.swing.JFileChooser;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.xml.bind.JAXBContext;
import javax.xml.bind.JAXBException;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionRegistration;
import org.openide.util.Exceptions;
import org.openide.util.Lookup;
import org.openide.util.NbBundle.Messages;

@ActionID(category = "Development", id = "cz.caver.workspace.gui.TestWorkspaceAction")
@ActionRegistration(displayName = "#CTL_TestWorkspaceAction")
@ActionReference(path = "Menu/Development", position = -90)
@Messages("CTL_TestWorkspaceAction=Generate workspace registrations")
public final class TestWorkspaceAction implements ActionListener {

    @Override
    public void actionPerformed(ActionEvent e) {
        generateObjectRegistrations();
        generateMemberRegistrations();
        
        FieldMeta fields[] = {
            new FieldMeta("number", Integer.class),
            new FieldMeta("name", String.class)
        };
        
        System.out.println(new XStream(new DomDriver()).toXML(Arrays.asList(fields)));
    }
    
    private void generateObjectRegistrations() throws SecurityException, HeadlessException {
        WorkspaceControllerImpl controller = Lookup.getDefault().lookup(WorkspaceControllerImpl.class);
        
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter("XML Documents (*.xml)", "xml"));
        chooser.setSelectedFile(new File("types.xml"));
        if (chooser.showSaveDialog(null) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        
        try {
            try (OutputStream os = new FileOutputStream(chooser.getSelectedFile())) {
                XStreamMigrator.writeMetadata(controller.buildMetadata(), os);
            }
        } catch (FileNotFoundException ex) {
            Exceptions.printStackTrace(ex);
        } catch (IOException ex) {
            Exceptions.printStackTrace(ex);
        }
    }
    
    private void generateMemberRegistrations() throws SecurityException, HeadlessException {
        WorkspaceControllerImpl controller = Lookup.getDefault().lookup(WorkspaceControllerImpl.class);
        
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter("XML Documents (*.xml)", "xml"));
        chooser.setSelectedFile(new File("members.xml"));
        if (chooser.showSaveDialog(null) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        
        try {
            try (OutputStream os = new FileOutputStream(chooser.getSelectedFile())) {
                // use class loader which loaded JAXB-API (org.netbeans.MainImpl#BootClassLoader)
                JAXBContext jaxb = JAXBContext.newInstance(
                        MembersMeta.class.getPackage().getName(),
                        JAXBContext.class.getClassLoader());
                
                jaxb.createMarshaller().marshal(controller.buildMembersMetadata(), os);
            }
        } catch (JAXBException | IOException ex) {
            Exceptions.printStackTrace(ex);
        }
    }
    
}
