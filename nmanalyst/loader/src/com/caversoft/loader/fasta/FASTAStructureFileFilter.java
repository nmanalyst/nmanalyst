package com.caversoft.loader.fasta;

import com.caversoft.loader.StructureFileFilter;

/**
 * {@code FileFilter} implementation which filters FASTA files that have
 * extensions equal to: null {@code fasta.txt},
 * {@code ent},
 * {@code brk}.
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class FASTAStructureFileFilter extends StructureFileFilter {

    public FASTAStructureFileFilter() {
        super("FASTA sequence", false, "fasta.txt");
    }
}
