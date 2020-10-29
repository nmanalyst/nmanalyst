package cz.caver.renderer.batch;

import com.caversoft.color.Color;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.strategy.ColoringStrategy;
import com.caversoft.structure.primary.Atom;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2GL3;
import cz.caver.controller.selection.color.SelectionColorController;
import cz.caver.controller.selection.color.SelectionUniformColoringStrategy;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLUsableProgram;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.openide.util.Lookup;

/**
 * One batch of spheres for rendering.
 */
public class SphereBatch extends AbstractBatch {

    /**
     * Defines if SphereBatch is used for Sphere Strategy or Ball And Stick
     * Strategy. This is done because of different radii of spheres for each of
     * these strategies.
     */
    private final boolean isBallsAndSticks;
    /**
     * Number of sphere facets.
     */
    private final int sphereFacetsCount;

    /**
     * Creates one batch for spheres.
     *
     * @param batchCapacity size of one batch
     * @param sphereFacetsCount number of facets of sphere
     */
    public SphereBatch(int batchCapacity, int sphereFacetsCount, boolean isBallsAndSticks) {
        super(batchCapacity);
        this.sphereFacetsCount = sphereFacetsCount;
        this.isBallsAndSticks = isBallsAndSticks;
    }

    /**
     * Adds one atom's rendering data (position, radius, color) into the batch.
     *
     * @param position
     * @param radius
     * @param color
     * 
     * @throws BatchOverflowException when trying to add data into full batch
     */
    public void add(Vector3f position, float radius, Color color) throws BatchOverflowException {
        if (isFull()) {
            throw new BatchOverflowException();
        }
        if (position == null) {
            return;
        }

        // position of atom are added to the batch
        addPosition(position);
        // atom radius is added to the batch
        radii.put(radius);
        // color components of the atom are added to the batch
        addColor(color);
        // current batch size is incremented
        incrementCurrentBatchSize();
    }

    /**
     * Adds one atom's rendering data (position, radius, color) into the batch.
     *
     * @param selectionId
     * @param position
     * @param radius
     * @param color
     * @param profile
     * 
     * @throws BatchOverflowException when trying to add data into full batch
     */
    public void add(int selectionId, Vector3f position, float radius, Color color, ColorProfile profile)
            throws BatchOverflowException {
        
        if (isFull()) {
            throw new BatchOverflowException();
        }
        if (position == null) {
            return;
        }

        // position of atom are added to the batch
        addPosition(position);
        // atom radius is added to the batch
        radii.put(radius);
        
        // color components of the atom are added to the batch
        SelectionColorController scc = Lookup.getDefault().lookup(SelectionColorController.class);
        ColoringStrategy uniform = scc.getColoringStrategy(SelectionColorController.getDefault().UNIFORM_COLORING_TYPE,
                SelectionUniformColoringStrategy.NAME);
        if (profile.getColoringStrategy() == uniform) {
            addColor(profile.getColor(selectionId));
        } else {
            addColor(color);
        }
        
        // current batch size is incremented
        incrementCurrentBatchSize();
    }

    public void add(Atom atom, float atomRadius, Color color) throws BatchOverflowException {
        if (isFull()) {
            throw new BatchOverflowException();
        }
        Vector3f p = atom.getPosition();

        if (p == null) {
            return;
        }

        // position of atom are added to the batch
        addPosition(p);
        // atom radius is added to the batch
        radii.put(atomRadius);
        // color components of the atom are added to the batch
        addColor(color);
        // current batch size is incremented
        incrementCurrentBatchSize();
    }

    /**
     * Adds one atom's rendering data (position, radius, color) into the batch.
     * Scales the colors.
     *
     * @param atom
     * @param radius
     * @param color
     * @param highlight
     * 
     * @throws BatchOverflowException when trying to add data into full batch
     */
    public void add(Atom atom, float radius, Color color, float highlight) throws BatchOverflowException {
        if (isFull()) {
            throw new BatchOverflowException();
        }
        
        Vector3f p = atom.getPosition();
        if (p == null) {
            return;
        }

        // position of atom are added to the batch
        positions.put(p.x);
        positions.put(p.y);
        positions.put(p.z);
        // atom radius is added to the batch
        radii.put(radius);
        // color components of the atom are added to the batch
        float c = Math.min(color.getR() + highlight, 1f);
        colors.put(c);
        c = Math.min(color.getG() + highlight, 1f);
        colors.put(c);
        c = Math.min(color.getB() + highlight, 1f);
        colors.put(c);
        
        // current batch size is incremented
        incrementCurrentBatchSize();
    }

    public void add(Vector4f sphere, Color color) throws BatchOverflowException {
        add(sphere, color, 1f);
    }

    public void add(Vector4f sphere, Color color, float scale) throws BatchOverflowException {
        if (isFull()) {
            throw new BatchOverflowException();
        }
        
        // position of atom are added to the batch
        positions.put(sphere.x);
        positions.put(sphere.y);
        positions.put(sphere.z);
        // atom radius is added to the batch
        radii.put(sphere.w * scale);
        // color components of the atom are added to the batch
        colors.put(color.getR());
        colors.put(color.getG());
        colors.put(color.getB());
        
        // current batch size is incremented
        incrementCurrentBatchSize();
    }

    /**
     * Renders the given batch. Sends the uniform parameters (positions, colors,
     * radii) of the batch to shaders.
     *
     * @param gl OpenGL gl
     */
    @Override
    public void renderBatch(GL2GL3 gl) {
        positions.rewind();
        radii.rewind();
        colors.rewind();

        GLSLProgram program = GLSLUsableProgram.getCurrent();
        
        // set positions
        program.setUniformArray3("positions", getCurrentBatchSize(), positions);
        // set radii
        program.setUniformArray("radii", getCurrentBatchSize(), radii);
        // set colors
        program.setUniformArray3("colors", getCurrentBatchSize(), colors);
        // set sphere scale
        float scale = isBallsAndSticks ? 1.0f / 3 : 1.0f;
        program.setUniform("scaleF", scale);

        // render batch
        gl.glDrawElements(GL.GL_TRIANGLES, getCurrentBatchSize() * sphereFacetsCount * 3, GL.GL_UNSIGNED_INT, 0);
    }
    
}
