package cz.caver.nma.renderer;

import com.caversoft.color.Color;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.structure.color.StructureColoringGroup;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.tertiary.AtomPositions;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2GL3;
import cz.caver.nma.NMAController;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.NMAs;
import cz.caver.renderer.batch.BatchOverflowException;
import cz.caver.renderer.batch.SphereBatch;
import cz.caver.renderer.buffer.SphereBuffer;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.strategy.structure.StructureRenderingStrategy;
import java.util.List;
import java.util.Optional;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;

/**
 * Strategy for rendering spheres.
 */
public class NMAVectorfieldStrategy extends StructureRenderingStrategy {

    private static final com.caversoft.log.Log LOG = new com.caversoft.log.Log(NMAVectorfieldStrategy.class);

    /**
     * Batch of spheres for rendering.
     */
    protected SphereBatch sphereBatch;
    /**
     * Size of one batch.
     */
    protected int batchSize;
    /**
     * Defines if SphereBatch is used for Sphere Strategy or Ball And Stick
     * Strategy. This is done because of different radii of spheres for each of
     * these strategies.
     */
    protected boolean isBallsAndSticks;
    /**
     * Number of division steps.
     */
    protected int divSteps;

    // current mode
    protected NMA mode;

    // fixed amplitude (linked with ModeTraj amplitude?)
    protected int amplitude;

    /**
     * Camera frustum for culling.
     */
    //private Frustum frustum;
    /**
     * Strategy for rendering spheres of given division steps.
     *
     * @param divSteps Number of divisions of sphere.
     * @param batchSize Size of one batch.
     */
    public NMAVectorfieldStrategy(int divSteps, int batchSize, boolean isBallsAndSticks) {
        this.divSteps = divSteps;
        this.batchSize = batchSize;
        this.isBallsAndSticks = isBallsAndSticks;
        atomRadiusScale = isBallsAndSticks ? 1f / 3f : 1f;

        registerColorable(StructureColoringGroup.ATOMS_AND_BONDS, ColoringGlobalType.STRUCTURE);
    }

    /**
     * Generates buffers for rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
        geomBuffer = new SphereBuffer(divSteps, batchSize);
        geomBuffer.generateGLBuffers(gl);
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
        atomRadiusScale = 1.0f;// TODO FIX

        gl.glDisable(GL.GL_CULL_FACE);

        prepareRendering(gl);

        sphereBatch = new SphereBatch(batchSize, geomBuffer.getFacetsCount() / batchSize, false); // TODO FIX

        //frustum = new Frustum();
        AtomPositions ap = structure.getAtomPositions();
        List<Vector3f> atomPositions = getCurrentAtomPositions();
//        int pdbOffset = structure.getAtom(0).getResidue().getSequenceNumber();
        List<Vector3f> modePositions = getCurrentModeVector();
        List<String> chains = getNMAsFromMode().getChainsFromAa();
        this.amplitude = 1;

        int count = 0;
        int snapAccess;
        for (Atom atom : getFilteredAtoms()) {
            count++;
            if (atom.isAlphaCarbon()) {
                /**
                 * Frustum culling according to the atom radius.
                 */
                /*
            * float radius =
            * elTypes.getElementType(atom.getElement()).getVDWRadius(); if
            * (!frustum.IsIntersect(atomPos.x, atomPos.y, atomPos.z, radius)) {
            * continue; }
                 */
                if (structure.getSnapshotCount() == 1) {
                    snapAccess = 0;
                } else {
                    snapAccess = (int) Math.ceil((double) structure.getSnapshotCount() / 2);
                }
                Vector3f position = ap.getPosition(atom.getId(), snapAccess);
                if (sphereBatch.isFull()) {
                    renderBatch(gl);
                }
                try {
//                Vector3f position = atomPositions.get(atom.getId());
                    Color color = getAtomColor(atom);
                    if (chains.contains(atom.getChain().getIdentifier())
                            && atom.getResidue().getId() < modePositions.size()) {
                        Vector3f modePosition = modePositions.get(atom.getResidue().getId());
                        Vector3f dire = new Vector3f(modePosition);
                        dire.normalize();
                        float radius = 0.1f;
                        Color c = new Color(0, 0, 180);
                        if (atom.isAlphaCarbon()) {
                            radius = 0.3f;
                            c = new Color(180, 0, 0);
                        }
                        float spheres = (float) Math.ceil(modePosition.length() * 200.f);

                        Vector3f temp = new Vector3f();
                        //                    position.x =+ position.scale(1/i);
                        temp.x = position.x;
                        temp.y = position.y;
                        temp.z = position.z;
                        sphereBatch.add(temp, radius, c);

                        for (int i = 1; i <= spheres; i++) {
                            temp = new Vector3f();
                            //                    position.x =+ position.scale(1/i);
                            temp.x = position.x + (dire.x * radius * i);
                            temp.y = position.y + (dire.y * radius * i);
                            temp.z = position.z + (dire.z * radius * i);

                            sphereBatch.add(temp, radius, c);

                            temp.x = position.x - (dire.x * radius * i);
                            temp.y = position.y - (dire.y * radius * i);
                            temp.z = position.z - (dire.z * radius * i);

                            sphereBatch.add(temp, radius, c);
                        }
                    }
                    if (count > 3) {
                        //break;
                    }

                } catch (BatchOverflowException ex) {
                    LOG.error("Batch overflowed: " + ex.getMessage());
                }
            }
        }

        /**
         * Render last batch - if there is something to render.
         */
        if (!sphereBatch.isEmpty()) {
            renderBatch(gl);
        }

        geomBuffer.unbind();
    }

    // get current mode
    protected List<Vector3f> getCurrentModeVector() {
//        if (mode != null) {
//            return mode.getModeArrayList();
//        } else {
        setMode();
        return mode.getModeArrayList();
//        }
    }

    // set the mode to be rendered
    public void setMode() {
        NMAController nmaCont = Lookup.getDefault().lookup(NMAController.class);
//        this.mode = nmaCont.getNMAResults(structure).get;
//        NMATopComponent nmaTop = Lookup.getDefault().lookup(NMATopComponent.class);
        //mode = nmaCont.getActiveModeByStruct();
        mode = nmaCont.getActiveModeByStruct(structure); // todo fix
    }

    public NMAs getNMAsFromMode() {
        NMAController nmaCont = Lookup.getDefault().lookup(NMAController.class);

        Optional<NMAResult> nmaResult = nmaCont.getLatestCompletedNMAResultByStructure(structure);
        if (nmaResult.isPresent() && nmaResult.get().getNMAs().getNMAList().contains(mode)) {
            return nmaResult.get().getNMAs();
        } else {
            return null;
        }
    }

    /**
     * Renders one batch and clears it after rendering.
     *
     * @param gl
     */
    protected void renderBatch(GL2GL3 gl) {
        sphereBatch.renderBatch(gl);
        sphereBatch.clearBatch();
    }

}
