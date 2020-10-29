package cz.caver.renderer.strategy.structure;

import com.caversoft.color.Color;
import com.caversoft.structure.Structure;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.color.StructureColorProfile;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Bond;
import com.caversoft.structure.primary.Chain;
import com.jogamp.opengl.GL2GL3;
import cz.caver.renderer.buffer.GeomBuffer;
import cz.caver.renderer.effect.Effect;
import cz.caver.renderer.filter.StructureFilterManager;
import cz.caver.renderer.glsl.GLSLUniformManager;
import cz.caver.renderer.renderable.RenderableStructure;
import cz.caver.renderer.strategy.AbstractRenderingStrategy;
import cz.caver.renderer.util.StructureColorCache;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;

/**
 * Defines a strategy for structure rendering.
 */
public abstract class StructureRenderingStrategy extends AbstractRenderingStrategy {

    /**
     * Filtering support.
     */
    protected static StructureFilterManager filterManager = Lookup.getDefault().lookup(StructureFilterManager.class);
    /**
     * Coloring cache.
     */
    protected static StructureColorCache colorCache = Lookup.getDefault().lookup(StructureColorCache.class);
    /**
     * Structure to be rendered.
     */
    protected Structure structure;
    protected RenderableStructure renderableStructure;
    protected StructureColorProfile colorProfile;
    // strategies marked as transparent will be rendered last
    protected boolean transparent = false;
    /**
     * How are atom radii scaled
     */
    protected float atomRadiusScale = 0.2f;

    /**
     * For disabling/enabling selection highlighting
     */
    public enum HighlightingRequirement {
        /**
         * Don't affect the decision (default = false)
         */
        DONT_AFFECT,
        /**
         * Enable highlighting
         */
        ENABLE,
        /**
         * Disable even if there are enabling strategies (e.g. surface)
         */
        FORCE_DISABLE
    }
    
    protected HighlightingRequirement highlightingRequirement = HighlightingRequirement.DONT_AFFECT;
    
    /**
     * Enables visibility of the method to the package. TODO there might be
     * better way to do that.
     * 
     * @param gl 
     */
    @Override
    protected Effect generateEffect(GL2GL3 gl) throws IOException {
        return super.generateEffect(gl);
    }
    
    public float getAtomRadiusScale() {
        return atomRadiusScale;
    }

    public HighlightingRequirement getHighlightingRequirement() {
        return highlightingRequirement;
    }

    /**
     * Sets the structure to be rendered by this strategy.
     *
     * @param rs
     */
    public void setStructure(RenderableStructure rs) {
        structure = rs.getStructure();
        renderableStructure = rs;
        // get and set current structure color profile
        StructureColorController scc = Lookup.getDefault().lookup(StructureColorController.class);
        colorProfile = (StructureColorProfile) scc.getColorProfile(getColoringGroup(), structure);
    }

    /**
     * Can be overridden by rendering strategies to get notified about structure
     * removal.
     * 
     * @param renderableStructure 
     */
    public void removeStructure(RenderableStructure renderableStructure) {
        // nothing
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
        Matrix4f model = new Matrix4f(renderableStructure.getTransformation());
        model.transpose();
        GLSLUniformManager.getInstance().setModelMatrix(model);
    }
    
    /**
     * Hint for {@link cz.caver.renderer.pipeline.BasicPipeline}.
     * 
     * @return {@code true} if this strategy uses transparency and therefore
     * needs to be rendered after everything else.
     */
    public boolean isTransparent() {
        return transparent;
    }
    
    protected List<Vector3f> getCurrentAtomPositions() {
        return structure.getCurrentAtomPositions();
    }
    
    protected List<Atom> getFilteredAtoms() {
        return filterManager.filterAtoms(structure);
    }
    
    protected Map<Chain, Set<Bond>> getFilteredBonds() {
        return filterManager.filterBonds(structure);
    }
    
    protected Color getAtomColor(Atom atom) {
        return colorCache.getColor(getColoringGroup(), atom);
    }
    
}
