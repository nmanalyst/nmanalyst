package cz.caver.renderer.strategy.structure;

import com.jogamp.opengl.GL2GL3;
import cz.caver.renderer.effect.Effect;
import cz.caver.renderer.renderable.RenderableStructure;
import java.io.IOException;

/**
 * Strategy for Balls & Sticks rendering method. This strategy just employs
 * {@link SpheresStrategy} and {@link TubesStrategy}.
 */
public class BallAndStickStrategy extends StructureRenderingStrategy {

    /**
     * Strategy for rendering spheres.
     */
    private final SphereStrategy spheresStrategy;
    /**
     * Strategy for rendering tubes.
     */
    private final TubeStrategy tubesStrategy;

    /**
     * Strategy for rendering Balls and sticks - combines spheres and tubes.
     * @param sphereDivSteps division step of spheres
     * @param sphereBatchSize number of spheres in one batch
     * @param tubeSteps division step of tubes
     * @param tubesPerBatch number of tubes in one batch
     */
    public BallAndStickStrategy(int sphereDivSteps, int sphereBatchSize, int tubeSteps, int tubesPerBatch) {
        spheresStrategy = new SphereStrategy(sphereDivSteps, sphereBatchSize, true);
        tubesStrategy = new TubeStrategy(tubeSteps, tubesPerBatch);
    }

    /**
     * Generates buffers for rendering.
     * @param gl OpenGl context
     */
    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
        spheresStrategy.generateGeomBuffers(gl);
        tubesStrategy.generateGeomBuffers(gl);
    }

    /**
     * Attaches the proper shaders for balls and sticks rendering.
     * @param gl OpenGl context
     */
    @Override
    protected Effect generateEffect(GL2GL3 gl) throws IOException {
        spheresStrategy.generateEffect(gl);
        tubesStrategy.generateEffect(gl);
        // we don't render anything ourselves, we delegate instead, no effect needed
        return null;
    }

    /**
     * Deletes buffers and sets the context to null.
     */
    @Override
    public void invalidateGeomBuffers() {
        spheresStrategy.invalidateGeomBuffers();
        tubesStrategy.invalidateGeomBuffers();
    }

    /**
     * Deletes shaders.
     */
    @Override
    public void invalidateShaders() {
        spheresStrategy.invalidateShaders();
        tubesStrategy.invalidateShaders();
    }

    /**
     * Renders spheres and tubes in the given context.
     * @param gl
     */
    @Override
    public void render(GL2GL3 gl) {
        spheresStrategy.render(gl);
        tubesStrategy.render(gl);
    }

    @Override
    public void setStructure(RenderableStructure renderableStructure) {
        super.setStructure(renderableStructure);
        spheresStrategy.setStructure(renderableStructure);
        tubesStrategy.setStructure(renderableStructure);
    }

}
