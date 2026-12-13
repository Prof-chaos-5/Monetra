import { describe, expect, it } from "vitest";
import { evaluateGoalsFeasibility } from "./goals";
import { toPaise } from "./simulator";

describe("Savings Goals Feasibility", () => {
  it("marks feasible goal with sufficient disposable income and contribution", () => {
    const summary = evaluateGoalsFeasibility(
      [
        {
          id: 1,
          name: "Emergency Fund",
          targetAmount: 12000,
          monthlyContribution: 1500,
          targetDate: "2027-01-01",
        },
      ],
      3000,
      { 1: 2000 }, // 10,000 remaining over 12 months -> 834/mo required
      "2026-01-01"
    );

    expect(summary.evaluations[0].feasible).toBe(true);
    expect(summary.evaluations[0].remainingPaise).toBe(toPaise(10000));
    expect(summary.evaluations[0].requiredMonthlyPaise).toBe(83334); // ceil(1000000 / 12)
    expect(summary.unallocatedMonthlyPaise).toBe(toPaise(1500));
  });

  it("flags infeasible goal when commitments exceed disposable income and provides alternatives", () => {
    const summary = evaluateGoalsFeasibility(
      [
        {
          id: 1,
          name: "Car",
          targetAmount: 60000,
          monthlyContribution: 4000,
          targetDate: "2027-01-01",
        },
      ],
      3000, // Only 3,000 disposable/mo!
      {},
      "2026-01-01"
    );

    const eval1 = summary.evaluations[0];
    expect(eval1.feasible).toBe(false);
    expect(eval1.infeasibilityReason).toContain("exceed monthly disposable income");
    expect(eval1.suggestedExtendedDate).toBe("2027-04-01"); // 15 months at 4000/mo
    expect(eval1.suggestedReducedTargetPaise).toBe(toPaise(48000));
  });
});
