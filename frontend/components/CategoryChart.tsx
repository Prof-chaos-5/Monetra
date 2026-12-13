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
import { formatInr } from "@/lib/simulator";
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
    <div className="rounded-lg border border-[#E9E9E7] bg-white p-5">
      <h2 className="text-sm font-semibold text-[#37352F]">Expense Category Breakdown</h2>
      {expenseData.length === 0 ? (
        <p className="mt-4 text-sm text-[#787774]">
          No expense transactions yet. Add one in Transactions to see the breakdown.
        </p>
      ) : (
        <div className="mt-4 h-64 w-full">
          <ResponsiveContainer width="100%" height="100%">
            <BarChart data={expenseData} margin={{ top: 8, right: 16, left: 8, bottom: 8 }}>
              <CartesianGrid strokeDasharray="3 3" stroke="#EFEFED" />
              <XAxis dataKey="name" tick={{ fontSize: 12, fill: "#787774" }} />
              <YAxis tick={{ fontSize: 12, fill: "#787774" }} />
              <Tooltip
                formatter={(value) => formatInr(Number(value ?? 0))}
                contentStyle={{
                  borderRadius: "8px",
                  border: "1px solid #E9E9E7",
                  fontSize: "12px",
                }}
              />
              <Bar dataKey="amount" fill="#28805B" radius={[4, 4, 0, 0]} />
            </BarChart>
          </ResponsiveContainer>
        </div>
      )}
    </div>
  );
}
