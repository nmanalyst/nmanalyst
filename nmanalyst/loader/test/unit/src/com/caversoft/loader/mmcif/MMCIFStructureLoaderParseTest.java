package com.caversoft.loader.mmcif;

import com.caversoft.loader.mmcif.MMCIFStructureLoader.ParsedTables;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * Pins the mmCIF category/loop tokenizer. Regression guard for 5VYC, whose
 * single-row {@code pdbx_struct_oper_list} (key-value form) follows an
 * unrecognised {@code loop_} category and must not be mistaken for a loop.
 */
public class MMCIFStructureLoaderParseTest {

    private static final Set<String> CATS =
            new HashSet<>(Arrays.asList("pdbx_struct_oper_list"));

    private static ParsedTables parse(String cif) throws IOException {
        return MMCIFStructureLoader.parseTables(
                new BufferedReader(new StringReader(cif)), CATS);
    }

    @Test
    public void nonLoopCategoryAfterUnknownLoopIsNotMisparsed() throws IOException {
        // unknown loop_ category, then a known key-value (non-loop) category — the
        // 5VYC shape. The loop_ marker must not leak into the key-value category.
        String cif = String.join("\n",
                "loop_",
                "_pdbx_struct_assembly_auth_evidence.id",
                "_pdbx_struct_assembly_auth_evidence.assembly_id",
                "1 1",
                "2 2",
                "#",
                "_pdbx_struct_oper_list.id                   1",
                "_pdbx_struct_oper_list.type                 'identity operation'",
                "#");

        ParsedTables pt = parse(cif);

        assertFalse("key-value category must not be collected as a loop",
                pt.tableItems.containsKey("pdbx_struct_oper_list"));
    }

    @Test
    public void loopCategoryItemsCollectedAsCleanColumnNames() throws IOException {
        // genuine loop_ form must still be collected, with bare item names (no values)
        String cif = String.join("\n",
                "loop_",
                "_pdbx_struct_oper_list.id",
                "_pdbx_struct_oper_list.type",
                "1 'identity operation'",
                "#");

        ParsedTables pt = parse(cif);

        assertTrue(pt.tableItems.containsKey("pdbx_struct_oper_list"));
        assertEquals(Arrays.asList("id", "type"),
                pt.tableItems.get("pdbx_struct_oper_list"));
        assertEquals(Arrays.asList("1 'identity operation'"),
                pt.tableRows.get("pdbx_struct_oper_list"));
    }
}
