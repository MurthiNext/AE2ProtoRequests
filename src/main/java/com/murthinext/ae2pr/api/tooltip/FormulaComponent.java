package com.murthinext.ae2pr.api.tooltip;

import com.murthinext.ae2pr.api.math.LatexFormula;
import net.minecraft.world.inventory.tooltip.TooltipComponent;

public record FormulaComponent(LatexFormula formula, int maxWidth) implements TooltipComponent {}
