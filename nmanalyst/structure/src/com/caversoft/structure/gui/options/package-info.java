@OptionsPanelController.ContainerRegistration(
        id = "Structure",
        categoryName = "#OptionsCategory_Name_Structure",
        iconBase = "resources/structure_settings_icon.png",
        keywords = "#OptionsCategory_Keywords_Structure",
        keywordsCategory = "Structure",
        position = 300)
@NbBundle.Messages(value = {
    "OptionsCategory_Name_Structure=Structure",
    "OptionsCategory_Keywords_Structure=structure"
})
package com.caversoft.structure.gui.options;

import org.netbeans.spi.options.OptionsPanelController;
import org.openide.util.NbBundle;
