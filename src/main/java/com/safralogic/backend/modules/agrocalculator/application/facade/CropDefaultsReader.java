package com.safralogic.backend.modules.agrocalculator.application.facade;

import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilRegion;
import com.safralogic.backend.modules.agrocalculator.domain.model.CropDefaults;

/** Papel de quem só lê os alvos e padrões de uma cultura numa região; cálculo puro, sem banco nem dono. */
public interface CropDefaultsReader {

    CropDefaults resolveCropDefaults(SoilRegion region, String crop);
}
