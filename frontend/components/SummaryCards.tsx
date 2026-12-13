"use client";

import { formatInr } from "@/lib/simulator";
import type { AnalyticsSummary } from "@/types/api";

interface SummaryCardsProps {
  summary: AnalyticsSummary | null;
}

export function SummaryCards({ summary }: SummaryCardsProps) {
  const income = summary?.totalIncome ?? 0;
  const expenditure = summary?.totalExpenditure ?? 0;
  const netSavings = summary?.netSavings ?? 0;
  const savingsRate = summary?.savingsRatePercent ?? 0;

  return (
    <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-4">
      <div className="rounded-lg border border-[#E9E9E7] bg-white p-4">
        <p className="text-xs font-medium text-[#787774]">Total Income</p>
        <p className="mt-1.5 text-xl font-semibold text-[#28805B]">{formatInr(income)}</p>
      </div>
      <div className="rounded-lg border border-[#E9E9E7] bg-white p-4">
        <p className="text-xs font-medium text-[#787774]">Total Expenditure</p>
        <p className="mt-1.5 text-xl font-semibold text-[#37352F]">{formatInr(expenditure)}</p>
      </div>
      <div className="rounded-lg border border-[#E9E9E7] bg-white p-4">
        <p className="text-xs font-medium text-[#787774]">Net Savings</p>
        <p
          className={`mt-1.5 text-xl font-semibold ${
            netSavings < 0 ? "text-rose-600" : "text-[#37352F]"
          }`}
        >
          {formatInr(netSavings)}
        </p>
      </div>
      <div className="rounded-lg border border-[#E9E9E7] bg-white p-4">
        <p className="text-xs font-medium text-[#787774]">Savings Rate</p>
        <p className="mt-1.5 text-xl font-semibold text-[#37352F]">{savingsRate.toFixed(2)}%</p>
      </div>
    </div>
  );
}
