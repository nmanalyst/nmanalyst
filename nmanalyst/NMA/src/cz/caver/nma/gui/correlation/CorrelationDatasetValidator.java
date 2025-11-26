package cz.caver.nma.gui.correlation;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import cz.caver.nma.util.ChainKeyHelper;
import java.util.List;
import java.util.logging.Logger;

/**
 * Validates that correlation datasets match their expected chain
 * configurations. This defensive validation prevents visualization bugs where
 * the wrong cached dataset is displayed (e.g., showing A+B chains when only A
 * was requested).
 *
 * CRITICAL: This validator catches bugs during cache lookup, rendering, and
 * dataset storage where chain information might become stale or mismatched.
 *
 * @author Pierre (PhD Computational Biology)
 */
public class CorrelationDatasetValidator {

    private static final Logger LOG = Logger.getLogger(CorrelationDatasetValidator.class.getName());

    /**
     * Validates that a correlation dataset matches the expected chains.
     *
     * @param dataset The correlation dataset to validate
     * @param expectedChains The chains that should be represented in the
     * dataset
     * @param structure The structure for chain lookup
     * @param isFiltered If true, skip residue count validation (filtered
     * datasets have fewer keys)
     * @throws IllegalStateException if validation fails
     * @throws IllegalArgumentException if parameters are invalid
     */
    public static void validateDatasetMatchesChains(
            CorrelationDataset dataset,
            List<String> expectedChains,
            Structure structure,
            boolean isFiltered) {

        // ========================================================================
        // STEP 1: Validate input parameters
        // ========================================================================
        if (dataset == null) {
            throw new IllegalArgumentException("Cannot validate null dataset for structure: "
                    + (structure != null ? structure.getName() : "null"));
        }

        if (expectedChains == null || expectedChains.isEmpty()) {
            throw new IllegalArgumentException("Cannot validate dataset with null or empty chains for structure: "
                    + structure.getName());
        }

        if (structure == null) {
            throw new IllegalArgumentException("Cannot validate dataset with null structure");
        }

        // ========================================================================
        // STEP 2: If dataset is filtered, only validate basic integrity
        // ========================================================================
        if (isFiltered) {
            LOG.fine("Dataset is in filtered state for " + structure.getName()
                    + " - skipping residue count validation");

            // Just verify dataset has some data
            if (dataset.size() == 0) {
                throw new IllegalStateException("Filtered dataset is empty for structure: "
                        + structure.getName());
            }

            // Verify dataset items exist (even if keys are filtered)
            if (dataset.getDataItems() == null || dataset.getDataItems().isEmpty()) {
                throw new IllegalStateException("Filtered dataset has no items for structure: "
                        + structure.getName());
            }

            LOG.fine("Filtered dataset validation passed for " + structure.getName()
                    + ": " + dataset.size() + " items, "
                    + dataset.getRowKeys().size() + " visible keys");
            return;
        }

        // ========================================================================
        // STEP 3: Calculate expected residue count from chains (unfiltered path)
        // ========================================================================
        int expectedResidues = calculateExpectedResidueCount(structure, expectedChains);

        if (expectedResidues == 0) {
            throw new IllegalArgumentException("No valid residues found in chains "
                    + ChainKeyHelper.getSortedChainKey(expectedChains)
                    + " for structure: " + structure.getName());
        }

        // ========================================================================
        // STEP 4: Get actual residue count from dataset
        // ========================================================================
        int actualResidues = dataset.getRowKeys().size();

        if (actualResidues == 0) {
            throw new IllegalStateException("Dataset is empty (0 residues) for structure: "
                    + structure.getName());
        }

        // ========================================================================
        // STEP 5: Validate match between expected and actual
        // ========================================================================
        if (expectedResidues != actualResidues) {
            String errorMessage = buildValidationErrorMessage(
                    structure, expectedChains, expectedResidues, actualResidues, dataset);

            LOG.severe(errorMessage);
            throw new IllegalStateException(errorMessage);
        }

        LOG.fine("Dataset validation passed for " + structure.getName()
                + ": " + actualResidues + " residues match expected chains: "
                + ChainKeyHelper.getSortedChainKey(expectedChains));
    }

    /**
     * Original method - delegates to new method with isFiltered=false for
     * backward compatibility.
     */
    public static void validateDatasetMatchesChains(
            CorrelationDataset dataset,
            List<String> expectedChains,
            Structure structure) {

        validateDatasetMatchesChains(dataset, expectedChains, structure, false);
    }

