package cz.caver.renderer.strategy.deprecated;

import cz.caver.renderer.strategy.selection.SelectionRenderingStrategy;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import com.jogamp.opengl.GL2GL3;

/**
 * @deprecated Not ported to modern GL yet.
 */
@Deprecated
public class SelectionBoundingBoxStrategy extends SelectionRenderingStrategy {

    /**
     * Color uniform location in the shader.
     */
    private int uniformColorLocation;

    /**
     * Generates buffers for rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
    }

    /**
     * Attaches the proper shaders for sphere rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    protected GLSLProgram generateShaders(GL2GL3 gl) {
        if (gl == null) {
            throw new IllegalStateException("gl is null");
        }
        
        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/selectionDots.vert",
                "/resources/shaders/selectionDots.frag");
        GLSLProgram program = pg.getProgram(gl);
        
        program.use();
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
        System.err.println("Not ported to modern GL yet");
//        if (structureSelection.getAtomCount() > 0) {
//            prepareRendering(gl);
//
//            //geomBuffers.employGLBuffers(false);
//            //gl.glBindBuffer(GL2.GL_ARRAY_BUFFER, 0);
//
//            gl.glEnable(GL2.GL_BLEND);
//            gl.glEnable(GL2.GL_LINES);
//            gl.glBlendFunc(GL2.GL_SRC_ALPHA, GL2.GL_ONE_MINUS_SRC_ALPHA);
//
//            gl.glLineWidth(2f);
//            Color color = colorProfile.getColor(SelectionColorController.uniformColoringType, structureSelection.getGlobalSelection().getId());
//            gl.glUniform3f(uniformColorLocation, color.getR(), color.getG(), color.getB());
//
//
//            for (Atom atom : structureSelection.getAtoms()) {
//                float l = (float) 0.75;
//                for (int i = 0; i < 8; i++) {
//                    Vector3f a = structureSelection.getStructure().getBoundaries(atom).get(i);
//                    gl.glBegin(GL2.GL_LINES);
//                    gl.glVertex3f(a.x, a.y, a.z);
//                    if ((i == 0) || (i == 1) || (i == 4) || (i == 5)) {
//                        gl.glVertex3f(a.x + l, a.y, a.z);
//                    } else {
//                        gl.glVertex3f(a.x - l, a.y, a.z);
//                    }
//                    gl.glVertex3f(a.x, a.y, a.z);
//                    if (i < 4) {
//                        gl.glVertex3f(a.x, a.y + l, a.z);
//                    } else {
//                        gl.glVertex3f(a.x, a.y - l, a.z);
//                    }
//                    gl.glVertex3f(a.x, a.y, a.z);
//                    if (i % 2 == 0) {
//                        gl.glVertex3f(a.x, a.y, a.z + l);
//                    } else {
//                        gl.glVertex3f(a.x, a.y, a.z - 1);
//                    }
//                    gl.glEnd();
//                }
//            }
//
//            /*FloatBuffer vertexCoords = BufferUtil.newFloatBuffer(structureSelection.getAtomCount() * 24);
//             for (Atom a : structureSelection.getAtoms()) {
//             float rad = DataModel.getElementVDWRadius(a);
//             float line = rad/12;
//             vertexCoords.put(a.getPosition().x-rad);
//             vertexCoords.put(a.getPosition().y-rad);
//             vertexCoords.put(a.getPosition().z-rad);
//
//             vertexCoords.put(a.getPosition().x+rad);
//             vertexCoords.put(a.getPosition().y-rad);
//             vertexCoords.put(a.getPosition().z-rad);
//
//             vertexCoords.put(a.getPosition().x+rad);
//             vertexCoords.put(a.getPosition().y-rad);
//             vertexCoords.put(a.getPosition().z+rad);
//
//             vertexCoords.put(a.getPosition().x-rad);
//             vertexCoords.put(a.getPosition().y-rad);
//             vertexCoords.put(a.getPosition().z+rad);
//
//             vertexCoords.put(a.getPosition().x-rad);
//             vertexCoords.put(a.getPosition().y+rad);
//             vertexCoords.put(a.getPosition().z-rad);
//
//             vertexCoords.put(a.getPosition().x+rad);
//             vertexCoords.put(a.getPosition().y+rad);
//             vertexCoords.put(a.getPosition().z-rad);
//
//             vertexCoords.put(a.getPosition().x+rad);
//             vertexCoords.put(a.getPosition().y+rad);
//             vertexCoords.put(a.getPosition().z+rad);
//
//             vertexCoords.put(a.getPosition().x-rad);
//             vertexCoords.put(a.getPosition().y+rad);
//             vertexCoords.put(a.getPosition().z+rad);
//
//             }
//             vertexCoords.rewind();
//
//             gl.glEnableClientState(GL2.GL_VERTEX_ARRAY);
//
//             gl.glVertexPointer(3, GL2.GL_FLOAT, 0, vertexCoords);
//
//             //gl.glPointSize(8.0f);
//             gl.glUniform3f(uniformColorLocation, 0.137f, 0.298f, 0.408f);
//             //gl.glUniform3f(uniformColorLocation, 0.976f, 0.5f, 0f);
//             gl.glDrawArrays(GL2.GL_LINES, 0, structureSelection.getAtomCount()*8);
//             //gl.glPointSize(4.0f);
//             //gl.glUniform3f(uniformColorLocation, structureSelection.getColor().x, structureSelection.getColor().y, structureSelection.getColor().z);
//             //gl.glUniform3f(uniformColorLocation, 0.976f, 0.5f, 0f);
//             //gl.glDrawArrays(GL2.GL_POINTS, 0, structureSelection.getAtomCount());
//
//             //TODO comment
//             //gl.glDisableClientState(GL2.GL_VERTEX_ARRAY);*/
//            gl.glDisable(GL2.GL_BLEND);
//            gl.glDisable(GL2.GL_LINES);
//        }
    }
}
