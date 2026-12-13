import { describe, expect, it } from "vitest";
import { formatInr, runWhatIfSimulation, toPaise } from "./simulator";

describe("What-If Simulator (integer paise)", () => {
  it("matches baseline when no adjustments are applied", () => {
    const result = runWhatIfSimulation({
      months: 12,
      baselineMonthlyIncome: 100000,
      baselineCategories: [
        { categoryId: 1, categoryName: "Rent", monthlyAmount: 30000, essential: true },
        { categoryId: 2, categoryName: "Dining", monthlyAmount: 10000, essential: false },
      ],
      incomeDelta: 0,
      categoryReductionPct: {},
      newRecurringExpense: 0,
      oneTimeExpense: 0,
      oneTimeExpenseMonth: 1,
    });

    expect(result.baselineMonthlyNetPaise).toBe(toPaise(60000));
    expect(result.scenarioMonthlyNetPaise).toBe(toPaise(60000));
    expect(result.finalBaselineCumulativePaise).toBe(toPaise(720000));
    expect(result.finalScenarioCumulativePaise).toBe(toPaise(720000));
    expect(result.additionalSavingsPaise).toBe(0);
    expect(result.points).toHaveLength(12);
  });

  it("applies category reductions, income delta, recurring cost, and one-time expense accurately", () => {
    const result = runWhatIfSimulation({
      months: 6,
      baselineMonthlyIncome: 50000,
      baselineCategories: [
        { categoryId: 1, categoryName: "Rent", monthlyAmount: 20000, essential: true },
        { categoryId: 2, categoryName: "Dining", monthlyAmount: 10000, essential: false },
      ],
      incomeDelta: 5000,
      categoryReductionPct: { 2: 50 }, // -5,000/mo on Dining
      newRecurringExpense: 2000,
      oneTimeExpense: 15000,
      oneTimeExpenseMonth: 3,
    });

    // Baseline: 50k - 30k = 20k/mo -> 120k over 6m
    expect(result.finalBaselineCumulativePaise).toBe(toPaise(120000));
    // Scenario recurring: 55k - (20k + 5k + 2k) = 28k/mo -> 168k - 15k one-time = 153k
    expect(result.scenarioMonthlyNetPaise).toBe(toPaise(28000));
    expect(result.points[2].scenarioMonthlyNetPaise).toBe(toPaise(13000)); // Month 3 minus 15k
    expect(result.finalScenarioCumulativePaise).toBe(toPaise(153000));
    expect(result.additionalSavingsPaise).toBe(toPaise(33000));
  });

  it("handles negative cash flow (deficit) cleanly without clamping to zero", () => {
    const result = runWhatIfSimulation({
      months: 3,
      baselineMonthlyIncome: 20000,
      baselineCategories: [
        { categoryId: 1, categoryName: "Rent", monthlyAmount: 25000, essential: true },
      ],
      incomeDelta: 0,
      categoryReductionPct: {},
      newRecurringExpense: 1000,
      oneTimeExpense: 0,
      oneTimeExpenseMonth: 1,
    });

    expect(result.baselineMonthlyNetPaise).toBe(toPaise(-5000));
    expect(result.finalBaselineCumulativePaise).toBe(toPaise(-15000));
    expect(result.finalScenarioCumulativePaise).toBe(toPaise(-18000));
    expect(result.additionalSavingsPaise).toBe(toPaise(-3000));
  });

  it("formats INR values with sign before rupee symbol", () => {
    expect(formatInr(12345.5)).toBe("₹12,345.50");
    expect(formatInr(-500)).toBe("-₹500.00");
  });
});
