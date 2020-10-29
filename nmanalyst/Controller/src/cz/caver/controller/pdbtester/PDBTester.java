package cz.caver.controller.pdbtester;

import com.caversoft.structure.controller.StructureController;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;
import org.openide.util.Lookup;

//@ActionID(category = "Tools",
//id = "cz.caver.controller.pdbdbtester.PDBTester")
//@ActionRegistration(displayName = "PDB Tester")
//@ActionReferences({
//    @ActionReference(path = "Menu/Development", position = 40, separatorBefore = 30)
//})


@ActionID(category = "Development", id = "cz.caver.controller.pdbdbtester.PDBTester")
@ActionRegistration(displayName = "PDB Tester")
@ActionReferences({
    @ActionReference(path = "Menu/Development", position = 40, separatorBefore = 30)
})
public final class PDBTester implements ActionListener {

    StructureController sc = Lookup.getDefault().lookup(StructureController.class);
    
    @Override
    public void actionPerformed(ActionEvent e) {
//        //PDBDBTester tester = new PDBDBTester();
//        try {
//            /*
//            for (Structure s : sc.getStructures()) {
//                List<Vector4f> testingSpheres = PDBDBTester.runResidueTest(s.getCode()); // this.computeSpheres();        
//                //s.getTestingSpheres().clear();
//                s.setTestingSpheres(testingSpheres);            
//            }
//            */
//        
//            // cilovy adresar
//            PDBDBTester.setTmpFolder("D:/pdbdbtest");
//            
//            // jake PDB pocitam
//            List<String> pdbCodes = new ArrayList<String>();
//            pdbCodes.add("1cqw");
//        
//            // co vsechno vstupuje do vypoctu
//            Set<String> includedItems = new HashSet<String>();
//            includedItems.add("AA");
//            
//            // pracuji s prvni strukturou
//            Structure structure = sc.getStructures().get(0);
//            
//            // spocitam si tunely
//            Map<BindingSite, List<TunnelSnapshot>> channels = PDBDBTester.computeTunnels(structure.getStructure(), includedItems);
//            
//            int id = 0;
//            for(BindingSite bs : channels.keySet()) {
//                for (TunnelSnapshot channel : channels.get(bs)) {
//                    channel.setId(id++);
//                    channel.setColorProfile(structure.getColorProfile());
//
////                    //TODO comment
////                    ChannelSubdivision subdivision = new ChannelSubdivision();
////                    subdivision.ComputeSubdivision(channel, structure.getAtoms());
////
////                    //TODO comment, move to renderer
////                    Mesh m = new Mesh();
////                    subdivision.getSurfaceSubdivision().GenerateNormals();
////                    subdivision.generateColoringArrays();
////                    m.setVertices(subdivision.getSurfaceSubdivision().vertices);
////                    m.setFaces(subdivision.getSurfaceSubdivision().faces);
////                    channel.setMesh(m);
////                    channel.setChannelColoringInfo(subdivision.getChannelColoringInfo());
//                }
//
//
//                TunnelController channelCtrl = Lookup.getDefault().lookup(TunnelController.class);
//                //TODO
//                //ChannelSet computedChannels = new ChannelSet(bs.getPosition(), bs.toString(), includedItems, null);
//                //computedChannels.setChannels(channels.get(bs));
//
//                //channelCtrl.addChannelSet(structure, computedChannels);
//            }
//                
//        } catch (Exception ex) {
//            Exceptions.printStackTrace(ex);
//        }
    }
}
