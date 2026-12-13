import { fromPaise, toPaise } from "@/lib/simulator";
import type { SavingsGoal } from "@/types/api";

export interface GoalFeasibility {
  goal: SavingsGoal;
  targetPaise: number;
  allocatedPaise: number;
  remainingPaise: number;
  monthsRemaining: number;
  requiredMonthlyPaise: number;
  plannedMonthlyPaise: number;
  expectedCompletionDate: string | null;
  feasible: boolean;
  infeasibilityReason: string | null;
  suggestedExtendedDate: string | null;
  suggestedReducedTargetPaise: number | null;
}

export interface GoalsPortfolioSummary {
  totalDisposableMonthlyPaise: number;
  totalCommittedMonthlyPaise: number;
  unallocatedMonthlyPaise: number;
  evaluations: GoalFeasibility[];
}

export function monthsBetween(startIso: string, endIso: string): number {
  const [sy, sm, sd] = startIso.split("-").map(Number);
  const [ey, em, ed] = endIso.split("-").map(Number);
  let diff = (ey - sy) * 12 + (em - sm);
  if (ed < sd) diff -= 1;
  return Math.max(0, diff);
}

export function addMonthsIso(startIso: string, monthsToAdd: number): string {
  const [y, m, d] = startIso.split("-").map(Number);
  const targetMonthIndex = m - 1 + monthsToAdd;
  const targetYear = y + Math.floor(targetMonthIndex / 12);
  const targetMonth = ((targetMonthIndex % 12) + 12) % 12;
  const lastDay = new Date(Date.UTC(targetYear, targetMonth + 1, 0)).getUTCDate();
  const clampedDay = Math.min(d, lastDay);
  const mm = String(targetMonth + 1).padStart(2, "0");
  const dd = String(clampedDay).padStart(2, "0");
  return `${targetYear}-${mm}-${dd}`;
}

export function evaluateGoalsFeasibility(
  goals: SavingsGoal[],
  monthlyDisposableRupees: number,
  allocatedRupeesByGoalId: Record<number, number>,
  todayIso: string
): GoalsPortfolioSummary {
  const totalDisposableMonthlyPaise = Math.max(0, toPaise(monthlyDisposableRupees));
  let totalCommittedMonthlyPaise = 0;

  for (const g of goals) {
    totalCommittedMonthlyPaise += Math.max(0, toPaise(g.monthlyContribution));
  }

  const evaluations: GoalFeasibility[] = goals.map((goal) => {
    const targetPaise = Math.max(0, toPaise(goal.targetAmount));
    const allocatedPaise = Math.max(0, toPaise(allocatedRupeesByGoalId[goal.id] ?? 0));
    const remainingPaise = Math.max(0, targetPaise - allocatedPaise);
    const monthsRemaining = monthsBetween(todayIso, goal.targetDate);
    const plannedMonthlyPaise = Math.max(0, toPaise(goal.monthlyContribution));

    const requiredMonthlyPaise =
      remainingPaise === 0
        ? 0
        : monthsRemaining === 0
          ? remainingPaise
          : Math.ceil(remainingPaise / monthsRemaining);

    const monthsNeededAtPlanned =
      remainingPaise === 0
        ? 0
        : plannedMonthlyPaise > 0
          ? Math.ceil(remainingPaise / plannedMonthlyPaise)
          : null;

    const expectedCompletionDate =
      monthsNeededAtPlanned !== null ? addMonthsIso(todayIso, monthsNeededAtPlanned) : null;

    let feasible = true;
    let infeasibilityReason: string | null = null;

    if (remainingPaise > 0 && monthsRemaining === 0) {
      feasible = false;
      infeasibilityReason = "Target date is in the past or less than 1 month away.";
    } else if (remainingPaise > 0 && totalCommittedMonthlyPaise > totalDisposableMonthlyPaise) {
      feasible = false;
      infeasibilityReason = "Total monthly goal commitments exceed monthly disposable income.";
    } else if (remainingPaise > 0 && plannedMonthlyPaise < requiredMonthlyPaise) {
      feasible = false;
      infeasibilityReason = `Planned contribution (${fromPaise(plannedMonthlyPaise).toFixed(2)}) is below required monthly rate (${fromPaise(requiredMonthlyPaise).toFixed(2)}).`;
    }

    const suggestedExtendedDate =
      !feasible && monthsNeededAtPlanned !== null
        ? addMonthsIso(todayIso, monthsNeededAtPlanned)
        : null;

    const suggestedReducedTargetPaise =
      !feasible && monthsRemaining > 0
        ? allocatedPaise + plannedMonthlyPaise * monthsRemaining
        : null;

    return {
      goal,
      targetPaise,
      allocatedPaise,
      remainingPaise,
      monthsRemaining,
      requiredMonthlyPaise,
      plannedMonthlyPaise,
      expectedCompletionDate,
      feasible,
      infeasibilityReason,
      suggestedExtendedDate,
      suggestedReducedTargetPaise,
    };
  });

  return {
    totalDisposableMonthlyPaise,
    totalCommittedMonthlyPaise,
    unallocatedMonthlyPaise: totalDisposableMonthlyPaise - totalCommittedMonthlyPaise,
    evaluations,
  };
}
