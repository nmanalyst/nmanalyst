package cz.caver.visualization.newAPI.dataprovider;

/**
 * The default implementation of the {@link IDataProviderArgs} interface. The default implementation provides the
 * arguments necessary for every computation.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class DefaultDataProviderArgs implements IDataProviderArgs {

    /**
     * {@inheritDoc}
     */
    @Override
    public String getDataContainerID() {
        return "DEFAULT";
    }
}
