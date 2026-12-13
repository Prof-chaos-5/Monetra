"use client";

import type { AnalyticsSummary } from "@/types/api";

interface SummaryCardsProps {
  summary: AnalyticsSummary | null;
}

function formatMoney(value: number): string {
  return value.toLocaleString(undefined, {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  });
}

export function SummaryCards({ summary }: SummaryCardsProps) {
  const income = summary?.totalIncome ?? 0;
  const expenditure = summary?.totalExpenditure ?? 0;
  const netSavings = summary?.netSavings ?? 0;
  const savingsRate = summary?.savingsRatePercent ?? 0;

  return (
    <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
      <div className="rounded-xl border border-slate-200 bg-white p-4 shadow-sm">
        <p className="text-xs font-medium uppercase tracking-wide text-slate-500">Total Income</p>
        <p className="mt-2 text-2xl font-semibold text-emerald-700">${formatMoney(income)}</p>
      </div>
      <div className="rounded-xl border border-slate-200 bg-white p-4 shadow-sm">
        <p className="text-xs font-medium uppercase tracking-wide text-slate-500">Expenditure</p>
        <p className="mt-2 text-2xl font-semibold text-rose-700">${formatMoney(expenditure)}</p>
      </div>
      <div className="rounded-xl border border-slate-200 bg-white p-4 shadow-sm">
        <p className="text-xs font-medium uppercase tracking-wide text-slate-500">Net Savings</p>
        <p className="mt-2 text-2xl font-semibold text-slate-900">${formatMoney(netSavings)}</p>
      </div>
      <div className="rounded-xl border border-slate-200 bg-white p-4 shadow-sm">
        <p className="text-xs font-medium uppercase tracking-wide text-slate-500">Savings Rate</p>
        <p className="mt-2 text-2xl font-semibold text-slate-900">{savingsRate.toFixed(2)}%</p>
      </div>
    </div>
  );
}
