"use client";

import { useState } from "react";
import { api } from "@/lib/api";
import type { Category, PagedResponse, Transaction, TransactionType } from "@/types/api";

interface TransactionSectionProps {
  categories: Category[];
  transactionsPage: PagedResponse<Transaction> | null;
  filterType: TransactionType | "";
  filterCategoryId: number | "";
  onFilterChange: (type: TransactionType | "", categoryId: number | "") => void;
  onPageChange: (page: number) => void;
  onRefresh: () => Promise<void>;
}

export function TransactionSection({
  categories,
  transactionsPage,
  filterType,
  filterCategoryId,
  onFilterChange,
  onPageChange,
  onRefresh,
}: TransactionSectionProps) {
  const [catName, setCatName] = useState("");
  const [catType, setCatType] = useState<TransactionType>("EXPENSE");

  const [txType, setTxType] = useState<TransactionType>("EXPENSE");
  const [amount, setAmount] = useState("");
  const [date, setDate] = useState(() => new Date().toISOString().slice(0, 10));
  const [categoryId, setCategoryId] = useState<string>("");
  const [paymentMethod, setPaymentMethod] = useState("Card");
  const [description, setDescription] = useState("");
  const [fixed, setFixed] = useState(false);

  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const matchingCategories = categories.filter((c) => c.type === txType);

  async function handleCreateCategory(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    try {
      await api.createCategory(catName, catType);
      setCatName("");
      await onRefresh();
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to create category");
    }
  }

  async function handleCreateTransaction(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    const chosenCatId = categoryId ? Number(categoryId) : matchingCategories[0]?.id;
    if (!chosenCatId) {
      setError(`Create a ${txType} category first.`);
      return;
    }
    setSubmitting(true);
    try {
      await api.createTransaction({
        type: txType,
        amount: Number(amount),
        date,
        categoryId: chosenCatId,
        paymentMethod,
        description: description.trim() || null,
        fixed,
      });
      setAmount("");
      setDescription("");
      await onRefresh();
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to create transaction");
    } finally {
      setSubmitting(false);
    }
  }

  async function handleDelete(id: number) {
    setError(null);
    try {
      await api.deleteTransaction(id);
      await onRefresh();
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to delete transaction");
    }
  }

  const rows = transactionsPage?.content ?? [];
  const currentPage = transactionsPage?.page ?? 0;
  const totalPages = Math.max(1, transactionsPage?.totalPages ?? 1);

  return (
    <div className="space-y-6">
      {error && (
        <div className="rounded-lg border border-red-200 bg-red-50 px-4 py-2 text-sm text-red-700">
          {error}
        </div>
      )}

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-3">
        <form
          onSubmit={handleCreateCategory}
          className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm"
        >
          <h2 className="text-base font-semibold text-slate-900">New Category</h2>
          <div className="mt-4 space-y-3">
            <input
              type="text"
              required
              placeholder="e.g. Groceries or Salary"
              value={catName}
              onChange={(e) => setCatName(e.target.value)}
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
            <select
              value={catType}
              onChange={(e) => setCatType(e.target.value as TransactionType)}
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            >
              <option value="EXPENSE">EXPENSE</option>
              <option value="INCOME">INCOME</option>
            </select>
            <button
              type="submit"
              className="w-full rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-800"
            >
              Add Category
            </button>
          </div>
        </form>

        <form
          onSubmit={handleCreateTransaction}
          className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm lg:col-span-2"
        >
          <h2 className="text-base font-semibold text-slate-900">New Transaction</h2>
          <div className="mt-4 grid grid-cols-1 gap-3 sm:grid-cols-3">
            <select
              value={txType}
              onChange={(e) => {
                setTxType(e.target.value as TransactionType);
                setCategoryId("");
              }}
              className="rounded-lg border border-slate-300 px-3 py-2 text-sm"
            >
              <option value="EXPENSE">EXPENSE</option>
              <option value="INCOME">INCOME</option>
            </select>

            <input
              type="number"
              step="0.01"
              min="0.01"
              required
              placeholder="Amount"
              value={amount}
              onChange={(e) => setAmount(e.target.value)}
              className="rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />

            <input
              type="date"
              required
              value={date}
              onChange={(e) => setDate(e.target.value)}
              className="rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />

            <select
              value={categoryId || String(matchingCategories[0]?.id ?? "")}
              onChange={(e) => setCategoryId(e.target.value)}
              className="rounded-lg border border-slate-300 px-3 py-2 text-sm"
            >
              {matchingCategories.length === 0 ? (
                <option value="">No {txType} categories</option>
              ) : (
                matchingCategories.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.name}
                  </option>
                ))
              )}
            </select>

            <input
              type="text"
              required
              placeholder="Payment method"
              value={paymentMethod}
              onChange={(e) => setPaymentMethod(e.target.value)}
              className="rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />

            <input
              type="text"
              placeholder="Description (optional)"
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              className="rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>

          <div className="mt-3 flex items-center justify-between">
            <label className="flex items-center gap-2 text-sm text-slate-700">
              <input
                type="checkbox"
                checked={fixed}
                onChange={(e) => setFixed(e.target.checked)}
              />
              Fixed recurring expense/income
            </label>
            <button
              type="submit"
              disabled={submitting}
              className="rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-800 disabled:opacity-50"
            >
              {submitting ? "Saving..." : "Add Transaction"}
            </button>
          </div>
        </form>
      </div>

      <div className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <h2 className="text-base font-semibold text-slate-900">Transactions</h2>
          <div className="flex gap-2">
            <select
              value={filterType}
              onChange={(e) =>
                onFilterChange(e.target.value as TransactionType | "", filterCategoryId)
              }
              className="rounded-lg border border-slate-300 px-3 py-1.5 text-sm"
            >
              <option value="">All types</option>
              <option value="EXPENSE">EXPENSE</option>
              <option value="INCOME">INCOME</option>
            </select>

            <select
              value={filterCategoryId}
              onChange={(e) =>
                onFilterChange(
                  filterType,
                  e.target.value ? Number(e.target.value) : ""
                )
              }
              className="rounded-lg border border-slate-300 px-3 py-1.5 text-sm"
            >
              <option value="">All categories</option>
              {categories.map((c) => (
                <option key={c.id} value={c.id}>
                  {c.name}
                </option>
              ))}
            </select>
          </div>
        </div>

        <div className="mt-4 overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead>
              <tr className="border-b border-slate-200 text-slate-500">
                <th className="py-2 pr-4 font-medium">Date</th>
                <th className="py-2 pr-4 font-medium">Type</th>
                <th className="py-2 pr-4 font-medium">Category</th>
                <th className="py-2 pr-4 font-medium">Method</th>
                <th className="py-2 pr-4 font-medium">Description</th>
                <th className="py-2 pr-4 text-right font-medium">Amount</th>
                <th className="py-2 text-right font-medium">Action</th>
              </tr>
            </thead>
            <tbody>
              {rows.length === 0 ? (
                <tr>
                  <td colSpan={7} className="py-6 text-center text-slate-500">
                    No transactions found.
                  </td>
                </tr>
              ) : (
                rows.map((tx) => (
                  <tr key={tx.id} className="border-b border-slate-100">
                    <td className="py-2 pr-4">{tx.date}</td>
                    <td className="py-2 pr-4">
                      <span
                        className={`rounded px-2 py-0.5 text-xs font-medium ${
                          tx.type === "INCOME"
                            ? "bg-emerald-50 text-emerald-700"
                            : "bg-rose-50 text-rose-700"
                        }`}
                      >
                        {tx.type}
                      </span>
                    </td>
                    <td className="py-2 pr-4">{tx.categoryName}</td>
                    <td className="py-2 pr-4">{tx.paymentMethod}</td>
                    <td className="py-2 pr-4 text-slate-600">{tx.description ?? "—"}</td>
                    <td className="py-2 pr-4 text-right font-medium">
                      ${tx.amount.toFixed(2)}
                    </td>
                    <td className="py-2 text-right">
                      <button
                        type="button"
                        onClick={() => handleDelete(tx.id)}
                        className="text-xs font-medium text-rose-600 hover:underline"
                      >
                        Delete
                      </button>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>

        <div className="mt-4 flex items-center justify-between text-sm text-slate-600">
          <span>
            Page {currentPage + 1} of {totalPages}
          </span>
          <div className="flex gap-2">
            <button
              type="button"
              disabled={transactionsPage?.first ?? true}
              onClick={() => onPageChange(currentPage - 1)}
              className="rounded border border-slate-300 px-3 py-1 disabled:opacity-40"
            >
              Previous
            </button>
            <button
              type="button"
              disabled={transactionsPage?.last ?? true}
              onClick={() => onPageChange(currentPage + 1)}
              className="rounded border border-slate-300 px-3 py-1 disabled:opacity-40"
            >
              Next
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
