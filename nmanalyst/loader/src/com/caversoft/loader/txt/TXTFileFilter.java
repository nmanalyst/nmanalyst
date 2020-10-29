package com.caversoft.loader.txt;

import com.caversoft.loader.StructureFileFilter;

/**
 * {@code FileFilter} implementation which filters FASTA files that have
 * extensions equal to: null {@code fasta.txt},
 * {@code ent},
 * {@code brk}.
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class TXTFileFilter extends StructureFileFilter {

    public TXTFileFilter() {
        super("TXT text files", "txt");
    }
}
