"use client";

import { useEffect, useMemo, useState } from "react";
import { api } from "@/lib/api";
import { evaluateGoalsFeasibility } from "@/lib/goals";
import { formatInrFromPaise } from "@/lib/simulator";
import type { AnalyticsSummary, SavingsGoal } from "@/types/api";

interface GoalsSectionProps {
  goals: SavingsGoal[];
  summary: AnalyticsSummary | null;
  monthCount: number;
  onRefresh: () => Promise<void>;
}

const ALLOCATIONS_KEY = "monetra_goal_allocations";

export function GoalsSection({ goals, summary, monthCount, onRefresh }: GoalsSectionProps) {
  const [name, setName] = useState("");
  const [targetAmount, setTargetAmount] = useState("");
  const [monthlyContribution, setMonthlyContribution] = useState("");
  const [targetDate, setTargetDate] = useState("2027-06-01");
  const [allocatedByGoalId, setAllocatedByGoalId] = useState<Record<number, number>>({});
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    if (typeof window === "undefined") return;
    try {
      const raw = localStorage.getItem(ALLOCATIONS_KEY);
      if (raw) setAllocatedByGoalId(JSON.parse(raw) as Record<number, number>);
    } catch {
      // ignore invalid local allocations
    }
  }, []);

  function updateAllocation(goalId: number, value: number) {
    const next = { ...allocatedByGoalId, [goalId]: Math.max(0, value) };
    setAllocatedByGoalId(next);
    if (typeof window !== "undefined") {
      localStorage.setItem(ALLOCATIONS_KEY, JSON.stringify(next));
    }
  }

  const effectiveMonths = Math.max(1, monthCount);
  const monthlyDisposable = useMemo(() => {
    if (!summary) return 0;
    return Math.max(0, (summary.totalIncome - summary.totalExpenditure) / effectiveMonths);
  }, [summary, effectiveMonths]);

  const todayIso = useMemo(() => new Date().toISOString().slice(0, 10), []);
  const portfolio = useMemo(
    () => evaluateGoalsFeasibility(goals, monthlyDisposable, allocatedByGoalId, todayIso),
    [goals, monthlyDisposable, allocatedByGoalId, todayIso]
  );

  async function handleCreate(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      await api.createSavingsGoal({
        name,
        targetAmount: Number(targetAmount),
        monthlyContribution: Number(monthlyContribution),
        targetDate,
      });
      setName("");
      setTargetAmount("");
      setMonthlyContribution("");
      await onRefresh();
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to create savings goal");
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="space-y-6">
      <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
        <div className="rounded-lg border border-[#E9E9E7] bg-white p-4">
          <p className="text-xs font-medium text-[#787774]">Monthly Disposable Income</p>
          <p className="mt-1.5 text-xl font-semibold text-[#28805B]">
            {formatInrFromPaise(portfolio.totalDisposableMonthlyPaise)}
          </p>
        </div>
        <div className="rounded-lg border border-[#E9E9E7] bg-white p-4">
          <p className="text-xs font-medium text-[#787774]">Total Goal Commitments</p>
          <p className="mt-1.5 text-xl font-semibold text-[#37352F]">
            {formatInrFromPaise(portfolio.totalCommittedMonthlyPaise)}
          </p>
        </div>
        <div className="rounded-lg border border-[#E9E9E7] bg-white p-4">
          <p className="text-xs font-medium text-[#787774]">Unallocated Monthly</p>
          <p
            className={`mt-1.5 text-xl font-semibold ${
              portfolio.unallocatedMonthlyPaise < 0 ? "text-rose-600" : "text-[#37352F]"
            }`}
          >
            {formatInrFromPaise(portfolio.unallocatedMonthlyPaise)}
          </p>
        </div>
      </div>

      <form
        onSubmit={handleCreate}
        className="rounded-lg border border-[#E9E9E7] bg-white p-5 space-y-3"
      >
        <h2 className="text-sm font-semibold text-[#37352F]">New Savings Goal</h2>
        {error && (
          <div className="rounded-md border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-700">
            {error}
          </div>
        )}
        <div className="grid grid-cols-1 gap-3 sm:grid-cols-4">
          <input
            type="text"
            required
            placeholder="Goal name (e.g. Emergency Fund)"
            value={name}
            onChange={(e) => setName(e.target.value)}
            className="rounded-md border border-[#E9E9E7] bg-[#F7F7F5] px-3 py-1.5 text-sm text-[#37352F] focus:border-[#28805B] focus:bg-white focus:outline-none"
          />
          <input
            type="number"
            step="0.01"
            min="0.01"
            required
            placeholder="Target amount (₹)"
            value={targetAmount}
            onChange={(e) => setTargetAmount(e.target.value)}
            className="rounded-md border border-[#E9E9E7] bg-[#F7F7F5] px-3 py-1.5 text-sm text-[#37352F] focus:border-[#28805B] focus:bg-white focus:outline-none"
          />
          <input
            type="number"
            step="0.01"
            min="0"
            required
            placeholder="Monthly contribution (₹)"
            value={monthlyContribution}
            onChange={(e) => setMonthlyContribution(e.target.value)}
            className="rounded-md border border-[#E9E9E7] bg-[#F7F7F5] px-3 py-1.5 text-sm text-[#37352F] focus:border-[#28805B] focus:bg-white focus:outline-none"
          />
          <input
            type="date"
            required
            value={targetDate}
            onChange={(e) => setTargetDate(e.target.value)}
            className="rounded-md border border-[#E9E9E7] bg-[#F7F7F5] px-3 py-1.5 text-sm text-[#37352F] focus:border-[#28805B] focus:bg-white focus:outline-none"
          />
        </div>
        <div className="flex justify-end">
          <button
            type="submit"
            disabled={submitting}
            className="rounded-md bg-[#2F2E2A] px-4 py-1.5 text-sm font-medium text-white hover:bg-[#1F1E1B] disabled:opacity-50"
          >
            {submitting ? "Saving..." : "Add Goal"}
          </button>
        </div>
      </form>

      <div className="space-y-3">
        {portfolio.evaluations.length === 0 ? (
          <div className="rounded-lg border border-[#E9E9E7] bg-white p-6 text-sm text-[#787774]">
            No savings goals yet. Create one above to evaluate feasibility against your disposable
            income.
          </div>
        ) : (
          portfolio.evaluations.map((ev) => (
            <div key={ev.goal.id} className="rounded-lg border border-[#E9E9E7] bg-white p-5">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div>
                  <h3 className="text-sm font-semibold text-[#37352F]">{ev.goal.name}</h3>
                  <p className="text-xs text-[#787774]">
                    Target: {formatInrFromPaise(ev.targetPaise)} by {ev.goal.targetDate} (
                    {ev.monthsRemaining}m left)
                  </p>
                </div>
                <span
                  className={`rounded px-2 py-0.5 text-[11px] font-medium ${
                    ev.feasible
                      ? "bg-emerald-50 text-[#28805B]"
                      : "bg-amber-50 text-amber-800"
                  }`}
                >
                  {ev.feasible ? "Feasible" : "Needs Adjustment"}
                </span>
              </div>

              <div className="mt-3 grid grid-cols-1 gap-3 text-xs sm:grid-cols-4">
                <div>
                  <span className="text-[#787774]">Allocated Savings (₹)</span>
                  <input
                    type="number"
                    min="0"
                    step="100"
                    value={allocatedByGoalId[ev.goal.id] ?? 0}
                    onChange={(e) =>
                      updateAllocation(ev.goal.id, Number(e.target.value || 0))
                    }
                    className="mt-1 w-full rounded border border-[#E9E9E7] bg-[#F7F7F5] px-2 py-1 text-xs text-[#37352F]"
                  />
                </div>
                <div>
                  <span className="text-[#787774]">Remaining</span>
                  <p className="mt-1.5 font-medium text-[#37352F]">
                    {formatInrFromPaise(ev.remainingPaise)}
                  </p>
                </div>
                <div>
                  <span className="text-[#787774]">Required / Planned Monthly</span>
                  <p className="mt-1.5 font-medium text-[#37352F]">
                    {formatInrFromPaise(ev.requiredMonthlyPaise)} /{" "}
                    {formatInrFromPaise(ev.plannedMonthlyPaise)}
                  </p>
                </div>
                <div>
                  <span className="text-[#787774]">Est. Completion</span>
                  <p className="mt-1.5 font-medium text-[#37352F]">
                    {ev.expectedCompletionDate ?? "N/A"}
                  </p>
                </div>
              </div>

              {!ev.feasible && ev.infeasibilityReason && (
                <div className="mt-3 rounded-md border border-amber-200 bg-amber-50 px-3 py-2 text-xs text-amber-900">
                  <p className="font-medium">{ev.infeasibilityReason}</p>
                  <p className="mt-1 text-amber-800">
                    Alternatives:{" "}
                    {ev.suggestedExtendedDate &&
                      `Extend deadline to ${ev.suggestedExtendedDate}`}
                    {ev.suggestedExtendedDate && ev.suggestedReducedTargetPaise !== null && " or "}
                    {ev.suggestedReducedTargetPaise !== null &&
                      `adjust target to ${formatInrFromPaise(ev.suggestedReducedTargetPaise)}.`}
                  </p>
                </div>
              )}
            </div>
          ))
        )}
      </div>
    </div>
  );
}
