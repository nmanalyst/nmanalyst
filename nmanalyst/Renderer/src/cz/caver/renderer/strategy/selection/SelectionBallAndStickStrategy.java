package cz.caver.renderer.strategy.selection;

import cz.caver.renderer.renderable.RenderableStructureSelection;
import com.jogamp.opengl.GL2GL3;
import cz.caver.renderer.effect.Effect;
import java.io.IOException;

/**
 * Strategy for Balls & Sticks selection rendering.
 */
public class SelectionBallAndStickStrategy extends SelectionRenderingStrategy {

    /**
     * Strategy for rendering spheres.
     */
    private SelectionSphereStrategy sphereStrategy;
    /**
     * Strategy for rendering tubes.
     */
    private SelectionTubeStrategy tubeStrategy;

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
    public SelectionBallAndStickStrategy(int lodLevelsSpheres, int[] lodDistsSpheres, int[] lodDistsSpheresHQ, int sphereBatchSize,
            int lodLevelsTubes, int[] lodDistsTubes, int[] lodDistsTubesHQ, int tubesPerBatch) {
        sphereStrategy = new SelectionSphereStrategy(lodLevelsSpheres, lodDistsSpheres, lodDistsSpheresHQ, sphereBatchSize, true);
        tubeStrategy = new SelectionTubeStrategy(lodLevelsTubes, lodDistsTubes, lodDistsTubesHQ, tubesPerBatch);
    }

    /**
     * Generates buffers for rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
        sphereStrategy.generateGeomBuffers(gl);
        tubeStrategy.generateGeomBuffers(gl);
    }

    @Override
    protected Effect generateEffect(GL2GL3 gl) throws IOException {
        sphereStrategy.generateEffect(gl);
        tubeStrategy.generateEffect(gl);
        // we don't render anything ourselves, we delegate instead, no effect needed
        return null;
    }

    /**
     * Deletes buffers and sets the gl to null.
     */
    @Override
    public void invalidateGeomBuffers() {
        sphereStrategy.invalidateGeomBuffers();
        tubeStrategy.invalidateGeomBuffers();
    }

    /**
     * Deletes shaders.
     */
    @Override
    public void invalidateShaders() {
        sphereStrategy.invalidateShaders();
        tubeStrategy.invalidateShaders();
    }

    /**
     * Renders spheres and tubes in the given gl.
     *
     * @param gl
     */
    @Override
    public void render(GL2GL3 gl) {
        sphereStrategy.render(gl);
        tubeStrategy.render(gl);
    }

    @Override
    public void setRenderableStructureSelection(RenderableStructureSelection renderableStructureSelection) {
        sphereStrategy.setRenderableStructureSelection(renderableStructureSelection);
        tubeStrategy.setRenderableStructureSelection(renderableStructureSelection);
        this.renderableStructureSelection = renderableStructureSelection;
        this.structureSelection = renderableStructureSelection.getStructureSelection();
    }

    @Override
    public void invalidate() {
        sphereStrategy.invalidate();
        tubeStrategy.invalidate();
    }
    
}
