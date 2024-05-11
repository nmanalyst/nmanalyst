/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma;

import com.caversoft.structure.Structure;
import java.io.File;

/**
 *
 * @author Pierre
 */
public interface NMAResultBase {

    Structure getStructure();

    File getComputationDirectory();
    
    void setComputationDirectory(File file);
}