    /**
     * Calculates the expected number of residues for given chains. Only counts
     * amino acid residues that would be included in correlation computation.
     *
     * FILTERING LOGIC (must match getChainListResidues in NMAController): -
     * Include: amino acid residues - Exclude: solvent, ligands, out-of-range
     * residues
     *
     * @param structure The structure
     * @param chains The chain identifiers
     * @return The count of valid residues across all chains
     */
    private static int calculateExpectedResidueCount(Structure structure, List<String> chains) {
        int count = 0;

        for (String chainId : chains) {
            Chain chain = structure.getChain(chainId);
            if (chain == null) {
                LOG.warning("Chain " + chainId + " not found in structure " + structure.getName());
                continue;
            }

            // Count only amino acid residues (matching correlation computation logic)
            for (Residue residue : chain.getResidues()) {
                // CRITICAL: This filtering MUST match the logic in NMAController.getChainListResidues()
                if (residue.isAminoAcid() && !residue.isSolvent() && !residue.isLigand()) {
                    count++;
                }
            }
        }

        return count;
    }

    /**
     * Builds a detailed error message when validation fails. This helps with
     * debugging cache corruption and chain mismatch issues.
     */
    private static String buildValidationErrorMessage(
            Structure structure,
            List<String> expectedChains,
            int expectedResidues,
            int actualResidues,
            CorrelationDataset dataset) {

        StringBuilder sb = new StringBuilder();
        sb.append("\n");
        sb.append("═══════════════════════════════════════════════════════════════\n");
        sb.append("  CRITICAL: Correlation Dataset Chain Mismatch Detected!\n");
        sb.append("═══════════════════════════════════════════════════════════════\n");
        sb.append("Structure: ").append(structure.getName()).append("\n");
        sb.append("\n");
        sb.append("Expected Configuration:\n");
        sb.append("  Chains: ").append(ChainKeyHelper.getSortedChainKey(expectedChains)).append("\n");
        sb.append("  Residues: ").append(expectedResidues).append("\n");
        sb.append("  Expected Items: ").append(expectedResidues * expectedResidues).append("\n");
        sb.append("\n");
        sb.append("Actual Dataset:\n");
        sb.append("  Residues: ").append(actualResidues).append("\n");
        sb.append("  Actual Items: ").append(dataset.size()).append("\n");
        sb.append("  Column Keys: ").append(dataset.getColumnKeys().size()).append("\n");
        sb.append("\n");
        sb.append("Diagnosis:\n");

        // Provide diagnostic hints based on the mismatch pattern
        if (actualResidues > expectedResidues) {
            sb.append("  → Dataset has MORE residues than expected\n");
            sb.append("  → Likely cause: Wrong cached dataset retrieved (from different chain selection)\n");
            sb.append("  → Example: Requested chain A but got cached A+B dataset\n");
        } else {
            sb.append("  → Dataset has FEWER residues than expected\n");
            sb.append("  → Likely cause: Incomplete computation or wrong chain filtering\n");
        }

        sb.append("\n");
        sb.append("Action Required:\n");
        sb.append("  1. Cache entry will be invalidated\n");
        sb.append("  2. Correlation will be recomputed with correct chains\n");
        sb.append("  3. Check logs for chain tracking throughout computation pipeline\n");
        sb.append("═══════════════════════════════════════════════════════════════\n");

        return sb.toString();
    }

    /**
     * Validates that a dataset appears to be complete and non-empty. This is a
     * lighter check that doesn't require chain information.
     *
     * @param dataset The dataset to check
     * @return true if dataset appears valid, false otherwise
     */
    public static boolean isDatasetNonEmpty(CorrelationDataset dataset) {
        if (dataset == null) {
            return false;
        }

        // Check that dataset has data
        if (dataset.size() == 0) {
            return false;
        }

        // Check that row/column keys are consistent
        int rowCount = dataset.getRowKeys().size();
        int colCount = dataset.getColumnKeys().size();

        if (rowCount == 0 || colCount == 0) {
            return false;
        }

        // For correlation matrix, row and column counts should match
        if (rowCount != colCount) {
            LOG.warning("Dataset has inconsistent dimensions: "
                    + rowCount + " rows vs " + colCount + " columns");
            return false;
        }

        return true;
    }
}
