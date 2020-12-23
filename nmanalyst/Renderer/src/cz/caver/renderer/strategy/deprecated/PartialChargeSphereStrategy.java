package cz.caver.renderer.strategy.deprecated;

import cz.caver.renderer.strategy.structure.DynamicLODStructureRenderingStrategy;
import com.caversoft.structure.color.StructureColorController;
import cz.caver.renderer.batch.SphereBatch;
import cz.caver.renderer.buffer.GeomBuffer;
import cz.caver.renderer.buffer.SphereBuffer;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import com.jogamp.opengl.GL2;
import com.jogamp.opengl.GL2GL3;
import org.openide.util.Lookup;

/**
 * Strategy for rendering spheres according to Partial charge.
 *
 * @author Júlia Murínová <author19@nmanalyst.invalid>
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 * 
 * @deprecated Not ported to modern GL yet.
 */
@Deprecated
public class PartialChargeSphereStrategy extends DynamicLODStructureRenderingStrategy {

    /**
     * Batch of spheres for rendering.
     */
    private SphereBatch[] sphereBatches;
    /**
     * Size of one batch.
     */
    private int batchSize;
    /**
     * Defines if SphereBatch is used for Sphere Strategy or Ball And Stick
     * Strategy. This is done because of different radii of spheres for each of
     * these strategies.
     */
    private boolean isBallsAndSticks;
    private StructureColorController colorController = null;
    
    /**
     * Strategy for rendering spheres of given division steps.
     *
     * @param lodLevels Number of levels of detail. (1 = dynamic LOD disabled)
     * @param lodDistTresholds Distance thresholds to determine, when to switch
     * on lower level of detail. Size of this array must equal lodLevels-1.
     * @param batchSize Size of one batch.
     */
    public PartialChargeSphereStrategy(int lodLevels, int[] lodDistTresholds, int batchSize, boolean isBallsAndSticks) {
        super(lodLevels, lodDistTresholds);
        this.batchSize = batchSize;
        this.isBallsAndSticks = isBallsAndSticks;
        sphereBatches = new SphereBatch[lodLevels];
        colorController = Lookup.getDefault().lookup(StructureColorController.class);
    }

    /**
     * Attaches the proper shaders for sphere rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    public GLSLProgram generateShaders(GL2GL3 gl) {
        if (gl == null) {
            throw new IllegalStateException("gl is null");
        }
        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/sphere.vert",
                "/resources/shaders/sphere.frag");
        pg.addParameter("batchSize", String.valueOf(batchSize));
        
        return pg.getProgram(gl);
    }

    /**
     * Rendering of batches of atoms.
     *
     * @param gl OpenGl gl
     */
    @Override
    public void render(GL2GL3 gl) {
        System.err.println("Not ported to modern GL yet");
//        StructureColorProfile colorProfile = (StructureColorProfile)colorController.getColorProfile(this.getColoringGroupName(),structure);
//
//        gl.glEnable(GL2.GL_CULL_FACE);
//        gl.glCullFace(GL2.GL_BACK);
//        gl.glEnableClientState(GL2.GL_TEXTURE_COORD_ARRAY);
//        gl.glEnableClientState(GL2.GL_VERTEX_ARRAY);
//
//        super.prepareRendering(gl);
//
//        int unifLoc = gl.glGetUniformLocation(GLSLUsableProgram.getCurrent().id, "toon");        
//        boolean toon = false;
//        gl.glUniform1i(unifLoc, toon ? 1 : 0);
//
//        for (int i = 0; i < lodLevels; i++) {
//            sphereBatches[i] = new SphereBatch(batchSize, getGeomBuffer(i).getFacetsCount()/ batchSize, isBallsAndSticks);
//        }
//        int index = 0;
//        for (Atom atom : structure.getAtoms()) {            
//            Vector3f position = structure.getAtomPosition(atom);
//            int level = getLODofPoint(position);
//            if (sphereBatches[level].isFull()) {
//                renderBatch(gl, level);
//            }
//            try {
//                //uses absolute value for the atom radius
//                //sphereBatches[level].add(position, index++, Math.abs(atom.getPartialCharge()), colorProfile.getColor(atom));
//                sphereBatches[level].add(atom, Math.abs(atom.getPartialCharge()), colorProfile);
//            } catch (BatchOverflowException ex) {
//                System.err.println("Batch overflowed: " + ex.getMessage());
//            }
//        }
//
//        // render last batch - if there is something to render.
//        for (int i = 0; i < lodLevels; i++) {
//            if (!sphereBatches[i].isEmpty()) {
//                renderBatch(gl, i);
//            }
//        }
//
//        //Cleanup
//        gl.glBindBuffer(GL2.GL_ARRAY_BUFFER, 0);
//        gl.glBindBuffer(GL2.GL_ELEMENT_ARRAY_BUFFER, 0);
//        //Disabling array for atoms coordinates and textures
//        gl.glDisableClientState(GL2.GL_VERTEX_ARRAY);
//        gl.glDisableClientState(GL2.GL_TEXTURE_COORD_ARRAY);
//        gl.glDisable(GL2.GL_TEXTURE_2D);
    }

    /**
     * Renders one batch and clears it after rendering.
     *
     * @param gl
     */
    private void renderBatch(GL2 gl, int level) {
        bindBuffer(level);
        sphereBatches[level].renderBatch(gl);
        sphereBatches[level].clearBatch();
    }
    
    //creates buffer
    @Override
    protected GeomBuffer createGeomBuffer(int level) {
        return new SphereBuffer(level, batchSize);
    }
}