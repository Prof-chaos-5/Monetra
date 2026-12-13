"use client";

import { useMemo, useState } from "react";
import {
  CartesianGrid,
  Legend,
  Line,
  LineChart,
  ReferenceLine,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from "recharts";
import {
  formatInr,
  formatInrFromPaise,
  runWhatIfSimulation,
  type BaselineCategoryInput,
} from "@/lib/simulator";
import type { AnalyticsSummary } from "@/types/api";

interface WhatIfSimulatorProps {
  summary: AnalyticsSummary | null;
  monthCount: number;
}

const ESSENTIAL_NAMES = new Set(["rent", "utilities", "groceries", "housing", "insurance"]);

export function WhatIfSimulator({ summary, monthCount }: WhatIfSimulatorProps) {
  const effectiveMonths = Math.max(1, monthCount);

  const initialCategories: BaselineCategoryInput[] = useMemo(() => {
    const items = (summary?.categoryBreakdown ?? []).filter((c) => c.type === "EXPENSE");
    if (items.length === 0) {
      return [
        { categoryId: 1, categoryName: "Rent", monthlyAmount: 15000, essential: true },
        { categoryId: 2, categoryName: "Groceries", monthlyAmount: 6000, essential: true },
        { categoryId: 3, categoryName: "Dining", monthlyAmount: 4000, essential: false },
      ];
    }
    return items.map((c) => ({
      categoryId: c.categoryId,
      categoryName: c.categoryName,
      monthlyAmount: Math.round((c.totalAmount / effectiveMonths) * 100) / 100,
      essential: ESSENTIAL_NAMES.has(c.categoryName.trim().toLowerCase()),
    }));
  }, [summary, effectiveMonths]);

  const defaultMonthlyIncome = useMemo(() => {
    if (!summary || summary.totalIncome <= 0) return 50000;
    return Math.round((summary.totalIncome / effectiveMonths) * 100) / 100;
  }, [summary, effectiveMonths]);

  const [months, setMonths] = useState(12);
  const [incomeDelta, setIncomeDelta] = useState(0);
  const [newRecurringExpense, setNewRecurringExpense] = useState(0);
  const [oneTimeExpense, setOneTimeExpense] = useState(0);
  const [oneTimeExpenseMonth, setOneTimeExpenseMonth] = useState(1);
  const [categoryReductionPct, setCategoryReductionPct] = useState<Record<number, number>>({});
  const [unlockEssential, setUnlockEssential] = useState(false);

  const result = useMemo(
    () =>
      runWhatIfSimulation({
        months,
        baselineMonthlyIncome: defaultMonthlyIncome,
        baselineCategories: initialCategories,
        incomeDelta,
        categoryReductionPct,
        newRecurringExpense,
        oneTimeExpense,
        oneTimeExpenseMonth,
      }),
    [
      months,
      defaultMonthlyIncome,
      initialCategories,
      incomeDelta,
      categoryReductionPct,
      newRecurringExpense,
      oneTimeExpense,
      oneTimeExpenseMonth,
    ]
  );

  function handleReset() {
    setMonths(12);
    setIncomeDelta(0);
    setNewRecurringExpense(0);
    setOneTimeExpense(0);
    setOneTimeExpenseMonth(1);
    setCategoryReductionPct({});
    setUnlockEssential(false);
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-lg font-semibold text-[#37352F]">Financial What-If Simulator</h2>
          <p className="text-sm text-[#787774]">
            Model income changes, category cuts, and one-time expenses deterministically over 3–36
            months.
          </p>
        </div>
        <button
          type="button"
          onClick={handleReset}
          className="rounded-md border border-[#E9E9E7] bg-white px-3 py-1.5 text-xs font-medium text-[#37352F] hover:bg-[#F7F7F5]"
        >
          Reset Scenario
        </button>
      </div>

      {/* Assumptions callout (Notion-style) */}
      <div className="rounded-lg border border-[#E9E9E7] bg-[#F7F7F5] px-4 py-3 text-xs text-[#55534E]">
        <span className="font-semibold text-[#37352F]">Simulation assumptions:</span> Baseline is
        averaged across {effectiveMonths} month{effectiveMonths > 1 ? "s" : ""} of history (
        {formatInr(defaultMonthlyIncome)}/mo income). Values stay constant unless adjusted; no
        inflation or investment returns are assumed. Simulations do not modify actual transactions
        or saved budgets.
      </div>

      {/* Summary KPIs */}
      <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-4">
        <div className="rounded-lg border border-[#E9E9E7] bg-white p-4">
          <p className="text-xs font-medium text-[#787774]">Baseline Monthly Net</p>
          <p className="mt-1.5 text-xl font-semibold text-[#37352F]">
            {formatInrFromPaise(result.baselineMonthlyNetPaise)}
          </p>
        </div>
        <div className="rounded-lg border border-[#E9E9E7] bg-white p-4">
          <p className="text-xs font-medium text-[#787774]">Scenario Monthly Net</p>
          <p
            className={`mt-1.5 text-xl font-semibold ${
              result.scenarioMonthlyNetPaise < 0 ? "text-rose-600" : "text-[#28805B]"
            }`}
          >
            {formatInrFromPaise(result.scenarioMonthlyNetPaise)}
          </p>
        </div>
        <div className="rounded-lg border border-[#E9E9E7] bg-white p-4">
          <p className="text-xs font-medium text-[#787774]">
            Scenario Cumulative ({result.months}m)
          </p>
          <p
            className={`mt-1.5 text-xl font-semibold ${
              result.finalScenarioCumulativePaise < 0 ? "text-rose-600" : "text-[#37352F]"
            }`}
          >
            {formatInrFromPaise(result.finalScenarioCumulativePaise)}
          </p>
        </div>
        <div className="rounded-lg border border-[#E9E9E7] bg-white p-4">
          <p className="text-xs font-medium text-[#787774]">Additional vs Baseline</p>
          <p
            className={`mt-1.5 text-xl font-semibold ${
              result.additionalSavingsPaise >= 0 ? "text-[#28805B]" : "text-rose-600"
            }`}
          >
            {result.additionalSavingsPaise >= 0 ? "+" : ""}
            {formatInrFromPaise(result.additionalSavingsPaise)}
          </p>
        </div>
      </div>

      {/* Controls + Chart */}
      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        <div className="space-y-4 rounded-lg border border-[#E9E9E7] bg-white p-5 lg:col-span-5">
          <h3 className="text-sm font-semibold text-[#37352F]">Scenario Controls</h3>

          <div>
            <div className="flex justify-between text-xs text-[#55534E]">
              <span>Projection Horizon</span>
              <span className="font-medium text-[#37352F]">{months} months</span>
            </div>
            <input
              type="range"
              min={3}
              max={36}
              value={months}
              onChange={(e) => {
                const next = Number(e.target.value);
                setMonths(next);
                if (oneTimeExpenseMonth > next) setOneTimeExpenseMonth(next);
              }}
              className="mt-1.5 w-full accent-[#28805B]"
            />
          </div>

          <div>
            <label className="block text-xs font-medium text-[#55534E]">
              Monthly Income Change (₹)
            </label>
            <input
              type="number"
              step="500"
              value={incomeDelta}
              onChange={(e) => setIncomeDelta(Number(e.target.value || 0))}
              className="mt-1 w-full rounded-md border border-[#E9E9E7] px-3 py-1.5 text-sm text-[#37352F] focus:border-[#28805B] focus:outline-none"
            />
          </div>

          <div>
            <label className="block text-xs font-medium text-[#55534E]">
              New Recurring Monthly Cost (₹)
            </label>
            <input
              type="number"
              min="0"
              step="500"
              value={newRecurringExpense}
              onChange={(e) => setNewRecurringExpense(Math.max(0, Number(e.target.value || 0)))}
              className="mt-1 w-full rounded-md border border-[#E9E9E7] px-3 py-1.5 text-sm text-[#37352F] focus:border-[#28805B] focus:outline-none"
            />
          </div>

          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-medium text-[#55534E]">
                One-Time Expense (₹)
              </label>
              <input
                type="number"
                min="0"
                step="500"
                value={oneTimeExpense}
                onChange={(e) => setOneTimeExpense(Math.max(0, Number(e.target.value || 0)))}
                className="mt-1 w-full rounded-md border border-[#E9E9E7] px-3 py-1.5 text-sm text-[#37352F] focus:border-[#28805B] focus:outline-none"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-[#55534E]">In Month #</label>
              <input
                type="number"
                min={1}
                max={months}
                value={oneTimeExpenseMonth}
                onChange={(e) =>
                  setOneTimeExpenseMonth(
                    Math.min(months, Math.max(1, Number(e.target.value || 1)))
                  )
                }
                className="mt-1 w-full rounded-md border border-[#E9E9E7] px-3 py-1.5 text-sm text-[#37352F] focus:border-[#28805B] focus:outline-none"
              />
            </div>
          </div>

          <div className="border-t border-[#E9E9E7] pt-4">
            <div className="flex items-center justify-between">
              <span className="text-xs font-semibold text-[#37352F]">Category Expense Cuts</span>
              <label className="flex items-center gap-1.5 text-xs text-[#787774]">
                <input
                  type="checkbox"
                  checked={unlockEssential}
                  onChange={(e) => setUnlockEssential(e.target.checked)}
                />
                Unlock essential
              </label>
            </div>
            <div className="mt-3 space-y-3">
              {initialCategories.map((cat) => {
                const locked = cat.essential && !unlockEssential;
                const pct = categoryReductionPct[cat.categoryId] ?? 0;
                return (
                  <div key={cat.categoryId}>
                    <div className="flex items-center justify-between text-xs">
                      <span className="text-[#37352F]">
                        {cat.categoryName} ({formatInr(cat.monthlyAmount)}/mo)
                        {cat.essential && (
                          <span className="ml-1.5 rounded bg-[#F1F1EF] px-1.5 py-0.5 text-[10px] text-[#787774]">
                            Essential
                          </span>
                        )}
                      </span>
                      <span className="font-medium text-[#28805B]">-{pct}%</span>
                    </div>
                    <input
                      type="range"
                      min={0}
                      max={100}
                      step={5}
                      disabled={locked}
                      value={pct}
                      onChange={(e) =>
                        setCategoryReductionPct((prev) => ({
                          ...prev,
                          [cat.categoryId]: Number(e.target.value),
                        }))
                      }
                      className="mt-1 w-full accent-[#28805B] disabled:opacity-40"
                    />
                  </div>
                );
              })}
            </div>
          </div>
        </div>

        <div className="rounded-lg border border-[#E9E9E7] bg-white p-5 lg:col-span-7">
          <h3 className="text-sm font-semibold text-[#37352F]">
            Baseline vs. Scenario Cumulative Savings
          </h3>
          <div className="mt-4 h-72 w-full">
            <ResponsiveContainer width="100%" height="100%">
              <LineChart data={result.points} margin={{ top: 8, right: 16, left: 8, bottom: 8 }}>
                <CartesianGrid strokeDasharray="3 3" stroke="#EFEFED" />
                <XAxis dataKey="label" tick={{ fontSize: 12, fill: "#787774" }} />
                <YAxis tick={{ fontSize: 12, fill: "#787774" }} />
                <Tooltip
                  formatter={(value) => formatInr(Number(value ?? 0))}
                  contentStyle={{
                    borderRadius: "8px",
                    border: "1px solid #E9E9E7",
                    fontSize: "12px",
                  }}
                />
                <Legend wrapperStyle={{ fontSize: "12px" }} />
                <ReferenceLine y={0} stroke="#D3D1CB" strokeWidth={1.5} />
                <Line
                  type="monotone"
                  dataKey="baselineCumulative"
                  name="Baseline"
                  stroke="#9B9A97"
                  strokeDasharray="5 5"
                  strokeWidth={2}
                  dot={false}
                />
                <Line
                  type="monotone"
                  dataKey="scenarioCumulative"
                  name="Scenario"
                  stroke="#28805B"
                  strokeWidth={2.5}
                  dot={false}
                />
              </LineChart>
            </ResponsiveContainer>
          </div>

          <div className="mt-5 max-h-48 overflow-y-auto border-t border-[#E9E9E7] pt-3">
            <table className="w-full text-left text-xs">
              <thead>
                <tr className="border-b border-[#E9E9E7] text-[#787774]">
                  <th className="py-1.5 pr-3 font-medium">Month</th>
                  <th className="py-1.5 pr-3 text-right font-medium">Baseline Net</th>
                  <th className="py-1.5 pr-3 text-right font-medium">Scenario Net</th>
                  <th className="py-1.5 text-right font-medium">Scenario Cumulative</th>
                </tr>
              </thead>
              <tbody>
                {result.points.map((p) => (
                  <tr key={p.month} className="border-b border-[#F1F1EF]">
                    <td className="py-1.5 pr-3 text-[#37352F]">{p.label}</td>
                    <td className="py-1.5 pr-3 text-right text-[#787774]">
                      {formatInrFromPaise(p.baselineMonthlyNetPaise)}
                    </td>
                    <td
                      className={`py-1.5 pr-3 text-right font-medium ${
                        p.scenarioMonthlyNetPaise < 0 ? "text-rose-600" : "text-[#28805B]"
                      }`}
                    >
                      {formatInrFromPaise(p.scenarioMonthlyNetPaise)}
                    </td>
                    <td className="py-1.5 text-right font-medium text-[#37352F]">
                      {formatInrFromPaise(p.scenarioCumulativePaise)}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      </div>
    </div>
  );
}
