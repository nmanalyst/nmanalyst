package com.caversoft.loader.pdb;

import com.caversoft.loader.StructureFileFilter;

/**
 * {@code FileFilter} implementation which filters PDB files that have
 * extensions equal to: null {@code pdb},
 * {@code ent},
 * {@code brk}.
 *
 * @author Vilém Šustr <author11@nmanalyst.invalid>
 * @date $Id: PDBStructureFileFilter.java 102 2013-01-15 19:45:13Z xsustr $
 */
public class PDBStructureFileFilter extends StructureFileFilter {

    public PDBStructureFileFilter() {
        super("PDB - Protein Data Bank File", true, "pdb", "pdb1", "ent", "brk");
    }
}
