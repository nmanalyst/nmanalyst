package cz.caver.controller.devel;

import com.caversoft.color.Color;
import com.caversoft.structure.Structure;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Atom;
import cz.caver.caver2.computation.EmptySpaceComputation;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;
import org.openide.util.Lookup;
import org.openide.util.NbBundle.Messages;

@ActionID(category = "Window",
        id = "cz.caver.controller.devel.NWidestEdgesTest")
@ActionRegistration(displayName = "#CTL_NWidestEdgesTest")
@ActionReferences({
    @ActionReference(path = "Menu/Development", position = 50)
})
@Messages("CTL_NWidestEdgesTest=Widest edges")
public final class NWidestEdgesTest implements ActionListener {

    private StructureController sc = Lookup.getDefault().lookup(StructureController.class);
    private EmptySpaceComputation nWidest = null;
    private List<Atom> atoms = null;
    private List<Vector4f> sphereSurface = null;
    private Vector3f[] atoms_positions = null;
    private float[] atoms_radii = null;
    private Set<String> items = null;
    private int numberOfChannels = 10;
    private float maxEdgeWidth = 1.6f;
    private float minEdgeWidth = 1.2f;
    private float maxDistance = 5.0f;
    private Vector3f center = null;
    private boolean requestRecompute = false;
    private boolean renderTestingSpheres = true;
    private boolean renderSurface = false;

    public void renderSurface(boolean testingSpheres) {
        this.renderSurface = testingSpheres;

        this.actionPerformed(null);
    }

    public void renderTestingSpheres(boolean testingSpheres) {
        this.renderTestingSpheres = testingSpheres;

        this.actionPerformed(null);
    }

    public void requestRecompute() {
        this.requestRecompute = true;
    }

    public List<Vector4f> getSurfaceSpheres() {
        return this.sphereSurface;
    }

    public Vector3f getCenter() {
        return center;
    }

    public void setCenter(Vector3f center) {
        this.center = center;
    }

    public void setIncludedItems(Set<String> items) {
        this.items = items;
    }

    public void setMaxEdgeWidth(float maxEdgeWidth) {
        this.maxEdgeWidth = maxEdgeWidth;
    }

    public void setMinEdgeWidth(float minEdgeWidth) {
        this.minEdgeWidth = minEdgeWidth;
    }

    public void setMaxDistance(float maxDistance) {
        this.maxDistance = maxDistance;
    }

    public void setNumberOfChannels(int numberOfChannels) {
        this.numberOfChannels = numberOfChannels;
    }

    public boolean getRenderSurface() {
        return this.renderSurface;
    }

    @Override
    public void actionPerformed(ActionEvent e) {

        // ziskam si nactenou strukturu
        Structure cs = sc.getStructures().get(0);

        List<Vector4f> spheres;

        if (nWidest == null || this.requestRecompute) {
            // co vsechno vstupuje do vypoctu
            //Set<String> includedItems = new HashSet<>();
            //includedItems.add("Amino acids");

            // ziskam si atomy vstupujici do vypoctu
            atoms = this.getAtoms(cs, this.items); //cs.getStructure().getAllAtoms(); // this.getAtoms(cs.getStructure(), includedItems);

            //this.atoms_positions = Geometry.getPositions(atoms);
            //this.atoms_radii = Geometry.getRadii(atoms);

            this.nWidest = new EmptySpaceComputation();

            nWidest.setMinEdgeWidth(this.minEdgeWidth);
            nWidest.setMaxDistance(this.maxDistance);
            nWidest.setMaxEdgeWidth(this.maxEdgeWidth);
            nWidest.setNumberOfChannels(this.numberOfChannels);
            nWidest.setCenter(this.center);

            //nWidestEdges = nWidest.compute(atoms, this.getCenter());
            spheres = nWidest.compute(atoms, this.getCenter());
            this.requestRecompute = false;
        } else {
            nWidest.setMinEdgeWidth(this.minEdgeWidth);
            nWidest.setMaxDistance(this.maxDistance);
            nWidest.setMaxEdgeWidth(this.maxEdgeWidth);
            nWidest.setNumberOfChannels(this.numberOfChannels);
            nWidest.setCenter(this.center);

            //nWidestEdges = nWidest.compute(null, null);
            spheres = nWidest.compute(null, null); //atoms, this.getCenter());
        }

        // ulozim si testovaci sfery
        DebugSphereManager dsm = Lookup.getDefault().lookup(DebugSphereManager.class);
        List<Color> colors = new ArrayList<>();
        if (this.renderTestingSpheres) {
            for (Vector4f v : spheres) {
                colors.add(new Color(1f, 0f, 0f));
            }
            dsm.setSpheres(cs, spheres);
            dsm.setSphereColors(cs, colors);
        } else {
            dsm.setSpheres(cs, new ArrayList<Vector4f>());
            dsm.setSphereColors(cs, new ArrayList<Color>());
        }

        // vlozim si stred bounding boxu
        //cs.addTestingSphere(new Vector4f(this.center.x, this.center.y, this.center.z, 1));
        //cs.addTestingSphereColor(new Vector3f(0, 0, 1));

        // z techto sfer se bude pocitat povrch
        if (this.renderSurface) {
            this.sphereSurface = spheres;
        }
    }

    private List<Atom> getAtoms(Structure struct, Set<String> includedResidueType) {

        // vyfiltruji s jakymi atomy chci pocitat
        List<Atom> filteredAtoms = new ArrayList<>();
        for (Atom atom : struct.getAllAtoms()) {
            for (String item : includedResidueType) {
                if ((item.contains("Amino acids") || item.contains("AA")) && !item.equals("!AA")) {
                    if ((Chemistry.verifyResidue(atom.getResidue().getIdentifier())) && (!atom.getResidue().isSolvent())) {
                        filteredAtoms.add(atom);
                    }
                } else if (item.equals("HOH") && atom.getResidue().isSolvent()) {
                    filteredAtoms.add(atom);
                } else if (atom.getResidue().getIdentifier().equals(item)) {
                    filteredAtoms.add(atom);
                }
            }
        }

        return filteredAtoms;
    }
}
