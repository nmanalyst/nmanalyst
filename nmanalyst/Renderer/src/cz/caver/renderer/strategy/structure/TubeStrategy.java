package cz.caver.renderer.strategy.structure;

import com.caversoft.color.ColoringGlobalType;
import com.caversoft.structure.color.StructureColoringGroup;
import com.caversoft.structure.primary.Bond;
import com.caversoft.structure.primary.Chain;
import com.jogamp.opengl.GL;
import cz.caver.renderer.batch.BatchOverflowException;
import cz.caver.renderer.batch.StickBatch;
import cz.caver.renderer.buffer.TubeBuffer;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import com.jogamp.opengl.GL2GL3;
import java.util.Map;
import java.util.Set;

/**
 * Strategy for rendering tubes (used for Balls and Sticks strategy).
 */
public class TubeStrategy extends StructureRenderingStrategy {

    /**
     * Number of division steps.
     */
    private int divSteps;
    /**
     * Size of one batch.
     */
    private int batchSize;
    /**
     * Object of tube batch for rendering.
     */
    private StickBatch tubeBatch;
    /**
     * Frustum for tubes culling.
     */
    //Frustum frustum;
    /**
     * Vector of tube direction. Used for frustum culling.
     */
    //private Vector3f direction = new Vector3f();
    private int tubesPerBatch;

    /**
     * Strategy for rendering tubes of given division steps.
     *
     * @param divEps Treshold for merging adjacent vertices.
     * @param divSteps Number of divisions of tube.
     * @param batchSize Size of one batch.
     */
    public TubeStrategy(int divSteps, int tubesPerBatch) {
        this.divSteps = divSteps;
        this.tubesPerBatch = tubesPerBatch;
        this.batchSize = 2 * tubesPerBatch;
        
        registerColorable(StructureColoringGroup.ATOMS_AND_BONDS, ColoringGlobalType.STRUCTURE);
    }

    /**
     * Generates buffers for rendering.
     *
     * @param gl OpenGl context
     */
    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
        geomBuffer = new TubeBuffer(divSteps, tubesPerBatch);
        geomBuffer.generateGLBuffers(gl);
    }

    /**
     * Attaches the proper shaders for tube rendering.
     *
     * @param gl OpenGl context
     */
    @Override
    protected GLSLProgram generateShaders(GL2GL3 gl) {
        if (gl == null) {
            throw new IllegalStateException("Context is null");
        }

        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/stick.vert",
                "/resources/shaders/stick.frag");
        pg.addParameter("batchSize", String.valueOf(batchSize));
        pg.addParameter("bondWidth", "0.2");
        pg.addParameter("scaleS", "1.0");
        pg.addParameter("offsetS", "0.0");
        
        return pg.getProgram(gl);
    }

    /**
     * Rendering of batches of atoms.
     *
     * @param gl OpenGl context
     */
    @Override
    public void render(GL2GL3 gl) {
        gl.glDisable(GL.GL_CULL_FACE);
        
        prepareRendering(gl);

        tubeBatch = new StickBatch(batchSize, geomBuffer.getFacetsCount() / tubesPerBatch);

        //frustum = new Frustum();
        Map<Chain, Set<Bond>> bonds = getFilteredBonds();

        for (Set<Bond> ch : bonds.values()) {
            for (Bond b : ch) {
                //Vector3f atomAPos = atomA.getPosition(0);
                //Vector3f atomBPos = atomB.getPosition(0);

                /**
                 * Frustum culling according to the stick length.
                 */
                //direction.x = atomBPos.x - atomAPos.x;
                //direction.y = atomBPos.y - atomAPos.y;
                //direction.z = atomBPos.z - atomAPos.z;
                /*float dirL = direction.length();
                 if (!frustum.IsIntersect(atomAPos.x + direction.x * 0.5f, atomAPos.y + direction.y * 0.5f, atomAPos.z + direction.z * 0.5f, dirL)) {
                 continue;
                 }*/
                if (tubeBatch.isAlmostFull() || tubeBatch.isFull()) {
                    renderBatch(gl);
                }
                try {
                    tubeBatch.add(b.getFirstAtom(), b.getSecondAtom(), getAtomColor(b.getFirstAtom()), getAtomColor(b.getSecondAtom()));
                } catch (BatchOverflowException ex) {
                    System.err.println("Batch overflowed:" + ex.getMessage());
                }
            }
        }
//        while (it.hasNext()) {
//            Atom atom = it.next();
//            Position pos1 = atom.getPosition(dynamics.getActualFrame());
//
//            if (dynamics.isRunning()) {
//                Position pos1B = atom.getPosition(dynamics.getSuccessiveFrame());
//                atomPos.x = pos1.getX() + (pos1B.getX() - pos1.getX()) * (dynamics.getCoef());
//                atomPos.y = pos1.getY() + (pos1B.getY() - pos1.getY()) * (dynamics.getCoef());
//                atomPos.z = pos1.getZ() + (pos1B.getZ() - pos1.getZ()) * (dynamics.getCoef());
//
//                pos1B.release();
//            } else {
//                atomPos.x = pos1.getX();
//                atomPos.y = pos1.getY();
//                atomPos.z = pos1.getZ();
//            }


//            if (plane != null && plane.collideSphere(atomPos.x, atomPos.y, atomPos.z, radius) < 0.0f)
//                continue;

        // vloz do buffra, a ak je plny renderu davku
//            if (!addAtomToBatch(atomPos.x, atomPos.y, atomPos.z, getRadiusManager().getAtomRadiusId(atom.getType()),
//                    mat.getAtomColorId(atom))) {
//                renderBatch(context, mat);
//            }
//
//            pos1.release();
//            atom.release();
//        }


        /*
         * Render last batch - if there is something to render.
         */
        if (!tubeBatch.isEmpty()) {
            renderBatch(gl);
        }

        geomBuffer.unbind();
    }

    /**
     * Renders one batch and clears it after rendering.
     *
     * @param gl
     */
    private void renderBatch(GL2GL3 gl) {
        tubeBatch.renderBatch(gl);
        tubeBatch.clearBatch();
    }
    
}
