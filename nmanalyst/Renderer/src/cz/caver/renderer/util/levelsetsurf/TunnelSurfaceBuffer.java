package cz.caver.renderer.util.levelsetsurf;

import com.caversoft.color.Color;
import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.tunnel.color.TunnelColorProfile;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.renderer.buffer.ColoredVertexBuffer;
import java.util.List;

/**
 * TODO JavaDoc
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class TunnelSurfaceBuffer extends ColoredVertexBuffer {
    
    public TunnelSurfaceBuffer(Mesh mesh) {
        super(mesh);
    }
    
    public void setColors(Tunnel tunnel, TunnelColorProfile colorProfile) {
        List<Color> colors = colorProfile.getColors(vertices, tunnel);
        setColors(colors);
    }
    
}
