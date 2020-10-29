package com.caversoft.loader.mol;

import com.caversoft.loader.StructureFileFilter;

/**
 * {@code FileFilter} implementation which filters MOL files that have
 * extensions equal to: null {@code mol}.
 *
 * @author Vilém Šustr <author11@nmanalyst.invalid>
 * @date $Id: MOLStructureFileFilter.java 95 2012-12-27 10:01:59Z xsustr $
 */
public class MOLStructureFileFilter extends StructureFileFilter {

    public MOLStructureFileFilter() {
        super("MOL File", true, "mol");
    }
}
