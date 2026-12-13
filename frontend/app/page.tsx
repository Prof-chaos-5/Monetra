"use client";

import { useCallback, useEffect, useState } from "react";
import { AuthForm } from "@/components/AuthForm";
import { BudgetGenerator } from "@/components/BudgetGenerator";
import { CategoryChart } from "@/components/CategoryChart";
import { InsightsPanel } from "@/components/InsightsPanel";
import { SummaryCards } from "@/components/SummaryCards";
import { TransactionSection } from "@/components/TransactionSection";
import { api, clearAuth, getStoredAuth } from "@/lib/api";
import type {
  AnalyticsSummary,
  Budget,
  Category,
  PagedResponse,
  Transaction,
  TransactionType,
} from "@/types/api";

export default function HomePage() {
  const [userEmail, setUserEmail] = useState<string | null>(null);
  const [ready, setReady] = useState(false);

  const [summary, setSummary] = useState<AnalyticsSummary | null>(null);
  const [categories, setCategories] = useState<Category[]>([]);
  const [transactionsPage, setTransactionsPage] = useState<PagedResponse<Transaction> | null>(null);
  const [budgets, setBudgets] = useState<Budget[]>([]);

  const [page, setPage] = useState(0);
  const [filterType, setFilterType] = useState<TransactionType | "">("");
  const [filterCategoryId, setFilterCategoryId] = useState<number | "">("");
  const [loadError, setLoadError] = useState<string | null>(null);

  const loadDashboard = useCallback(async () => {
    setLoadError(null);
    try {
      const [summaryData, categoriesData, txData, budgetsData] = await Promise.all([
        api.getAnalyticsSummary(),
        api.listCategories(),
        api.listTransactions({
          page,
          size: 10,
          type: filterType,
          categoryId: filterCategoryId,
        }),
        api.listBudgets(),
      ]);
      setSummary(summaryData);
      setCategories(categoriesData);
      setTransactionsPage(txData);
      setBudgets(budgetsData);
    } catch (err) {
      setLoadError(err instanceof Error ? err.message : "Failed to load dashboard");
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
      <main className="px-4 py-8">
        <AuthForm onSuccess={(email) => setUserEmail(email)} />
      </main>
    );
  }

  return (
    <main className="mx-auto max-w-6xl space-y-6 px-4 py-8">
      <header className="flex flex-wrap items-center justify-between gap-4">
        <div className="flex items-center gap-3">
          <img
            src="/logo.png"
            alt="Monetra logo"
            className="h-10 w-10 rounded-lg bg-black object-contain p-1"
          />
          <div>
            <h1 className="text-2xl font-semibold text-slate-900">Monetra</h1>
            <p className="text-sm text-slate-600">Signed in as {userEmail}</p>
          </div>
        </div>
        <button
          type="button"
          onClick={() => {
            clearAuth();
            setUserEmail(null);
          }}
          className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm font-medium text-slate-700 hover:bg-slate-50"
        >
          Sign out
        </button>
      </header>

      {loadError && (
        <div className="rounded-lg border border-red-200 bg-red-50 px-4 py-2 text-sm text-red-700">
          {loadError}
        </div>
      )}

      <SummaryCards summary={summary} />
      <CategoryChart breakdown={summary?.categoryBreakdown ?? []} />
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
      <BudgetGenerator budgets={budgets} onRefresh={loadDashboard} />
      <InsightsPanel />
    </main>
  );
}
