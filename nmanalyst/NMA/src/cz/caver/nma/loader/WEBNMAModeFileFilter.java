/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma.loader;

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
public class WEBNMAModeFileFilter extends StructureFileFilter {

    public WEBNMAModeFileFilter() {
        super("WEBNMA - Normal Mode File", true, "dat", "txt");
    }
}