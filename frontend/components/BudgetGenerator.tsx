"use client";

import { useState } from "react";
import { api } from "@/lib/api";
import type { Budget, BudgetPeriod } from "@/types/api";

interface BudgetGeneratorProps {
  budgets: Budget[];
  onRefresh: () => Promise<void>;
}

export function BudgetGenerator({ budgets, onRefresh }: BudgetGeneratorProps) {
  const [period, setPeriod] = useState<BudgetPeriod>("MONTHLY");
  const [startDate, setStartDate] = useState(() => new Date().toISOString().slice(0, 10));
  const [totalIncome, setTotalIncome] = useState("4000.00");
  const [minSavings, setMinSavings] = useState("800.00");
  const [consentForAi, setConsentForAi] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  async function handleGenerate(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    setLoading(true);
    try {
      await api.generateBudget({
        period,
        startDate,
        totalIncome: Number(totalIncome),
        minimumSavingsTarget: Number(minSavings || 0),
        consentForAi,
      });
      await onRefresh();
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to generate budget");
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
      <h2 className="text-base font-semibold text-slate-900">Budget Generator</h2>

      <form onSubmit={handleGenerate} className="mt-4 grid grid-cols-1 gap-3 sm:grid-cols-4">
        <select
          value={period}
          onChange={(e) => setPeriod(e.target.value as BudgetPeriod)}
          className="rounded-lg border border-slate-300 px-3 py-2 text-sm"
        >
          <option value="MONTHLY">MONTHLY</option>
          <option value="WEEKLY">WEEKLY</option>
        </select>

        <input
          type="date"
          required
          value={startDate}
          onChange={(e) => setStartDate(e.target.value)}
          className="rounded-lg border border-slate-300 px-3 py-2 text-sm"
        />

        <input
          type="number"
          step="0.01"
          min="0"
          required
          placeholder="Total income"
          value={totalIncome}
          onChange={(e) => setTotalIncome(e.target.value)}
          className="rounded-lg border border-slate-300 px-3 py-2 text-sm"
        />

        <input
          type="number"
          step="0.01"
          min="0"
          placeholder="Min savings target"
          value={minSavings}
          onChange={(e) => setMinSavings(e.target.value)}
          className="rounded-lg border border-slate-300 px-3 py-2 text-sm"
        />

        <div className="flex items-center justify-between sm:col-span-4">
          <label className="flex items-center gap-2 text-sm text-slate-700">
            <input
              type="checkbox"
              checked={consentForAi}
              onChange={(e) => setConsentForAi(e.target.checked)}
            />
            Allow anonymized aggregates to be sent to AI (falls back automatically if unavailable)
          </label>
          <button
            type="submit"
            disabled={loading}
            className="rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-800 disabled:opacity-50"
          >
            {loading ? "Generating..." : "Generate Budget"}
          </button>
        </div>
      </form>

      {error && (
        <div className="mt-3 rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">
          {error}
        </div>
      )}

      <div className="mt-6 space-y-4">
        {budgets.length === 0 ? (
          <p className="text-sm text-slate-500">No budgets generated yet.</p>
        ) : (
          budgets.map((b) => (
            <div key={b.id} className="rounded-lg border border-slate-200 p-4">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="text-sm font-medium text-slate-900">
                  {b.period} starting {b.startDate}
                </div>
                <span className="rounded bg-slate-100 px-2 py-0.5 text-xs font-medium text-slate-700">
                  Source: {b.source}
                </span>
              </div>
              <p className="mt-1 text-xs text-slate-600">
                Income: ${b.totalIncome.toFixed(2)} | Savings Target: ${b.savingsTarget.toFixed(2)} |
                Allocated: ${b.totalAllocated.toFixed(2)}
              </p>
              {b.allocations.length > 0 && (
                <div className="mt-3 flex flex-wrap gap-2">
                  {b.allocations.map((a) => (
                    <span
                      key={a.categoryId}
                      className="rounded-md border border-slate-200 bg-slate-50 px-2.5 py-1 text-xs text-slate-800"
                    >
                      {a.categoryName}: ${a.amount.toFixed(2)}
                    </span>
                  ))}
                </div>
              )}
            </div>
          ))
        )}
      </div>
    </div>
  );
}
