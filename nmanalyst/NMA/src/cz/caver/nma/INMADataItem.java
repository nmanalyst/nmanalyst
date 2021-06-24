package cz.caver.nma;

import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;


/**
 *
 * @author pierreb
 */
public interface INMADataItem extends IDataItem_OLD{
    public double getModeNumber();
    
    public double getBR();
    public double getStructRMSD();
    public double getTunnelRMSD();
    public double getTunnelRadius();
    
    public double getSphereRadius();
    public double getSphereOverlap();
    public double getSphereRadiusChange();
    public double getSphereFluctuation();
}
