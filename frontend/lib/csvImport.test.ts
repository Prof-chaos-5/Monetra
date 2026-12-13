import { describe, expect, it } from "vitest";
import { suggestCategory } from "./categorizer";
import { mapCsvRows, parseCsvMatrix } from "./csvImport";
import type { Category, Transaction } from "@/types/api";

const CATEGORIES: Category[] = [
  { id: 1, name: "Dining", type: "EXPENSE" },
  { id: 2, name: "Groceries", type: "EXPENSE" },
  { id: 3, name: "Salary", type: "INCOME" },
];

describe("CSV Parser & Duplicate Detection", () => {
  it("parses BOM, CRLF, quoted commas, and skips blank rows", () => {
    const csv = `\uFEFFDate,Description,Amount\r\n2026-03-10,"Swiggy, Bangalore",-450.50\r\n\r\n15/03/2026,"Acme Payroll",50000\r\n`;
    const matrix = parseCsvMatrix(csv);
    expect(matrix).toHaveLength(3);
    expect(matrix[1][1]).toBe("Swiggy, Bangalore");

    const mapped = mapCsvRows(
      matrix.slice(1),
      { dateCol: 0, descriptionCol: 1, amountCol: 2, debitCol: null, creditCol: null, referenceCol: null },
      []
    );
    expect(mapped[0].error).toBeNull();
    expect(mapped[0].type).toBe("EXPENSE");
    expect(mapped[0].amount).toBe(450.5);
    expect(mapped[1].date).toBe("2026-03-15");
    expect(mapped[1].type).toBe("INCOME");
  });

  it("flags suspected duplicates against existing transactions and malformed rows", () => {
    const existing: Transaction[] = [
      {
        id: 10,
        type: "EXPENSE",
        amount: 250,
        date: "2026-03-10",
        categoryId: 1,
        categoryName: "Dining",
        paymentMethod: "Card",
        description: "Coffee",
        fixed: false,
      },
    ];

    const mapped = mapCsvRows(
      [
        ["2026-03-10", "Coffee", "-250.00"],
        ["bad-date", "Coffee", "-250.00"],
      ],
      { dateCol: 0, descriptionCol: 1, amountCol: 2, debitCol: null, creditCol: null, referenceCol: null },
      existing
    );

    expect(mapped[0].suspectedDuplicate).toBe(true);
    expect(mapped[1].error).toContain("Invalid date");
  });
});

describe("Auto-Categorizer", () => {
  it("matches keyword rules and prioritizes learned rules", () => {
    const s1 = suggestCategory("Swiggy Order #123", "EXPENSE", CATEGORIES, []);
    expect(s1.categoryId).toBe(1);
    expect(s1.reason).toContain("keyword");

    const s2 = suggestCategory("Local Kirana Store", "EXPENSE", CATEGORIES, [
      { normalizedMerchant: "local kirana", categoryId: 2, categoryName: "Groceries" },
    ]);
    expect(s2.categoryId).toBe(2);
    expect(s2.reason).toContain("Learned rule");
  });

  it("marks unknown or ambiguous descriptions as Uncategorized", () => {
    const unknown = suggestCategory("Random Merchant XYZ", "EXPENSE", CATEGORIES, []);
    expect(unknown.categoryId).toBeNull();
    expect(unknown.categoryName).toBe("Uncategorized");

    const ambiguous = suggestCategory("Swiggy Grocery Mart", "EXPENSE", CATEGORIES, []);
    expect(ambiguous.categoryId).toBeNull();
    expect(ambiguous.reason).toContain("Ambiguous");
  });
});
