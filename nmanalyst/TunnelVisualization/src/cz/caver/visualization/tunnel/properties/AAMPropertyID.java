package cz.caver.visualization.tunnel.properties;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.visualization.newAPI.properties.IPropertyID;
import cz.caver.workspace.annotation.WorkspaceType;

/**
 * The enum that identify extra properties needed for AnimoAminoMiner
 * visualization.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@WorkspaceType(uuid = "b448eacc-5880-4c69-b25f-d19fa23730cc")
public enum AAMPropertyID implements IPropertyID {
    
    @XStreamAlias("RESIDUE_INFLUENCE")   RESIDUE_INFLUENCE,
    @XStreamAlias("RESIDUE_POSITION")    RESIDUE_POSITION,
    @XStreamAlias("RESIDUE_ANGLE")       RESIDUE_ANGLE,
    @XStreamAlias("TUNNEL_LENGTH")       TUNNEL_LENGTH,
    @XStreamAlias("TUNNEL_MAXRADIUS")    TUNNEL_MAXRADIUS,
    @XStreamAlias("TUNNEL_ID")           TUNNEL_ID,
    @XStreamAlias("TUNNEL_SLICE_ID")     TUNNEL_SLICE_ID,
    @XStreamAlias("TUNNEL_SLICE_RADIUS") TUNNEL_SLICE_RADIUS,
}
