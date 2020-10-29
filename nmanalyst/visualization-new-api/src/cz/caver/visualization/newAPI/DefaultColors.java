package cz.caver.visualization.newAPI;

import com.caversoft.color.Color;

/**
 * The main purpose of this class is to provide specific color definitions for various visualizations.
 * <p>
 * Please feel free to extend this class for every color you are planning to use in some of the abstract panels. Note
 * that duplicated colors with different names are also acceptable.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class DefaultColors {

    /**
     * Defines the default background color.
     */
    public static final Color BACKGROUND_COLOR = Color.WHITE;
    /**
     * Defines the default foreground color.
     */
    public static final Color FOREGROUND_COLOR = Color.BLACK;
    /**
     * Defines the default color for hydrophobic amino acids.
     */
    public static final Color HYDROPHOBIC = new Color(123, 50, 148);
    /**
     * Defines the default color for hydrophilic amino acids.
     */
    public static final Color HYDROPHILIC = new Color(0, 136, 55);
    /**
     * Defines the default color for amino acids with neutral hydrophobicity.
     */
    public static final Color HYDROPHOBICITY_NEUTRAL = new Color(198, 189, 189);
    /**
     * Defines the default color for positively charged amino acids.
     */
    public static final Color CHARGE_POSITIVE = new Color(43, 140, 190);
    /**
     * Defines the default color for negatively charged amino acids.
     */
    public static final Color CHARGE_NEGATIVE = new Color(222, 45, 38);
    /**
     * Defines the default color for amino acids with neutral charge.
     */
    public static final Color CHARGE_NEUTRAL = new Color(200, 200, 200);
    /**
     * Defines the default color for amino acids that are hydrogen donors.
     */
    public static final Color DONOR = new Color(27, 158, 119);
    /**
     * Defines the default color for amino acids that are hydrogen acceptors.
     */
    public static final Color ACCEPTOR = new Color(117, 112, 179);
    /**
     * Defines the default color for amino acids that are both hydrogen acceptors and donors.
     */
    public static final Color ACCEPTOR_AND_DONOR = new Color(217, 95, 2);
    /**
     * Defines the default color for a set of time steps when molecule (e.g., ligand) was inside a protein.
     */
    public static final Color LIGAND_INSIDE_PROTEIN = new Color(253, 174, 97);
    /**
     * Defines the default color for a set of time steps when molecule (e.g., ligand) was outside a protein.
     */
    public static final Color LIGAND_OUTSIDE_PROTEIN = new Color(220, 220, 220);
    /**
     * Defines the default color for a set of time steps when molecule (e.g., ligand) was in the close vicinity of a
     * protein surface.
     */
    public static final Color LIGAND_NEAR_SURFACE = new Color(44, 123, 182);
    /**
     * Defines the default color for a set of time steps when molecule (e.g., ligand) was in the close vicinity of a
     * protein active site.
     */
    public static final Color LIGAND_IN_ACTIVE_SITE = new Color(49, 163, 84);
    /**
     * Defines the default color for a set of time steps when molecule (e.g., ligand) was traveling from an active site
     * towards the protein surface.
     */
    public static final Color LIGAND_FROM_ACTIVE_SITE_TO_SURFACE = new Color(49, 130, 189);
    /**
     * Defines the default color for a set of time steps when molecule (e.g., ligand) was traveling from the protein
     * surface towards an active site.
     */
    public static final Color LIGAND_FROM_SURFACE_TO_ACTIVE_SITE = new Color(215, 25, 28);
    /**
     * Defines the default color for a selected shape.
     */
    public static Color SHAPE_SELECTED = new Color(166, 217, 106);
    /**
     * Defines the default color for shape that is about to be removed.
     */
    public static Color SHAPE_REMOVED = Color.RED;
    /**
     * Defines the default color for selector shapes in visualizations. Note that the color is transparent.
     */
    public static Color SELECTOR_SHAPE = new Color(222, 235, 247, 100);

}
