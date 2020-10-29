package cz.caver.controller.devel;

import com.caversoft.color.ColorProfile;
import com.caversoft.structure.primary.Atom;
import com.caversoft.sites.Site;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.tunnel.model.TunnelSnapshot;
import com.caversoft.tunnel.controller.TunnelController;
import java.util.List;
import java.util.Set;
import org.openide.util.Lookup;

/**
 *
 * @author ondra
 */
public class ChannelsToChannelSet {

    public static TunnelResult createTunnelResult(Site bs, List<TunnelSnapshot> tunnels, List<Atom> atoms, Set<String> included, ColorProfile cp) {


        TunnelController tunnelController = Lookup.getDefault().lookup(TunnelController.class);
        TunnelResult computedChannels = new TunnelResult(tunnelController.generateTunnelResultId(), bs, included);
        for (TunnelSnapshot snapshot : tunnels) {
            Tunnel tunnel = new Tunnel(tunnelController.generateTunnelId());
            tunnel.addTunnelSnapshot(snapshot);
            computedChannels.addTunnel(tunnel);

//            //TODO comment
//            ChannelSubdivision subdivision = new ChannelSubdivision();
//            subdivision.ComputeSubdivision(channel, atoms);
//
//            //TODO comment, move to renderer
//            Mesh m = new Mesh();
//            subdivision.getSurfaceSubdivision().GenerateNormals();
//            subdivision.generateColoringArrays();
//            m.setVertices(subdivision.getSurfaceSubdivision().vertices);
//            m.setFaces(subdivision.getSurfaceSubdivision().faces);
//            channel.setMesh(m);
//            channel.setChannelColoringInfo(subdivision.getChannelColoringInfo());
        }

        return computedChannels;
    }
}
