"use client";

import { useMemo, useState } from "react";
import { api } from "@/lib/api";
import {
  loadLearnedRules,
  saveLearnedRule,
  suggestCategory,
  type CategorizationRule,
} from "@/lib/categorizer";
import {
  detectCsvColumnMapping,
  mapCsvRows,
  parseCsvMatrix,
  type CsvColumnMapping,
} from "@/lib/csvImport";
import { formatInr } from "@/lib/simulator";
import type { Category, Transaction } from "@/types/api";

interface CsvImportSectionProps {
  categories: Category[];
  existingTransactions: Transaction[];
  onRefresh: () => Promise<void>;
}

export function CsvImportSection({
  categories,
  existingTransactions,
  onRefresh,
}: CsvImportSectionProps) {
  const [rawMatrix, setRawMatrix] = useState<string[][]>([]);
  const [hasHeader, setHasHeader] = useState(true);
  const [dateCol, setDateCol] = useState(0);
  const [descCol, setDescCol] = useState(1);
  const [amountMode, setAmountMode] = useState<"single" | "split">("single");
  const [amountCol, setAmountCol] = useState(2);
  const [debitCol, setDebitCol] = useState(3);
  const [creditCol, setCreditCol] = useState(2);
  const [refCol, setRefCol] = useState<string>("");
  const [catCol, setCatCol] = useState<string>("");

  const [learnedRules, setLearnedRules] = useState<CategorizationRule[]>(() => loadLearnedRules());
  const [categoryOverrides, setCategoryOverrides] = useState<Record<number, number | null>>({});
  const [duplicateOverrides, setDuplicateOverrides] = useState<Record<number, boolean>>({});
  const [bulkCategoryId, setBulkCategoryId] = useState<string>("");

  const [importing, setImporting] = useState(false);
  const [importSummary, setImportSummary] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  function handleFileUpload(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0];
    if (!file) return;
    setError(null);
    setImportSummary(null);
    setCategoryOverrides({});
    setDuplicateOverrides({});
    const reader = new FileReader();
    reader.onload = () => {
      const text = typeof reader.result === "string" ? reader.result : "";
      const matrix = parseCsvMatrix(text);
      setRawMatrix(matrix);
      if (matrix.length > 0 && hasHeader) {
        const detected = detectCsvColumnMapping(matrix[0]);
        setDateCol(detected.dateCol);
        setDescCol(detected.descriptionCol);
        setAmountMode(detected.amountMode);
        if (detected.amountCol !== null) setAmountCol(detected.amountCol);
        if (detected.debitCol !== null) setDebitCol(detected.debitCol);
        if (detected.creditCol !== null) setCreditCol(detected.creditCol);
        setRefCol(detected.referenceCol !== null ? String(detected.referenceCol) : "");
        setCatCol(
          detected.categoryCol !== undefined && detected.categoryCol !== null
            ? String(detected.categoryCol)
            : ""
        );
      }
    };
    reader.readAsText(file);
  }

  const headers = useMemo(() => {
    if (rawMatrix.length === 0) return [];
    if (hasHeader) return rawMatrix[0];
    return rawMatrix[0].map((_, idx) => `Column ${idx + 1}`);
  }, [rawMatrix, hasHeader]);

  const dataRows = useMemo(() => {
    if (rawMatrix.length === 0) return [];
    return hasHeader ? rawMatrix.slice(1) : rawMatrix;
  }, [rawMatrix, hasHeader]);

  const mapping: CsvColumnMapping = useMemo(
    () => ({
      dateCol,
      descriptionCol: descCol,
      amountCol: amountMode === "single" ? amountCol : null,
      debitCol: amountMode === "split" ? debitCol : null,
      creditCol: amountMode === "split" ? creditCol : null,
      referenceCol: refCol !== "" ? Number(refCol) : null,
      categoryCol: catCol !== "" ? Number(catCol) : null,
    }),
    [dateCol, descCol, amountMode, amountCol, debitCol, creditCol, refCol, catCol]
  );

  const previewRows = useMemo(() => {
    const mapped = mapCsvRows(dataRows, mapping, existingTransactions);
    return mapped.map((row) => {
      if (row.error) {
        return { ...row, categoryId: null, categoryName: "—", reason: row.error };
      }
      const suggestion = suggestCategory(
        row.description,
        row.type,
        categories,
        learnedRules,
        row.csvCategory
      );
      const overrideId = categoryOverrides[row.rowIndex];
      const chosenId = overrideId !== undefined ? overrideId : suggestion.categoryId;
      const chosenCat = chosenId ? categories.find((c) => c.id === chosenId) : null;
      return {
        ...row,
        categoryId: chosenCat ? chosenCat.id : null,
        categoryName: chosenCat ? chosenCat.name : "Uncategorized",
        reason: overrideId !== undefined ? "Manual override (saved)" : suggestion.reason,
      };
    });
  }, [dataRows, mapping, existingTransactions, categories, learnedRules, categoryOverrides]);

  function handleCategoryChange(rowIndex: number, description: string, catIdStr: string) {
    const catId = catIdStr ? Number(catIdStr) : null;
    setCategoryOverrides((prev) => ({ ...prev, [rowIndex]: catId }));
    if (catId !== null) {
      const cat = categories.find((c) => c.id === catId);
      if (cat) {
        setLearnedRules(saveLearnedRule(description, cat));
      }
    }
  }

  function handleBulkAssignUncategorized() {
    if (!bulkCategoryId) return;
    const catId = Number(bulkCategoryId);
    const cat = categories.find((c) => c.id === catId);
    if (!cat) return;

    const nextOverrides = { ...categoryOverrides };
    for (const row of previewRows) {
      if (!row.error && row.type === cat.type && row.categoryId === null) {
        nextOverrides[row.rowIndex] = cat.id;
      }
    }
    setCategoryOverrides(nextOverrides);
  }

  async function handleImport() {
    setError(null);
    setImportSummary(null);

    const readyRows = previewRows.filter(
      (r) =>
        !r.error &&
        r.categoryId !== null &&
        (!r.suspectedDuplicate || duplicateOverrides[r.rowIndex])
    );

    if (readyRows.length === 0) {
      setError("No valid, categorized, non-duplicate rows ready to import.");
      return;
    }

    setImporting(true);
    let imported = 0;
    let failed = 0;
    try {
      for (const row of readyRows) {
        try {
          await api.createTransaction({
            type: row.type,
            amount: row.amount,
            date: row.date,
            categoryId: row.categoryId!,
            paymentMethod: "Bank Import",
            description: row.description,
            fixed: false,
          });
          imported++;
        } catch {
          failed++;
        }
      }
      const skippedDupes = previewRows.filter(
        (r) => !r.error && r.suspectedDuplicate && !duplicateOverrides[r.rowIndex]
      ).length;
      const rejected =
        previewRows.filter((r) => Boolean(r.error) || (!r.error && r.categoryId === null)).length +
        failed;
      setImportSummary(
        `Imported ${imported} row(s), skipped ${skippedDupes} duplicate(s), rejected ${rejected} invalid/uncategorized row(s).`
      );
      await onRefresh();
    } finally {
      setImporting(false);
    }
  }

  return (
    <div className="space-y-6">
      <div className="rounded-lg border border-[#E9E9E7] bg-[#F7F7F5] px-4 py-3 text-xs text-[#55534E]">
        <span className="font-semibold text-[#37352F]">In-browser CSV parsing:</span> Statements
        are parsed locally in your browser with duplicate fingerprinting and keyword/learned
        categorization. Raw CSV files are never uploaded to an LLM.
      </div>

      <div className="rounded-lg border border-[#E9E9E7] bg-white p-5 space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="text-sm font-semibold text-[#37352F]">Upload Bank Statement (CSV)</h2>
            <p className="text-xs text-[#787774]">
              Supports YYYY-MM-DD or DD/MM/YYYY dates, BOM, quoted fields, and signed or
              debit/credit columns.
            </p>
          </div>
          <input
            type="file"
            accept=".csv,text/csv"
            onChange={handleFileUpload}
            className="text-xs text-[#37352F] file:mr-3 file:rounded-md file:border file:border-[#E9E9E7] file:bg-[#F7F7F5] file:px-3 file:py-1.5 file:text-xs file:font-medium file:text-[#37352F] hover:file:bg-[#EAEAE6]"
          />
        </div>

        {headers.length > 0 && (
          <div className="grid grid-cols-2 gap-3 border-t border-[#E9E9E7] pt-4 text-xs sm:grid-cols-6">
            <label className="flex items-center gap-2 sm:col-span-6 text-[#55534E]">
              <input
                type="checkbox"
                checked={hasHeader}
                onChange={(e) => setHasHeader(e.target.checked)}
              />
              First row is header
            </label>

            <div>
              <span className="block text-[#787774]">Date column</span>
              <select
                value={dateCol}
                onChange={(e) => setDateCol(Number(e.target.value))}
                className="mt-1 w-full rounded border border-[#E9E9E7] bg-[#F7F7F5] px-2 py-1"
              >
                {headers.map((h, i) => (
                  <option key={i} value={i}>
                    {h || `Col ${i + 1}`}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <span className="block text-[#787774]">Description column</span>
              <select
                value={descCol}
                onChange={(e) => setDescCol(Number(e.target.value))}
                className="mt-1 w-full rounded border border-[#E9E9E7] bg-[#F7F7F5] px-2 py-1"
              >
                {headers.map((h, i) => (
                  <option key={i} value={i}>
                    {h || `Col ${i + 1}`}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <span className="block text-[#787774]">Amount mode</span>
              <select
                value={amountMode}
                onChange={(e) => setAmountMode(e.target.value as "single" | "split")}
                className="mt-1 w-full rounded border border-[#E9E9E7] bg-[#F7F7F5] px-2 py-1"
              >
                <option value="single">Signed Amount</option>
                <option value="split">Debit / Credit</option>
              </select>
            </div>

            {amountMode === "single" ? (
              <div>
                <span className="block text-[#787774]">Amount column</span>
                <select
                  value={amountCol}
                  onChange={(e) => setAmountCol(Number(e.target.value))}
                  className="mt-1 w-full rounded border border-[#E9E9E7] bg-[#F7F7F5] px-2 py-1"
                >
                  {headers.map((h, i) => (
                    <option key={i} value={i}>
                      {h || `Col ${i + 1}`}
                    </option>
                  ))}
                </select>
              </div>
            ) : (
              <>
                <div>
                  <span className="block text-[#787774]">Debit column</span>
                  <select
                    value={debitCol}
                    onChange={(e) => setDebitCol(Number(e.target.value))}
                    className="mt-1 w-full rounded border border-[#E9E9E7] bg-[#F7F7F5] px-2 py-1"
                  >
                    {headers.map((h, i) => (
                      <option key={i} value={i}>
                        {h || `Col ${i + 1}`}
                      </option>
                    ))}
                  </select>
                </div>
                <div>
                  <span className="block text-[#787774]">Credit column</span>
                  <select
                    value={creditCol}
                    onChange={(e) => setCreditCol(Number(e.target.value))}
                    className="mt-1 w-full rounded border border-[#E9E9E7] bg-[#F7F7F5] px-2 py-1"
                  >
                    {headers.map((h, i) => (
                      <option key={i} value={i}>
                        {h || `Col ${i + 1}`}
                      </option>
                    ))}
                  </select>
                </div>
              </>
            )}

            <div>
              <span className="block text-[#787774]">Reference (opt.)</span>
              <select
                value={refCol}
                onChange={(e) => setRefCol(e.target.value)}
                className="mt-1 w-full rounded border border-[#E9E9E7] bg-[#F7F7F5] px-2 py-1"
              >
                <option value="">None</option>
                {headers.map((h, i) => (
                  <option key={i} value={i}>
                    {h || `Col ${i + 1}`}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <span className="block text-[#787774]">Category (opt.)</span>
              <select
                value={catCol}
                onChange={(e) => setCatCol(e.target.value)}
                className="mt-1 w-full rounded border border-[#E9E9E7] bg-[#F7F7F5] px-2 py-1"
              >
                <option value="">None</option>
                {headers.map((h, i) => (
                  <option key={i} value={i}>
                    {h || `Col ${i + 1}`}
                  </option>
                ))}
              </select>
            </div>
          </div>
        )}
      </div>

      {error && (
        <div className="rounded-md border border-rose-200 bg-rose-50 px-4 py-2 text-xs text-rose-700">
          {error}
        </div>
      )}
      {importSummary && (
        <div className="rounded-md border border-emerald-200 bg-emerald-50 px-4 py-2 text-xs text-[#28805B]">
          {importSummary}
        </div>
      )}

      {previewRows.length > 0 && (
        <div className="rounded-lg border border-[#E9E9E7] bg-white p-5 space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <h3 className="text-sm font-semibold text-[#37352F]">
              Preview ({previewRows.length} rows)
            </h3>
            <div className="flex flex-wrap items-center gap-2">
              <select
                value={bulkCategoryId}
                onChange={(e) => setBulkCategoryId(e.target.value)}
                className="rounded border border-[#E9E9E7] bg-[#F7F7F5] px-2 py-1 text-xs"
              >
                <option value="">Bulk assign uncategorized...</option>
                {categories.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.name} ({c.type})
                  </option>
                ))}
              </select>
              <button
                type="button"
                onClick={handleBulkAssignUncategorized}
                className="rounded border border-[#E9E9E7] px-2.5 py-1 text-xs font-medium text-[#37352F] hover:bg-[#F7F7F5]"
              >
                Apply Bulk
              </button>
              <button
                type="button"
                disabled={importing}
                onClick={handleImport}
                className="rounded-md bg-[#2F2E2A] px-4 py-1.5 text-xs font-medium text-white hover:bg-[#1F1E1B] disabled:opacity-50"
              >
                {importing ? "Importing..." : "Import Valid Rows"}
              </button>
            </div>
          </div>

          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead>
                <tr className="border-b border-[#E9E9E7] text-[#787774]">
                  <th className="py-2 pr-3 font-medium">Date</th>
                  <th className="py-2 pr-3 font-medium">Description</th>
                  <th className="py-2 pr-3 font-medium">Amount</th>
                  <th className="py-2 pr-3 font-medium">Category</th>
                  <th className="py-2 pr-3 font-medium">Reason / Status</th>
                  <th className="py-2 font-medium">Duplicate</th>
                </tr>
              </thead>
              <tbody>
                {previewRows.map((row) => (
                  <tr key={row.rowIndex} className="border-b border-[#F1F1EF]">
                    <td className="py-2 pr-3 text-[#55534E]">{row.date}</td>
                    <td className="py-2 pr-3 text-[#37352F]">{row.description}</td>
                    <td className="py-2 pr-3 font-medium text-[#37352F]">
                      {row.error ? "—" : `${row.type === "EXPENSE" ? "-" : "+"}${formatInr(row.amount)}`}
                    </td>
                    <td className="py-2 pr-3">
                      {row.error ? (
                        "—"
                      ) : (
                        <select
                          value={row.categoryId ?? ""}
                          onChange={(e) =>
                            handleCategoryChange(row.rowIndex, row.description, e.target.value)
                          }
                          className="rounded border border-[#E9E9E7] bg-[#F7F7F5] px-2 py-1 text-xs"
                        >
                          <option value="">Uncategorized</option>
                          {categories
                            .filter((c) => c.type === row.type)
                            .map((c) => (
                              <option key={c.id} value={c.id}>
                                {c.name}
                              </option>
                            ))}
                        </select>
                      )}
                    </td>
                    <td className="py-2 pr-3 text-[#787774]">
                      {row.error ? (
                        <span className="text-rose-600">{row.error}</span>
                      ) : (
                        row.reason
                      )}
                    </td>
                    <td className="py-2">
                      {row.suspectedDuplicate ? (
                        <label className="flex items-center gap-1.5 text-amber-800">
                          <input
                            type="checkbox"
                            checked={Boolean(duplicateOverrides[row.rowIndex])}
                            onChange={(e) =>
                              setDuplicateOverrides((prev) => ({
                                ...prev,
                                [row.rowIndex]: e.target.checked,
                              }))
                            }
                          />
                          Import anyway
                        </label>
                      ) : (
                        <span className="text-[#787774]">No</span>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}
    </div>
  );
}
