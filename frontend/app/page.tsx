"use client";

import { useCallback, useEffect, useState } from "react";
import { AuthForm } from "@/components/AuthForm";
import { BudgetGenerator } from "@/components/BudgetGenerator";
import { CategoryChart } from "@/components/CategoryChart";
import { CsvImportSection } from "@/components/CsvImportSection";
import { GoalsSection } from "@/components/GoalsSection";
import { InsightsPanel } from "@/components/InsightsPanel";
import { SummaryCards } from "@/components/SummaryCards";
import { TransactionSection } from "@/components/TransactionSection";
import { WhatIfSimulator } from "@/components/WhatIfSimulator";
import { api, clearAuth, getStoredAuth } from "@/lib/api";
import type {
  AnalyticsSummary,
  Budget,
  Category,
  MonthlyTrendItem,
  PagedResponse,
  SavingsGoal,
  Transaction,
  TransactionType,
} from "@/types/api";

type NavSection =
  | "overview"
  | "transactions"
  | "import"
  | "goals"
  | "budgets"
  | "simulator"
  | "insights";

const NAV_ITEMS: { id: NavSection; label: string }[] = [
  { id: "overview", label: "Overview" },
  { id: "transactions", label: "Transactions" },
  { id: "import", label: "Import CSV" },
  { id: "goals", label: "Savings Goals" },
  { id: "budgets", label: "Budgets" },
  { id: "simulator", label: "What-If Simulator" },
  { id: "insights", label: "AI Insights" },
];

