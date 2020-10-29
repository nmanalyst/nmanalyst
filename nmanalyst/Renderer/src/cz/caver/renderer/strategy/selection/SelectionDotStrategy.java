package cz.caver.renderer.strategy.selection;

import com.caversoft.color.Color;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.structure.primary.Atom;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2GL3;
import cz.caver.controller.selection.color.SelectionColorController;
import cz.caver.controller.selection.color.SelectionColoringGroup;
import cz.caver.renderer.buffer.PointBuffer;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import java.util.ArrayList;
import java.util.List;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;

/**
 * Strategy for rendering selected atoms as dots.
 */
public class SelectionDotStrategy extends SelectionRenderingStrategy {

    private static final int POINT_BATCH_SIZE = 256;
    
    /**
     * Color uniform location in the shader.
     */
    private int uniformColorLocation;
    /**
     * Point batch.
     */
    private List<Vector3f> pointBatch = new ArrayList<>();

    public SelectionDotStrategy() {
        registerColorable(SelectionColoringGroup.ATOMS_AND_BONDS, ColoringGlobalType.SELECTION);
    }
    
    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
        geomBuffer = new PointBuffer(POINT_BATCH_SIZE);
        geomBuffer.generateGLBuffers(gl);
    }
    
    @Override
    protected GLSLProgram generateShaders(GL2GL3 gl) {
        if (gl == null) {
            throw new IllegalStateException("gl is null");
        }
        
        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/selectionDots.vert",
                "/resources/shaders/selectionDots.frag");
        GLSLProgram program = pg.getProgram(gl);
        
        uniformColorLocation = program.getUniformLocation("color");
        
        return program;
    }

    /**
     * Rendering of batches of atoms.
     *
     * @param gl OpenGl gl
     */
    @Override
    public void render(GL2GL3 gl) {
        if (structureSelection.getAtomCount() == 0) {
            return;
        }
        
        prepareRendering(gl);

        /*FloatBuffer vertexCoords = GLBuffers.newDirectFloatBuffer(structureSelection.getAtomCount() * 3);
        //System.out.println("--");
        for (Atom a : structureSelection.getAtoms()) {
            //System.out.println("Dots atom: " + a + ", position: " + a.getPosition());
            //if ((a.getPosition().x != 0f) && (a.getPosition().y != 0f) && (a.getPosition().z != 0f)) {
            //System.out.println(a.getPosition().x + ", " + a.getPosition().y + ", " + a.getPosition().z);
            Vector3f p = a.getPosition();

            if(p == null)
                continue;

            vertexCoords.put(p.x);
            vertexCoords.put(p.y);
            vertexCoords.put(p.z);
            //} else {
            //}
        }
        vertexCoords.rewind();*/
        
        List<Vector3f> atomPositions = getCurrentAtomPositions();
        
        for (Atom atom : getFilteredAtoms()) {
            Vector3f p = atomPositions.get(atom.getId());
            if (p == null) {
                continue;
            }
            if (pointBatch.size() == POINT_BATCH_SIZE) {
                renderBatch(gl);
                pointBatch.clear();
            }
            pointBatch.add(p);
        }

        if (!pointBatch.isEmpty()) {
            renderBatch(gl);
            pointBatch.clear();
        }
        
        geomBuffer.unbind();
    }
    
    private void renderBatch(GL2GL3 gl) {
        ((PointBuffer) geomBuffer).updatePositions(pointBatch);
        
        // TODO move to render state manager
        gl.glEnable(GL.GL_SAMPLE_ALPHA_TO_COVERAGE);
        
        gl.glPointSize(8.0f);
        gl.glUniform3f(uniformColorLocation, 0.137f, 0.298f, 0.408f);
        //gl.glUniform3f(uniformColorLocation, 0.976f, 0.5f, 0f);
        gl.glDrawArrays(GL.GL_POINTS, 0, pointBatch.size());
        
        //Color color = colorProfile.getColor(SelectionColorController.uniformColoringType, structureSelection.getGlobalSelection().getId());
        SelectionColorController colorController = Lookup.getDefault().lookup(SelectionColorController.class);
        Color color = colorProfile.getColor(
                colorController.getDefaultColoringStrategy(SelectionColorController.getDefault().UNIFORM_COLORING_TYPE),
                structureSelection.getGlobalSelection().getId());

        gl.glPointSize(4.0f);
        gl.glUniform3f(uniformColorLocation, color.getR(), color.getG(), color.getB());
        gl.glDrawArrays(GL.GL_POINTS, 0, pointBatch.size());
        
        // TODO move to render state manager
        gl.glDisable(GL.GL_SAMPLE_ALPHA_TO_COVERAGE);
    }
    
}
