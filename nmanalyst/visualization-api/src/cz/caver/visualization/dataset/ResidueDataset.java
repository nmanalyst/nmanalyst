package cz.caver.visualization.dataset;

import com.caversoft.core.utilities.CodeUtils;
import cz.caver.visualization.data.molecule.ResidueDataItem;
import java.util.ArrayList;
import java.util.Collection;

/**
 * The dataset storing a set of residue data items.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class ResidueDataset extends DefaultDataset<ResidueDataItem> {

    /**
     * Constructs an empty dataset.
     */
    public ResidueDataset() {
        this(new ArrayList<ResidueDataItem>());
    }

    /**
     * Constructs a new dataset from a specified collection of data items.
     *
     * @param data the collection of data items that will be stored in this
     * dataset
     * @throws IllegalArgumentException if {@code data} is {@code null}
     */
    public ResidueDataset(Collection<ResidueDataItem> data) throws IllegalArgumentException {
        super(CodeUtils.requireNonNull(data, "data"));
    }
}
