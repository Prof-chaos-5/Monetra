import { toPaise } from "@/lib/simulator";
import type { Transaction, TransactionType } from "@/types/api";

export interface CsvColumnMapping {
  dateCol: number;
  descriptionCol: number;
  amountCol: number | null;
  debitCol: number | null;
  creditCol: number | null;
  referenceCol: number | null;
}

export interface ParsedCsvRow {
  rowIndex: number;
  date: string;
  description: string;
  amount: number;
  amountPaise: number;
  type: TransactionType;
  reference: string | null;
  fingerprint: string;
  suspectedDuplicate: boolean;
  error: string | null;
}

/**
 * RFC-4180-compatible CSV parser supporting BOM, CRLF/LF, quoted fields, and escaped quotes.
 */
export function parseCsvMatrix(rawText: string): string[][] {
  const text = rawText.replace(/^\uFEFF/, "");
  const rows: string[][] = [];
  let row: string[] = [];
  let cell = "";
  let inQuotes = false;

  for (let i = 0; i < text.length; i++) {
    const ch = text[i];
    if (inQuotes) {
      if (ch === '"') {
        if (text[i + 1] === '"') {
          cell += '"';
          i++;
        } else {
          inQuotes = false;
        }
      } else {
        cell += ch;
      }
    } else if (ch === '"') {
      inQuotes = true;
    } else if (ch === ",") {
      row.push(cell.trim());
      cell = "";
    } else if (ch === "\r" || ch === "\n") {
      if (ch === "\r" && text[i + 1] === "\n") i++;
      row.push(cell.trim());
      if (row.some((c) => c !== "")) {
        rows.push(row);
      }
      row = [];
      cell = "";
    } else {
      cell += ch;
    }
  }

  if (cell !== "" || row.length > 0) {
    row.push(cell.trim());
    if (row.some((c) => c !== "")) {
      rows.push(row);
    }
  }
  return rows;
}

export function normalizeCsvDate(raw: string): string | null {
  const s = raw.trim();
  if (/^\d{4}-\d{2}-\d{2}$/.test(s)) {
    return isValidIsoDate(s) ? s : null;
  }
  const slashOrDash = s.match(/^(\d{2})[/-](\d{2})[/-](\d{4})$/);
  if (slashOrDash) {
    const iso = `${slashOrDash[3]}-${slashOrDash[2]}-${slashOrDash[1]}`;
    return isValidIsoDate(iso) ? iso : null;
  }
  return null;
}

function isValidIsoDate(iso: string): boolean {
  const [y, m, d] = iso.split("-").map(Number);
  const dt = new Date(Date.UTC(y, m - 1, d));
  return dt.getUTCFullYear() === y && dt.getUTCMonth() === m - 1 && dt.getUTCDate() === d;
}

export function parseCsvAmount(raw: string): number | null {
  const cleaned = raw.replace(/[₹$,\s]/g, "").trim();
  if (!cleaned) return null;
  const num = Number(cleaned);
  return Number.isFinite(num) ? num : null;
}

export function buildFingerprint(
  date: string,
  amountPaise: number,
  type: TransactionType,
  description: string
): string {
  const normDesc = description.toLowerCase().replace(/\s+/g, " ").trim();
  return `${date}|${amountPaise}|${type}|${normDesc}`;
}

export function mapCsvRows(
  dataRows: string[][],
  mapping: CsvColumnMapping,
  existingTransactions: Transaction[]
): ParsedCsvRow[] {
  const existingFingerprints = new Set(
    existingTransactions.map((tx) =>
      buildFingerprint(tx.date, toPaise(tx.amount), tx.type, tx.description ?? "")
    )
  );
  const seenInFile = new Set<string>();
  const seenRefs = new Set<string>();

  return dataRows.map((cols, idx) => {
    const rowIndex = idx + 1;
    const rawDate = cols[mapping.dateCol] ?? "";
    const description = (cols[mapping.descriptionCol] ?? "").trim();
    const reference =
      mapping.referenceCol !== null ? (cols[mapping.referenceCol] ?? "").trim() || null : null;

    const date = normalizeCsvDate(rawDate);
    if (!date) {
      return invalidRow(rowIndex, rawDate, description, reference, `Invalid date "${rawDate}"`);
    }

    let signedAmount: number | null = null;
    if (mapping.amountCol !== null) {
      signedAmount = parseCsvAmount(cols[mapping.amountCol] ?? "");
    } else {
      const debit = mapping.debitCol !== null ? parseCsvAmount(cols[mapping.debitCol] ?? "") : null;
      const credit = mapping.creditCol !== null ? parseCsvAmount(cols[mapping.creditCol] ?? "") : null;
      if (debit && debit > 0) signedAmount = -debit;
      else if (credit && credit > 0) signedAmount = credit;
    }

    if (signedAmount === null || signedAmount === 0) {
      return invalidRow(rowIndex, date, description, reference, "Missing or zero amount");
    }

    const type: TransactionType = signedAmount > 0 ? "INCOME" : "EXPENSE";
    const absAmount = Math.abs(signedAmount);
    const amountPaise = toPaise(absAmount);
    if (amountPaise <= 0) {
      return invalidRow(rowIndex, date, description, reference, "Amount must be > 0");
    }

    const fingerprint = buildFingerprint(date, amountPaise, type, description);
    const isRefDup = reference !== null && seenRefs.has(reference);
    const isFpDup = existingFingerprints.has(fingerprint) || seenInFile.has(fingerprint);

    if (reference !== null) seenRefs.add(reference);
    seenInFile.add(fingerprint);

    return {
      rowIndex,
      date,
      description: description || "Imported transaction",
      amount: absAmount,
      amountPaise,
      type,
      reference,
      fingerprint,
      suspectedDuplicate: isRefDup || isFpDup,
      error: null,
    };
  });
}

function invalidRow(
  rowIndex: number,
  date: string,
  description: string,
  reference: string | null,
  error: string
): ParsedCsvRow {
  return {
    rowIndex,
    date,
    description,
    amount: 0,
    amountPaise: 0,
    type: "EXPENSE",
    reference,
    fingerprint: "",
    suspectedDuplicate: false,
    error,
  };
}
