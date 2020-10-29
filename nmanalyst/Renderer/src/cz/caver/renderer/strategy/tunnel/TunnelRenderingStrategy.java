package cz.caver.renderer.strategy.tunnel;

import com.caversoft.tunnel.color.TunnelColorController;
import com.caversoft.tunnel.color.TunnelColorProfile;
import com.caversoft.tunnel.model.Tunnel;
import com.jogamp.opengl.GL2GL3;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.buffer.GeomBuffer;
import cz.caver.renderer.glsl.GLSLUniformManager;
import cz.caver.renderer.renderable.RenderableStructure;
import cz.caver.renderer.renderable.RenderableTunnel;
import cz.caver.renderer.strategy.AbstractRenderingStrategy;
import javax.vecmath.Matrix4f;
import org.openide.util.Lookup;

/**
 * Defines a strategy for tunnel rendering.
 * 
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class TunnelRenderingStrategy extends AbstractRenderingStrategy {

    /**
     * Tunnel to be rendered.
     */
    protected Tunnel tunnel;
    protected RenderableTunnel renderableTunnel;
    protected TunnelColorProfile colorProfile;

    public void setTunnel(RenderableTunnel renderableTunnel) {
        this.tunnel = renderableTunnel.getTunnel();
        this.renderableTunnel = renderableTunnel;
        this.colorProfile = (TunnelColorProfile) TunnelColorController.getDefault()
                .getColorProfile(this.getColoringGroup(), tunnel);
    }

    /**
     *
     * @param renderableTunnel
     */
    public void removeTunnel(RenderableTunnel renderableTunnel) {
        // do nothing
    }
    
    // TODO this forces every impl strategy to implmenent this method, but is this good design?
    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
        throw new UnsupportedOperationException("Not supported yet.");
    }
    
    @Override
    protected void prepareRendering(GL2GL3 gl) {
        setStructureMatrix();
        super.prepareRendering(gl);
    }
    
    @Override
    protected void prepareRendering(GL2GL3 gl, GeomBuffer buffer) {
        setStructureMatrix();
        super.prepareRendering(gl, buffer);
    }

    @Override
    protected void prepareRendering(GL2GL3 gl, int pass) {
        setStructureMatrix();
        super.prepareRendering(gl, pass);
    }
    
    @Override
    protected void prepareRendering(GL2GL3 gl, String techniqueName) {
        setStructureMatrix();
        super.prepareRendering(gl, techniqueName);
    }
    
    private void setStructureMatrix() {
        // model matrix of a structure containing the tunnel is used since the
        // coordinates of the tunnel are in space of its structure 
        RenderManager rm = Lookup.getDefault().lookup(RenderManager.class);
        RenderableStructure rs = rm.getRenderableStructure(renderableTunnel.getTunnel().getStructure());
        Matrix4f model = new Matrix4f(rs.getTransformation());
        model.transpose();
        GLSLUniformManager.getInstance().setModelMatrix(model);
    }
    
}
