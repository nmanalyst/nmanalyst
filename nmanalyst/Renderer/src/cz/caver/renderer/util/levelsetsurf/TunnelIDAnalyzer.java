package cz.caver.renderer.util.levelsetsurf;

import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.structure.Structure;
import com.caversoft.tunnel.color.TunnelColorController;
import com.caversoft.tunnel.color.TunnelColorProfile;
import com.caversoft.tunnel.color.TunnelColoringGroup;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.controller.settings.SettingsController;
import java.util.ArrayList;
import java.util.List;
import javax.vecmath.Vector4f;
import org.openide.util.Lookup;

/**
 * TODO JavaDoc
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class TunnelIDAnalyzer extends AbstractLSMSAdapter<Tunnel, TunnelSurfaceBuffer> {

    private final SettingsController settingsController = Lookup.getDefault().lookup(SettingsController.class);
    
    public float probeSize;

    @Override
    public Structure getStructure(Tunnel id) {
        return id.getStructure();
    }

    @Override
    public List<Vector4f> getSphereList(Tunnel id) {
        int frame = getStructure(id).getNearestSnaphotId();
        return getSphereList(id, frame);
    }
    
    public List<Vector4f> getSphereList(Tunnel id, int frame) {
        List<TunnelSnapshot> snList = id.getTunnelsInSnapshot(frame);
        List<Vector4f> spheres = new ArrayList<>();
        for (TunnelSnapshot sn : snList) {
            spheres.addAll(sn.getSpheres(settingsController.getChannelSphereRadiusLimit()));
        }
        return spheres;
    }

    @Override
    public float getProbeSize(Tunnel id) {
        return probeSize;
    }

    @Override
    public TunnelSurfaceBuffer newBuffer(Mesh mesh) {
        return new TunnelSurfaceBuffer(mesh);
    }

    @Override
    public void setColors(TunnelSurfaceBuffer buffer, Tunnel tunnel) {
        TunnelColorController tcc = Lookup.getDefault().lookup(TunnelColorController.class);
        TunnelColorProfile colorProfile = (TunnelColorProfile) tcc.getColorProfile(TunnelColoringGroup.SURFACE, tunnel);
        
        buffer.setColors(tunnel, colorProfile);
    }
    
}
