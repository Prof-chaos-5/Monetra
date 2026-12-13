"use client";

import {
  Bar,
  BarChart,
  CartesianGrid,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from "recharts";
import type { CategoryBreakdownItem } from "@/types/api";

interface CategoryChartProps {
  breakdown: CategoryBreakdownItem[];
}

export function CategoryChart({ breakdown }: CategoryChartProps) {
  const expenseData = breakdown
    .filter((item) => item.type === "EXPENSE")
    .map((item) => ({
      name: item.categoryName,
      amount: item.totalAmount,
    }));

  return (
    <div className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
      <h2 className="text-base font-semibold text-slate-900">Expense Category Breakdown</h2>
      {expenseData.length === 0 ? (
        <p className="mt-6 text-sm text-slate-500">
          No expense transactions yet. Add one below to see the breakdown.
        </p>
      ) : (
        <div className="mt-4 h-64 w-full">
          <ResponsiveContainer width="100%" height="100%">
            <BarChart data={expenseData} margin={{ top: 8, right: 16, left: 0, bottom: 8 }}>
              <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
              <XAxis dataKey="name" tick={{ fontSize: 12 }} />
              <YAxis tick={{ fontSize: 12 }} />
              <Tooltip />
              <Bar dataKey="amount" fill="#0f172a" radius={[4, 4, 0, 0]} />
            </BarChart>
          </ResponsiveContainer>
        </div>
      )}
    </div>
  );
}
