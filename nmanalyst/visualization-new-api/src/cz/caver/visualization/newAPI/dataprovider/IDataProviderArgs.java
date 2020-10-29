package cz.caver.visualization.newAPI.dataprovider;

/**
 * The common super-interface for all classes specifying parameters used during the data computation inside
 * {@link IDataProvider} instances.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface IDataProviderArgs {

    /**
     * Returns the container ID where the computed data will be stored.
     */
    String getDataContainerID();
}
