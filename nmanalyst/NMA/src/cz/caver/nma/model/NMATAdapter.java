/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma.model;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Chain;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.renderer.util.levelsetsurf.LSMSurfaceManager;
import java.util.List;

/**
 * An implementation of this interface adapts data, e.g., a structure, a
 * selection, or a tunnel, for the surface computation performed using
 * {@link LSMSurfaceManager}.
 *
 *
 * @author Pierre
 */
public interface NMATAdapter<D> {

    /*
     * Input data and parameters
     */
    Structure getStructure(D data);

    List<Chain> getChains(D data);

    float getAmplitude(D data);

    int getTrajRange(D data);

    int getTrajRangeNegPos(D data);

    Tunnel getTunnel(D data);

    /*
     * Surface output
     */
 /*B newBuffer(Mesh mesh);
     
     void setColors(B buffer, D data);*/
}