export default function HomePage() {
  const [userEmail, setUserEmail] = useState<string | null>(null);
  const [ready, setReady] = useState(false);
  const [activeTab, setActiveTab] = useState<NavSection>("overview");

  const [summary, setSummary] = useState<AnalyticsSummary | null>(null);
  const [trends, setTrends] = useState<MonthlyTrendItem[]>([]);
  const [categories, setCategories] = useState<Category[]>([]);
  const [transactionsPage, setTransactionsPage] = useState<PagedResponse<Transaction> | null>(null);
  const [budgets, setBudgets] = useState<Budget[]>([]);
  const [goals, setGoals] = useState<SavingsGoal[]>([]);

  const [page, setPage] = useState(0);
  const [filterType, setFilterType] = useState<TransactionType | "">("");
  const [filterCategoryId, setFilterCategoryId] = useState<number | "">("");
  const [loadError, setLoadError] = useState<string | null>(null);

  const loadDashboard = useCallback(async () => {
    setLoadError(null);
    try {
      const [summaryData, trendsData, categoriesData, txData, budgetsData, goalsData] =
        await Promise.all([
          api.getAnalyticsSummary(),
          api.getAnalyticsTrends(),
          api.listCategories(),
          api.listTransactions({
            page,
            size: 10,
            type: filterType,
            categoryId: filterCategoryId,
          }),
          api.listBudgets(),
          api.listSavingsGoals(),
        ]);
      setSummary(summaryData);
      setTrends(trendsData);
      setCategories(categoriesData);
      setTransactionsPage(txData);
      setBudgets(budgetsData);
      setGoals(goalsData);
    } catch (err) {
      setLoadError(err instanceof Error ? err.message : "Failed to load workspace");
    }
  }, [page, filterType, filterCategoryId]);

  useEffect(() => {
    const auth = getStoredAuth();
    if (auth) {
      setUserEmail(auth.email);
    }
    setReady(true);
  }, []);

  useEffect(() => {
    if (userEmail) {
      void loadDashboard();
    }
  }, [userEmail, loadDashboard]);

  if (!ready) {
    return null;
  }

  if (!userEmail) {
    return (
      <main className="min-h-screen bg-[#F7F7F5] px-4 py-8">
        <AuthForm onSuccess={(email) => setUserEmail(email)} />
      </main>
    );
  }

  const activeLabel = NAV_ITEMS.find((n) => n.id === activeTab)?.label ?? "Overview";

  return (
    <div className="flex min-h-screen flex-col bg-white md:flex-row">
      {/* Notion-style Sidebar */}
      <aside className="flex w-full flex-col justify-between border-b border-[#E9E9E7] bg-[#F7F7F5] p-3 md:w-60 md:border-b-0 md:border-r">
        <div>
          <div className="flex items-center gap-2.5 rounded-md px-2 py-1.5">
            <img
              src="/logo.png"
              alt="Monetra logo"
              className="h-7 w-7 rounded-md bg-black object-contain p-0.5"
            />
            <div className="min-w-0">
              <div className="truncate text-sm font-semibold text-[#37352F]">Monetra</div>
              <div className="truncate text-[11px] text-[#787774]">Personal Finance</div>
            </div>
          </div>

          <nav className="mt-4 flex gap-1 overflow-x-auto md:flex-col">
            {NAV_ITEMS.map((item) => {
              const active = activeTab === item.id;
              return (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => setActiveTab(item.id)}
                  className={`whitespace-nowrap rounded-md px-2.5 py-1.5 text-left text-sm transition-colors ${
                    active
                      ? "bg-[#EAEAE6] font-medium text-[#37352F]"
                      : "text-[#55534E] hover:bg-[#EFEFED]"
                  }`}
                >
                  {item.label}
                </button>
              );
            })}
          </nav>
        </div>

        <div className="mt-3 hidden border-t border-[#E9E9E7] pt-3 md:block">
          <p className="truncate px-2 text-xs text-[#787774]">{userEmail}</p>
          <button
            type="button"
            onClick={() => {
              clearAuth();
              setUserEmail(null);
            }}
            className="mt-1.5 w-full rounded-md px-2 py-1.5 text-left text-xs font-medium text-[#55534E] hover:bg-[#EFEFED]"
          >
            Sign out
          </button>
        </div>
      </aside>

      {/* Main Workspace Canvas */}
      <main className="flex-1 px-6 py-8 md:px-10">
        <div className="mx-auto max-w-5xl space-y-6">
          <header className="flex flex-wrap items-center justify-between gap-2 border-b border-[#E9E9E7] pb-4">
            <div>
              <h1 className="text-2xl font-semibold tracking-tight text-[#37352F]">
                {activeLabel}
              </h1>
              <p className="text-xs text-[#787774]">
                Monetra workspace · deterministic ₹ (INR) accounting
              </p>
            </div>
            <button
              type="button"
              onClick={() => {
                clearAuth();
                setUserEmail(null);
              }}
              className="rounded-md border border-[#E9E9E7] px-3 py-1 text-xs font-medium text-[#55534E] hover:bg-[#F7F7F5] md:hidden"
            >
              Sign out
            </button>
          </header>

          {loadError && (
            <div className="rounded-md border border-rose-200 bg-rose-50 px-4 py-2 text-xs text-rose-700">
              {loadError}
            </div>
          )}

          {activeTab === "overview" && (
            <div className="space-y-6">
              <SummaryCards summary={summary} />
              <CategoryChart breakdown={summary?.categoryBreakdown ?? []} />
            </div>
          )}

          {activeTab === "transactions" && (
            <TransactionSection
              categories={categories}
              transactionsPage={transactionsPage}
              filterType={filterType}
              filterCategoryId={filterCategoryId}
              onFilterChange={(type, catId) => {
                setFilterType(type);
                setFilterCategoryId(catId);
                setPage(0);
              }}
              onPageChange={setPage}
              onRefresh={loadDashboard}
            />
          )}

          {activeTab === "import" && (
            <CsvImportSection
              categories={categories}
              existingTransactions={transactionsPage?.content ?? []}
              onRefresh={loadDashboard}
            />
          )}

          {activeTab === "goals" && (
            <GoalsSection
              goals={goals}
              summary={summary}
              monthCount={trends.length}
              onRefresh={loadDashboard}
            />
          )}

          {activeTab === "budgets" && (
            <BudgetGenerator budgets={budgets} onRefresh={loadDashboard} />
          )}

          {activeTab === "simulator" && (
            <WhatIfSimulator summary={summary} monthCount={trends.length} />
          )}

          {activeTab === "insights" && <InsightsPanel />}
        </div>
      </main>
    </div>
  );
}
