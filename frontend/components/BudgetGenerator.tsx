"use client";

import { useState } from "react";
import { api } from "@/lib/api";
import { formatInr } from "@/lib/simulator";
import type { Budget, BudgetPeriod } from "@/types/api";

interface BudgetGeneratorProps {
  budgets: Budget[];
  onRefresh: () => Promise<void>;
}

export function BudgetGenerator({ budgets, onRefresh }: BudgetGeneratorProps) {
  const [period, setPeriod] = useState<BudgetPeriod>("MONTHLY");
  const [startDate, setStartDate] = useState(() => new Date().toISOString().slice(0, 10));
  const [totalIncome, setTotalIncome] = useState("4800.00");
  const [minSavings, setMinSavings] = useState("1000.00");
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
    <div className="rounded-lg border border-[#E9E9E7] bg-white p-5">
      <h2 className="text-sm font-semibold text-[#37352F]">Budget Generator</h2>

      <form onSubmit={handleGenerate} className="mt-4 grid grid-cols-1 gap-3 sm:grid-cols-4">
        <select
          value={period}
          onChange={(e) => setPeriod(e.target.value as BudgetPeriod)}
          className="rounded-md border border-[#E9E9E7] bg-[#F7F7F5] px-3 py-1.5 text-sm text-[#37352F] focus:border-[#28805B] focus:bg-white focus:outline-none"
        >
          <option value="MONTHLY">MONTHLY</option>
          <option value="WEEKLY">WEEKLY</option>
        </select>

        <input
          type="date"
          required
          value={startDate}
          onChange={(e) => setStartDate(e.target.value)}
          className="rounded-md border border-[#E9E9E7] bg-[#F7F7F5] px-3 py-1.5 text-sm text-[#37352F] focus:border-[#28805B] focus:bg-white focus:outline-none"
        />

        <input
          type="number"
          step="0.01"
          min="0"
          required
          placeholder="Total income (₹)"
          value={totalIncome}
          onChange={(e) => setTotalIncome(e.target.value)}
          className="rounded-md border border-[#E9E9E7] bg-[#F7F7F5] px-3 py-1.5 text-sm text-[#37352F] focus:border-[#28805B] focus:bg-white focus:outline-none"
        />

        <input
          type="number"
          step="0.01"
          min="0"
          placeholder="Min savings target (₹)"
          value={minSavings}
          onChange={(e) => setMinSavings(e.target.value)}
          className="rounded-md border border-[#E9E9E7] bg-[#F7F7F5] px-3 py-1.5 text-sm text-[#37352F] focus:border-[#28805B] focus:bg-white focus:outline-none"
        />

        <div className="flex flex-wrap items-center justify-between gap-2 sm:col-span-4">
          <label className="flex items-center gap-2 text-xs text-[#55534E]">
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
            className="rounded-md bg-[#2F2E2A] px-4 py-1.5 text-sm font-medium text-white hover:bg-[#1F1E1B] disabled:opacity-50"
          >
            {loading ? "Generating..." : "Generate Budget"}
          </button>
        </div>
      </form>

      {error && (
        <div className="mt-3 rounded-md border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-700">
          {error}
        </div>
      )}

      <div className="mt-6 space-y-3">
        {budgets.length === 0 ? (
          <p className="text-sm text-[#787774]">No budgets generated yet.</p>
        ) : (
          budgets.map((b) => (
            <div key={b.id} className="rounded-lg border border-[#E9E9E7] bg-[#F7F7F5]/60 p-4">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="text-sm font-medium text-[#37352F]">
                  {b.period} starting {b.startDate}
                </div>
                <span
                  className={`rounded px-2 py-0.5 text-[11px] font-medium ${
                    b.source === "AI"
                      ? "bg-emerald-50 text-[#28805B]"
                      : "bg-[#EAEAE6] text-[#55534E]"
                  }`}
                >
                  Source: {b.source}
                </span>
              </div>
              <p className="mt-1 text-xs text-[#787774]">
                Income: {formatInr(b.totalIncome)} · Savings Target: {formatInr(b.savingsTarget)} ·
                Allocated: {formatInr(b.totalAllocated)}
              </p>
              {b.allocations.length > 0 && (
                <div className="mt-3 flex flex-wrap gap-2">
                  {b.allocations.map((a) => (
                    <span
                      key={a.categoryId}
                      className="rounded-md border border-[#E9E9E7] bg-white px-2.5 py-1 text-xs text-[#37352F]"
                    >
                      {a.categoryName}: {formatInr(a.amount)}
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
