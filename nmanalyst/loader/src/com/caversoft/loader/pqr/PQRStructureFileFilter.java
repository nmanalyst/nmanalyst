package com.caversoft.loader.pqr;

import com.caversoft.loader.StructureFileFilter;

/**
 * {@code FileFilter} implementation which filters PDB files that have
 * extensions equal to: null {@code pdb},
 * {@code ent},
 * {@code brk}.
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class PQRStructureFileFilter extends StructureFileFilter {

    public PQRStructureFileFilter() {
        super("PQR - Protein Data Bank File", true, "pqr");
    }
}
