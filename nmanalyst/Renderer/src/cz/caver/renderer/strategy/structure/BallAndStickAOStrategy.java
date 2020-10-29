package cz.caver.renderer.strategy.structure;

import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureModificationListener;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.StructureRenderingType;
import cz.caver.renderer.renderable.RenderableStructure;
import cz.caver.renderer.util.AOBuilder;
import cz.caver.renderer.util.AOTexture;
import java.util.HashMap;
import java.util.Map;
import com.jogamp.opengl.GL2GL3;
import cz.caver.renderer.effect.Effect;
import cz.caver.renderer.filter.StructureFilterListener;
import java.io.IOException;
import java.util.List;
import org.openide.util.Lookup;

/**
 * Strategy for Balls & Sticks rendering method with Ambient Occlusion.
 */
public class BallAndStickAOStrategy extends StructureRenderingStrategy implements
        StructureModificationListener, StructureFilterListener {

    /**
     * Map of textures needed for ambient occlusion rendering.
     */
    private Map<Structure, AOTexture> aoTextures;
    /**
     * Strategy for rendering spheres.
     */
    private SphereAOStrategy spheresAOStrategy;
    /**
     * Strategy for rendering tubes.
     */
    private TubeAOStrategy tubesAOStrategy;
    /**
     * Fallback strategy for structure dynamics.
     */
    private StructureRenderingStrategy fallbackStrategy;

    /**
     * Strategy for rendering Balls and sticks - combines spheres and tubes.
     *
     * @param lodLevelsSpheres
     * @param lodDistsSpheres
     * @param lodDistsSpheresHQ
     * @param sphereBatchSize number of spheres in one batch
     * @param lodLevelsTubes
     * @param lodDistsTubes
     * @param lodDistsTubesHQ
     * @param tubesPerBatch number of tubes in one batch
     */
    public BallAndStickAOStrategy(int lodLevelsSpheres, int[] lodDistsSpheres, int[] lodDistsSpheresHQ, int sphereBatchSize,
                                  int lodLevelsTubes, int[] lodDistsTubes, int[] lodDistsTubesHQ, int tubesPerBatch) {
        aoTextures = new HashMap<>();
        spheresAOStrategy = new SphereAOStrategy(lodLevelsSpheres, lodDistsSpheres, lodDistsSpheresHQ, sphereBatchSize, true, aoTextures);
        tubesAOStrategy = new TubeAOStrategy(lodLevelsTubes, lodDistsTubes, lodDistsTubesHQ, tubesPerBatch, aoTextures);
        atomRadiusScale = 1f / 3f;
        highlightingRequirement = HighlightingRequirement.ENABLE;
        
        filterManager.addFilterListener(this);
        
        StructureController sc = Lookup.getDefault().lookup(StructureController.class);
        sc.addStructureModificationListener(this);
    }

    /**
     * Generates buffers for rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
        spheresAOStrategy.generateGeomBuffers(gl);
        tubesAOStrategy.generateGeomBuffers(gl);
    }

    /**
     * Attaches the proper shaders for balls and sticks rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    protected Effect generateEffect(GL2GL3 gl) throws IOException {
        spheresAOStrategy.generateEffect(gl);
        tubesAOStrategy.generateEffect(gl);
        // we don't render anything ourselves, we delegate instead, no effect needed
        return null;
    }

    /**
     * Deletes buffers and sets the gl to null.
     */
    @Override
    public void invalidateGeomBuffers() {
        spheresAOStrategy.invalidateGeomBuffers();
        tubesAOStrategy.invalidateGeomBuffers();
    }

    /**
     * Deletes shaders.
     */
    @Override
    public void invalidateShaders() {
        spheresAOStrategy.invalidateShaders();
        tubesAOStrategy.invalidateShaders();
    }

    /**
     * Renders spheres and tubes in the given gl.
     *
     * @param gl
     */
    @Override
    public void render(GL2GL3 gl) {
        // fall back to sphere strategy when rendering structure dynamics
        RenderManager rm = Lookup.getDefault().lookup(RenderManager.class);
        if (!rm.isAoInDynamicsEnabled() && renderableStructure.getStructure().isDynamic()) {
            if (fallbackStrategy == null) {
                fallbackStrategy = rm.getStructureRenderingStrategy(StructureRenderingType.STRUCTURE_BSTICKS);
            }
            fallbackStrategy.setStructure(renderableStructure);
            fallbackStrategy.render(gl);
            return;
        }
        
        AOTexture aoTexture = aoTextures.get(structure);
        if (aoTexture == null) {
            AOBuilder aoBuilder = Lookup.getDefault().lookup(AOBuilder.class);
            aoTexture = aoBuilder.createAOTexture(gl, renderableStructure, true, true, 1f / 3f, TubeAOStrategy.BOND_WIDTH, 10);
            aoTextures.put(structure, aoTexture);
        }

        spheresAOStrategy.render(gl);
        tubesAOStrategy.render(gl);
    }

    /**
     * Sets the corresponding selection to given strategies.
     *
     * @param rs rendered structure
     */
    @Override
    public void setStructure(RenderableStructure rs) {
        super.setStructure(rs);
        spheresAOStrategy.setStructure(rs);
        tubesAOStrategy.setStructure(rs);
    }

    @Override
    public void invalidate() {
        spheresAOStrategy.invalidate();
        tubesAOStrategy.invalidate();
        aoTextures.clear();
    }

    /**
     * Requests recomputation of the ambient occlusion texture for given
     * structure.
     *
     * @param structure
     */
    public void requestRecomputation(Structure structure) {
        if (aoTextures.containsKey(structure)) {
            deleteTexture(structure);
            aoTextures.remove(structure);
        }
    }
    
    private void deleteTexture(Structure structure) {
        AOTexture aot = aoTextures.get(structure);
        if (aot != null) {
            aot.deleteGLTextures();
        }
    }

    @Override
    public void removeStructure(RenderableStructure rs) {
        Structure struct = rs.getStructure();
        deleteTexture(struct);
        aoTextures.remove(struct);
    }

    @Override
    public void structureElementsAdded(Structure structure, List<? extends StructureElement> addedElements) {
        requestRecomputation(structure);
    }

    @Override
    public void structureElementsRemoved(Structure structure, List<? extends StructureElement> removedElements) {
        requestRecomputation(structure);
    }

    @Override
    public void structureFiltersChanged(Structure structure) {
        requestRecomputation(structure);
    }
    
}
