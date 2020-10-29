package com.caversoft.loader.pdbx;

import com.caversoft.loader.StructureFileFilter;

/**
 * {@code FileFilter} implementation which filters MOL2 files that have
 * extensions equal to: null {@code mol}.
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class PDBXStructureFileFilter extends StructureFileFilter {

    public PDBXStructureFileFilter() {
        super("PDBX/PDBML File", true, "xml");
    }       
}
