"use client";

import { useState } from "react";
import { api } from "@/lib/api";
import { formatInr } from "@/lib/simulator";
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
        <div className="rounded-md border border-rose-200 bg-rose-50 px-4 py-2 text-xs text-rose-700">
          {error}
        </div>
      )}

      <div className="grid grid-cols-1 gap-5 lg:grid-cols-3">
        <form
          onSubmit={handleCreateCategory}
          className="rounded-lg border border-[#E9E9E7] bg-white p-5"
        >
          <h2 className="text-sm font-semibold text-[#37352F]">New Category</h2>
          <div className="mt-3 space-y-3">
            <input
              type="text"
              required
              placeholder="e.g. Groceries or Salary"
              value={catName}
              onChange={(e) => setCatName(e.target.value)}
              className="w-full rounded-md border border-[#E9E9E7] bg-[#F7F7F5] px-3 py-1.5 text-sm text-[#37352F] focus:border-[#28805B] focus:bg-white focus:outline-none"
            />
            <select
              value={catType}
              onChange={(e) => setCatType(e.target.value as TransactionType)}
              className="w-full rounded-md border border-[#E9E9E7] bg-[#F7F7F5] px-3 py-1.5 text-sm text-[#37352F] focus:border-[#28805B] focus:bg-white focus:outline-none"
            >
              <option value="EXPENSE">EXPENSE</option>
              <option value="INCOME">INCOME</option>
            </select>
            <button
              type="submit"
              className="w-full rounded-md bg-[#2F2E2A] px-4 py-1.5 text-sm font-medium text-white hover:bg-[#1F1E1B]"
            >
              Add Category
            </button>
          </div>
        </form>

        <form
          onSubmit={handleCreateTransaction}
          className="rounded-lg border border-[#E9E9E7] bg-white p-5 lg:col-span-2"
        >
          <h2 className="text-sm font-semibold text-[#37352F]">New Transaction</h2>
          <div className="mt-3 grid grid-cols-1 gap-3 sm:grid-cols-3">
            <select
              value={txType}
              onChange={(e) => {
                setTxType(e.target.value as TransactionType);
                setCategoryId("");
              }}
              className="rounded-md border border-[#E9E9E7] bg-[#F7F7F5] px-3 py-1.5 text-sm text-[#37352F] focus:border-[#28805B] focus:bg-white focus:outline-none"
            >
              <option value="EXPENSE">EXPENSE</option>
              <option value="INCOME">INCOME</option>
            </select>

            <input
              type="number"
              step="0.01"
              min="0.01"
              required
              placeholder="Amount (₹)"
              value={amount}
              onChange={(e) => setAmount(e.target.value)}
              className="rounded-md border border-[#E9E9E7] bg-[#F7F7F5] px-3 py-1.5 text-sm text-[#37352F] focus:border-[#28805B] focus:bg-white focus:outline-none"
            />

            <input
              type="date"
              required
              value={date}
              onChange={(e) => setDate(e.target.value)}
              className="rounded-md border border-[#E9E9E7] bg-[#F7F7F5] px-3 py-1.5 text-sm text-[#37352F] focus:border-[#28805B] focus:bg-white focus:outline-none"
            />

            <select
              value={categoryId || String(matchingCategories[0]?.id ?? "")}
              onChange={(e) => setCategoryId(e.target.value)}
              className="rounded-md border border-[#E9E9E7] bg-[#F7F7F5] px-3 py-1.5 text-sm text-[#37352F] focus:border-[#28805B] focus:bg-white focus:outline-none"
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
              className="rounded-md border border-[#E9E9E7] bg-[#F7F7F5] px-3 py-1.5 text-sm text-[#37352F] focus:border-[#28805B] focus:bg-white focus:outline-none"
            />

            <input
              type="text"
              placeholder="Description (optional)"
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              className="rounded-md border border-[#E9E9E7] bg-[#F7F7F5] px-3 py-1.5 text-sm text-[#37352F] focus:border-[#28805B] focus:bg-white focus:outline-none"
            />
          </div>

          <div className="mt-3 flex flex-wrap items-center justify-between gap-2">
            <label className="flex items-center gap-2 text-xs text-[#55534E]">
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
              className="rounded-md bg-[#2F2E2A] px-4 py-1.5 text-sm font-medium text-white hover:bg-[#1F1E1B] disabled:opacity-50"
            >
              {submitting ? "Saving..." : "Add Transaction"}
            </button>
          </div>
        </form>
      </div>

      <div className="rounded-lg border border-[#E9E9E7] bg-white p-5">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <h2 className="text-sm font-semibold text-[#37352F]">Transactions</h2>
          <div className="flex gap-2">
            <select
              value={filterType}
              onChange={(e) =>
                onFilterChange(e.target.value as TransactionType | "", filterCategoryId)
              }
              className="rounded-md border border-[#E9E9E7] bg-[#F7F7F5] px-3 py-1 text-xs text-[#37352F]"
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
              className="rounded-md border border-[#E9E9E7] bg-[#F7F7F5] px-3 py-1 text-xs text-[#37352F]"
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
              <tr className="border-b border-[#E9E9E7] text-xs text-[#787774]">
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
                  <td colSpan={7} className="py-6 text-center text-sm text-[#787774]">
                    No transactions found.
                  </td>
                </tr>
              ) : (
                rows.map((tx) => (
                  <tr key={tx.id} className="border-b border-[#F1F1EF] hover:bg-[#F7F7F5]">
                    <td className="py-2 pr-4 text-xs text-[#55534E]">{tx.date}</td>
                    <td className="py-2 pr-4">
                      <span
                        className={`rounded px-2 py-0.5 text-[11px] font-medium ${
                          tx.type === "INCOME"
                            ? "bg-emerald-50 text-[#28805B]"
                            : "bg-[#F1F1EF] text-[#37352F]"
                        }`}
                      >
                        {tx.type}
                      </span>
                    </td>
                    <td className="py-2 pr-4 text-sm text-[#37352F]">{tx.categoryName}</td>
                    <td className="py-2 pr-4 text-xs text-[#55534E]">{tx.paymentMethod}</td>
                    <td className="py-2 pr-4 text-xs text-[#787774]">{tx.description ?? "—"}</td>
                    <td className="py-2 pr-4 text-right text-sm font-medium text-[#37352F]">
                      {formatInr(tx.amount)}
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

        <div className="mt-4 flex items-center justify-between text-xs text-[#787774]">
          <span>
            Page {currentPage + 1} of {totalPages}
          </span>
          <div className="flex gap-2">
            <button
              type="button"
              disabled={transactionsPage?.first ?? true}
              onClick={() => onPageChange(currentPage - 1)}
              className="rounded border border-[#E9E9E7] px-3 py-1 text-[#37352F] hover:bg-[#F7F7F5] disabled:opacity-40"
            >
              Previous
            </button>
            <button
              type="button"
              disabled={transactionsPage?.last ?? true}
              onClick={() => onPageChange(currentPage + 1)}
              className="rounded border border-[#E9E9E7] px-3 py-1 text-[#37352F] hover:bg-[#F7F7F5] disabled:opacity-40"
            >
              Next
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
