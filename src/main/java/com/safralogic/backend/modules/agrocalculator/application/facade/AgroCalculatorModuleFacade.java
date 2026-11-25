package com.safralogic.backend.modules.agrocalculator.application.facade;

import com.safralogic.backend.modules.agrocalculator.domain.model.CationBalance;
import com.safralogic.backend.modules.agrocalculator.domain.model.SoilSample;

public interface AgroCalculatorModuleFacade extends SoilAmendmentCalculator, CropDefaultsReader {

    CationBalance calculateCationBalance(SoilSample sample);

}
