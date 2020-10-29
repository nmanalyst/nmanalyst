package cz.caver.renderer.strategy.selection;

import com.caversoft.color.Color;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Bond;
import cz.caver.controller.selection.StructureSelection;
import cz.caver.controller.selection.color.SelectionColorController;
import cz.caver.controller.selection.color.SelectionColorProfile;
import cz.caver.renderer.renderable.RenderableStructureSelection;
import cz.caver.renderer.strategy.AbstractRenderingStrategy;
import com.jogamp.opengl.GL2GL3;
import cz.caver.renderer.buffer.GeomBuffer;
import cz.caver.renderer.effect.Effect;
import cz.caver.renderer.filter.StructureFilterManager;
import cz.caver.renderer.glsl.GLSLUniformManager;
import cz.caver.renderer.renderable.RenderableStructure;
import cz.caver.renderer.util.SelectionColorCache;
import java.io.IOException;
import java.util.List;
import java.util.Set;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;

/**
 * Defines a strategy for structure selection rendering.
 */
public abstract class SelectionRenderingStrategy extends AbstractRenderingStrategy {

    /**
     * Filtering support.
     */
    protected static StructureFilterManager filterManager = Lookup.getDefault().lookup(StructureFilterManager.class);
    /**
     * Coloring cache.
     */
    protected static SelectionColorCache colorCache = Lookup.getDefault().lookup(SelectionColorCache.class);
    /**
     * Structure selection to be rendered.
     */
    protected StructureSelection structureSelection;
    protected RenderableStructureSelection renderableStructureSelection;
    protected SelectionColorProfile colorProfile;

    public void setRenderableStructureSelection(RenderableStructureSelection renderableStructureSelection) {
        this.renderableStructureSelection = renderableStructureSelection;
        this.structureSelection = renderableStructureSelection.getStructureSelection();
        
        SelectionColorController scc = Lookup.getDefault().lookup(SelectionColorController.class);
        colorProfile = (SelectionColorProfile) scc.getColorProfile(
                getColoringGroup(), structureSelection.getGlobalSelection());
    }

    /**
     * Enables visibility of the method to the package. Otherwise, it isn't
     * possible to call this method from composite strategies, such as
     * {@code SelectionBallAndStickStrategy}.
     * TODO there might be a better way to do that
     * 
     * @param gl 
     */
    @Override
    protected Effect generateEffect(GL2GL3 gl) throws IOException {
        return super.generateEffect(gl);
    }
    
    // TODO is this good design?
    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
        throw new UnsupportedOperationException("Not supported yet.");
    }
    
    @Override
    protected void prepareRendering(GL2GL3 gl) {
        setStructureMatrix();
        super.prepareRendering(gl);
    }
    
    @Override
    protected void prepareRendering(GL2GL3 gl, GeomBuffer buffer) {
        setStructureMatrix();
        super.prepareRendering(gl, buffer);
    }
    
    @Override
    protected void prepareRendering(GL2GL3 gl, String technique) {
        setStructureMatrix();
        super.prepareRendering(gl, technique);
    }
    
    private void setStructureMatrix() {
        RenderableStructure rs = renderableStructureSelection.getRenderableStructure();
        Matrix4f model = new Matrix4f(rs.getTransformation());
        model.transpose();
        GLSLUniformManager.getInstance().setModelMatrix(model);
    }
    
    protected List<Vector3f> getCurrentAtomPositions() {
        return structureSelection.getStructure().getCurrentAtomPositions();
    }
    
    protected List<Atom> getFilteredAtoms() {
        return filterManager.filterAtoms(
                structureSelection.getStructure(), structureSelection.getAtoms());
    }
    
    protected Set<Bond> getFilteredBonds() {
        return filterManager.filterBonds(structureSelection.getStructure(), structureSelection.getBonds());
    }
    
    protected Color getAtomColor(Atom atom) {
        return colorCache.getColor(getColoringGroup(), structureSelection, atom);
    }
    
}
