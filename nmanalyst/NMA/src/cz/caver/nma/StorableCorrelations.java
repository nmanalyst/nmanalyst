/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;
import java.io.File;

/**
 *
 * @author Pierre
 */
@WorkspaceType(uuid = StorableCorrelations.UUID,
        fieldOrder = {"computationDirectory", "correlationThresholdNeg", "correlationThresholdPos",
            "correlationStrategyButton1State", "correlationFilterDistanceSelectionSlider",
            "matrixSelectionFilterJButtonState"})
public class StorableCorrelations {

    public static final String UUID = "ad7ffdab-bd76-4c43-ad89-ea2d19903504";

    @XStreamAlias("computationDirectory")
    public File computationDirectory;

    /**
     * Correlation Threshold
     */
    @XStreamAlias("correlationThresholdNeg")
    public float correlationThresholdNeg;

    @XStreamAlias("correlationThresholdPos")
    public float correlationThresholdPos;

    @XStreamAlias("correlationStrategyButton1State")
    public Boolean correlationStrategyButton1State;

    @XStreamAlias("correlationFilterDistanceSelectionSlider")
    public int correlationFilterDistanceSelectionSlider;

    @XStreamAlias("matrixSelectionFilterJButtonState")
    public Boolean matrixSelectionFilterJButtonState;

}
