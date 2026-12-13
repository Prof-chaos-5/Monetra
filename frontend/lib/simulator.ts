/**
 * Deterministic financial What-If Simulator using integer minor units (paise, INR).
 * Keeps simulations separate from persisted transactions and budgets, with zero AI dependency.
 */

export interface BaselineCategoryInput {
  categoryId: number;
  categoryName: string;
  monthlyAmount: number;
  essential: boolean;
}

export interface SimulationInput {
  months: number;
  baselineMonthlyIncome: number;
  baselineCategories: BaselineCategoryInput[];
  incomeDelta: number;
  categoryReductionPct: Record<number, number>;
  newRecurringExpense: number;
  oneTimeExpense: number;
  oneTimeExpenseMonth: number;
}

export interface SimulationPoint {
  month: number;
  label: string;
  baselineMonthlyNetPaise: number;
  scenarioMonthlyNetPaise: number;
  baselineCumulativePaise: number;
  scenarioCumulativePaise: number;
  baselineCumulative: number;
  scenarioCumulative: number;
}

export interface SimulationResult {
  months: number;
  baselineMonthlyIncomePaise: number;
  baselineMonthlyExpensePaise: number;
  scenarioMonthlyIncomePaise: number;
  scenarioMonthlyExpensePaise: number;
  baselineMonthlyNetPaise: number;
  scenarioMonthlyNetPaise: number;
  finalBaselineCumulativePaise: number;
  finalScenarioCumulativePaise: number;
  additionalSavingsPaise: number;
  points: SimulationPoint[];
}

export function toPaise(rupees: number): number {
  if (!Number.isFinite(rupees)) return 0;
  return Math.round(rupees * 100);
}

export function fromPaise(paise: number): number {
  return Math.round(paise) / 100;
}

export function formatInr(rupees: number): string {
  const abs = Math.abs(rupees);
  const formatted = abs.toLocaleString("en-IN", {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  });
  return rupees < 0 ? `-₹${formatted}` : `₹${formatted}`;
}

export function formatInrFromPaise(paise: number): string {
  return formatInr(fromPaise(paise));
}

export function runWhatIfSimulation(input: SimulationInput): SimulationResult {
  const months = Math.min(36, Math.max(3, Math.trunc(input.months || 12)));
  const baselineIncomePaise = Math.max(0, toPaise(input.baselineMonthlyIncome));
  const incomeDeltaPaise = toPaise(input.incomeDelta);
  const scenarioIncomePaise = Math.max(0, baselineIncomePaise + incomeDeltaPaise);

  let baselineExpensePaise = 0;
  let scenarioCategoryExpensePaise = 0;

  for (const cat of input.baselineCategories) {
    const baseCatPaise = Math.max(0, toPaise(cat.monthlyAmount));
    baselineExpensePaise += baseCatPaise;

    const rawPct = input.categoryReductionPct[cat.categoryId] ?? 0;
    const clampedPct = Math.min(100, Math.max(0, rawPct));
    // Integer-rounded reduction in paise
    const reductionPaise = Math.round((baseCatPaise * clampedPct) / 100);
    scenarioCategoryExpensePaise += Math.max(0, baseCatPaise - reductionPaise);
  }

  const newRecurringPaise = Math.max(0, toPaise(input.newRecurringExpense));
  const scenarioMonthlyExpensePaise = scenarioCategoryExpensePaise + newRecurringPaise;

  const oneTimePaise = Math.max(0, toPaise(input.oneTimeExpense));
  const oneTimeMonth = Math.min(months, Math.max(1, Math.trunc(input.oneTimeExpenseMonth || 1)));

  const baselineMonthlyNetPaise = baselineIncomePaise - baselineExpensePaise;
  const scenarioMonthlyNetPaise = scenarioIncomePaise - scenarioMonthlyExpensePaise;

  let baselineCumulativePaise = 0;
  let scenarioCumulativePaise = 0;
  const points: SimulationPoint[] = [];

  for (let m = 1; m <= months; m++) {
    const monthOneTime = m === oneTimeMonth ? oneTimePaise : 0;
    const scenarioThisMonthNet = scenarioMonthlyNetPaise - monthOneTime;

    baselineCumulativePaise += baselineMonthlyNetPaise;
    scenarioCumulativePaise += scenarioThisMonthNet;

    points.push({
      month: m,
      label: `M${m}`,
      baselineMonthlyNetPaise,
      scenarioMonthlyNetPaise: scenarioThisMonthNet,
      baselineCumulativePaise,
      scenarioCumulativePaise,
      baselineCumulative: fromPaise(baselineCumulativePaise),
      scenarioCumulative: fromPaise(scenarioCumulativePaise),
    });
  }

  return {
    months,
    baselineMonthlyIncomePaise: baselineIncomePaise,
    baselineMonthlyExpensePaise: baselineExpensePaise,
    scenarioMonthlyIncomePaise: scenarioIncomePaise,
    scenarioMonthlyExpensePaise,
    baselineMonthlyNetPaise,
    scenarioMonthlyNetPaise,
    finalBaselineCumulativePaise: baselineCumulativePaise,
    finalScenarioCumulativePaise: scenarioCumulativePaise,
    additionalSavingsPaise: scenarioCumulativePaise - baselineCumulativePaise,
    points,
  };
}
