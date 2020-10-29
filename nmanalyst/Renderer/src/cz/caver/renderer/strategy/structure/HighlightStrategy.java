package cz.caver.renderer.strategy.structure;

import com.caversoft.color.ColoringGlobalType;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.color.StructureColoringGroup;
import com.caversoft.structure.primary.Atom;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2GL3;
import cz.caver.renderer.batch.BatchOverflowException;
import cz.caver.renderer.batch.SphereBatch;
import cz.caver.renderer.settings.RenderingOptionsPanelController;
import cz.caver.renderer.util.HighlightManager;
import java.util.List;
import org.openide.util.Lookup;

/**
 * Strategy for highlighting selected spheres.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class HighlightStrategy extends SphereStrategy {

    /**
     * Highlight manager.
     */
    private HighlightManager highlightManager;
    /**
     * Scaling of the highlighted atoms.
     */
    private float highlightedRadiusScale;
    /**
     * Color addition of the highlighted atoms.
     */
    private float highlightedColorAdd;

    /**
     * Strategy for rendering highlighted spheres of given division steps.
     *
     * @param divSteps Number of divisions of sphere.
     * @param batchSize Size of one batch.
     * @param highlightedRadiusScale Scaling of the highlighted atoms.
     */
    public HighlightStrategy(int divSteps, int batchSize, float highlightedRadiusScale, float highlightedColorAdd) {
        super(divSteps, batchSize, false);
        
        this.highlightedRadiusScale = highlightedRadiusScale;
        this.highlightedColorAdd = highlightedColorAdd;
        //this strategy doesn't affect selection
        this.atomRadiusScale = Float.MIN_VALUE;

        registerColorable(StructureColoringGroup.ATOMS_AND_BONDS, ColoringGlobalType.STRUCTURE);
    }

    @Override
    public void render(GL2GL3 gl) {
        // get highlight manager lazily
        // FIXME strategy instance is created within constructor of RenderManager
        if (highlightManager == null) {
            highlightManager = Lookup.getDefault().lookup(HighlightManager.class);
        }
        
        if (!renderableStructure.isHighlightingRequired()) {
            return;
        }
        if (!highlightManager.isEnabled() || highlightManager.getHighlightedAtom() == null) {
            return;
        }
        if (!highlightManager.getHighlightedAtom().getStructure().equals(structure)) {
            return;
        }
        
        float maxRadiusScale = renderableStructure.getMaxAtomRadiusScale();
        gl.glDisable(GL.GL_CULL_FACE); // TODO use RenderStateManager
        
        prepareRendering(gl);
        
        sphereBatch = new SphereBatch(batchSize, geomBuffer.getFacetsCount() / batchSize, isBallsAndSticks);

        //frustum = new Frustum();

        List<Atom> atoms = highlightManager.getHighlightedAtoms();
        
        atoms = filterManager.filterAtoms(structure, atoms);
        
        float vdwScaleFactor = RenderingOptionsPanelController.getVdwScaleFactor();
        for (Atom atom : atoms) {
            /*
             * Frustum culling according to the atom radius.
             */
            /*
             * float radius =
             * elTypes.getElementType(atom.getElement()).getVDWRadius(); if
             * (!frustum.IsIntersect(atomPos.x, atomPos.y, atomPos.z, radius)) {
             * continue; }
             */
            if (sphereBatch.isFull()) {
                renderBatch(gl);
            }

            try {
                float radius = Chemistry.getElementVDWRadius(atom) * highlightedRadiusScale * maxRadiusScale * vdwScaleFactor;
                sphereBatch.add(atom, radius, getAtomColor(atom), highlightedColorAdd);
            } catch (BatchOverflowException ex) {
                System.err.println("Batch overflowed: " + ex.getMessage());
            }
        }

        /*
         * Render last batch - if there is something to render.
         */
        if (!sphereBatch.isEmpty()) {
            renderBatch(gl);
        }

        geomBuffer.unbind();
    }
    
}
