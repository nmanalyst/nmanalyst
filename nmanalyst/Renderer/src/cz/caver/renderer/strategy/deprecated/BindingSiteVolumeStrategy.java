package cz.caver.renderer.strategy.deprecated;

import com.caversoft.sites.Site;
import com.caversoft.sites.SiteController;
import com.caversoft.sites.SiteSource;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import cz.caver.renderer.batch.SphereBatch;
import cz.caver.renderer.buffer.SphereBuffer;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.renderable.RenderableStructure;
import cz.caver.renderer.strategy.structure.StructureRenderingStrategy;
import java.util.ArrayList;
import java.util.List;
import com.jogamp.opengl.GL2GL3;
import javax.vecmath.Point3f;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.openide.util.Lookup;

/**
 *
 * @author Filip Volner <author12@nmanalyst.invalid>
 * 
 * @deprecated Not ported to modern GL yet.
 */
@Deprecated
public class BindingSiteVolumeStrategy extends StructureRenderingStrategy {

    private int divSteps;
    private int batchSize;

    private SphereBatch sphereBatch;

    List<Vector4f> spheres = new ArrayList<>();

    public BindingSiteVolumeStrategy(int divSteps, int batchSize) {
        this.divSteps = divSteps;
        this.batchSize = batchSize;
    }

    @Override
    public void setStructure(RenderableStructure renderableStructure) {
        this.structure = renderableStructure.getStructure();

        List<Vector4f> sitesVolumePoints = getVolumePointsForSites();

        if (sitesVolumePoints.isEmpty()) {
            return;
        }

        spheres = sitesVolumePoints;
    }

    private List<Vector4f> getVolumePointsForSites() {
        List<Vector4f> sitesVolumePoints = new ArrayList<>();

        SiteController sc = Lookup.getDefault().lookup(SiteController.class);
        for (Site site : sc.getSites(this.structure)) {
            Vector4f volumePoint = getVolumePointForSite(site);
            if (volumePoint != null) {
                sitesVolumePoints.add(volumePoint);
            }
        }

        return sitesVolumePoints;
    }

    private Vector4f getVolumePointForSite(Site site) {
        if (site.getSource() != SiteSource.FPOCKET) {
            return null;
        }

        site.calculatePosition();
        Vector3f sitePosition = site.getPosition();
        float radius = getSiteRadius(sitePosition, site);

        return new Vector4f(sitePosition.x, sitePosition.y, sitePosition.z, radius);
    }

    private float getSiteRadius(Vector3f sitePosition, Site site) {
        float radius = 0f;
        Point3f siteCenter = new Point3f(sitePosition.x, sitePosition.y, sitePosition.z);
        for (Atom atom : site.getAtoms()) {
            radius = a(atom, siteCenter, radius);
        }
        for (Residue residue : site.getResidues()) {
            for (Atom a : residue.getAtoms()) {
                radius = a(a, siteCenter, radius);
            }
        }
        return radius;
    }

    private float a(Atom atom, Point3f siteCenter, float radius) {
        Vector3f atomPosition = atom.getFirstSnapshotPosition();
        Point3f atomPoint = new Point3f(atomPosition.x, atomPosition.y, atomPosition.z);
        if (siteCenter.distance(atomPoint) > radius) {
            radius = siteCenter.distance(atomPoint);
        }
        return radius;
    }

    /**
     * Attaches the proper shaders for sphere rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
        geomBuffer = new SphereBuffer(divSteps, batchSize);
        geomBuffer.generateGLBuffers(gl);
    }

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

    @Override
    public void render(GL2GL3 gl) {
        System.err.println("Not ported to modern GL yet");
        
//        gl.glDisable(GL2.GL_CULL_FACE);
//        gl.glEnableClientState(GL2.GL_TEXTURE_COORD_ARRAY);
//        gl.glEnableClientState(GL2.GL_VERTEX_ARRAY);
//
//        super.prepareRendering(gl);
//
//        sphereBatch = new SphereBatch(batchSize, geomBuffer.getFacetsCount() / batchSize, false);
//
//        Color color = Color.RED;
//
//        for (Vector4f sphere : spheres) {
//
//            if (sphereBatch.isFull()) {
//                sphereBatch.renderBatch(gl);
//                sphereBatch.clearBatch();
//            }
//            try {
//                sphereBatch.add(sphere, color);
//            } catch (BatchOverflowException ex) {
//                System.err.println("Batch overflowed: " + ex.getMessage());
//            }
//        }
//
//        if (!sphereBatch.isEmpty()) {
//            sphereBatch.renderBatch(gl);
//            sphereBatch.clearBatch();
//        }
//
//        gl.glBindBuffer(GL2.GL_ARRAY_BUFFER, 0);
//        gl.glBindBuffer(GL2.GL_ELEMENT_ARRAY_BUFFER, 0);
//
//        gl.glDisableClientState(GL2.GL_VERTEX_ARRAY);
//        gl.glDisableClientState(GL2.GL_TEXTURE_COORD_ARRAY);
    }
}
