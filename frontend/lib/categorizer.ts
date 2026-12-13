import type { Category, TransactionType } from "@/types/api";

export interface CategorizationRule {
  normalizedMerchant: string;
  categoryId: number;
  categoryName: string;
}

export interface CategorizationSuggestion {
  categoryId: number | null;
  categoryName: string;
  reason: string;
}

const RULES_STORAGE_KEY = "monetra_cat_rules";

const DEFAULT_KEYWORDS: { pattern: RegExp; categoryHint: string; type: TransactionType; label: string }[] = [
  { pattern: /\b(swiggy|zomato|restaurant|cafe|bistro|coffee|starbucks|dining)\b/i, categoryHint: "dining", type: "EXPENSE", label: "dining/food keyword" },
  { pattern: /\b(blinkit|zepto|bigbasket|dmart|grocery|groceries|supermarket|mart)\b/i, categoryHint: "groceries", type: "EXPENSE", label: "grocery keyword" },
  { pattern: /\b(rent|landlord|lease|housing)\b/i, categoryHint: "rent", type: "EXPENSE", label: "housing/rent keyword" },
  { pattern: /\b(bescom|electricity|electric|water|gas|internet|airtel|jio|broadband|utility|utilities)\b/i, categoryHint: "utilities", type: "EXPENSE", label: "utility keyword" },
  { pattern: /\b(salary|payroll|stipend|bonus|employer)\b/i, categoryHint: "salary", type: "INCOME", label: "income/salary keyword" },
];

export function normalizeMerchantKey(description: string): string {
  return description
    .toLowerCase()
    .replace(/[^a-z0-9\s]/g, " ")
    .replace(/\s+/g, " ")
    .trim();
}

export function loadLearnedRules(): CategorizationRule[] {
  if (typeof window === "undefined") return [];
  try {
    const raw = localStorage.getItem(RULES_STORAGE_KEY);
    return raw ? (JSON.parse(raw) as CategorizationRule[]) : [];
  } catch {
    return [];
  }
}

export function saveLearnedRule(description: string, category: Category): CategorizationRule[] {
  const normalizedMerchant = normalizeMerchantKey(description);
  if (!normalizedMerchant) return loadLearnedRules();
  const existing = loadLearnedRules().filter((r) => r.normalizedMerchant !== normalizedMerchant);
  const updated = [
    { normalizedMerchant, categoryId: category.id, categoryName: category.name },
    ...existing,
  ];
  if (typeof window !== "undefined") {
    localStorage.setItem(RULES_STORAGE_KEY, JSON.stringify(updated));
  }
  return updated;
}

export function suggestCategory(
  description: string,
  txType: TransactionType,
  categories: Category[],
  learnedRules: CategorizationRule[],
  csvCategory: string | null = null
): CategorizationSuggestion {
  if (csvCategory) {
    const csvLower = csvCategory.trim().toLowerCase();
    const directMatch = categories.find(
      (c) => c.type === txType && c.name.trim().toLowerCase() === csvLower
    );
    if (directMatch) {
      return {
        categoryId: directMatch.id,
        categoryName: directMatch.name,
        reason: `CSV category column ("${csvCategory}")`,
      };
    }
  }

  const normalized = normalizeMerchantKey(description);
  if (!normalized) {
    return { categoryId: null, categoryName: "Uncategorized", reason: "No description provided" };
  }

  // 1. User-learned rules take priority
  const learned = learnedRules.find((r) => normalized.includes(r.normalizedMerchant));
  if (learned) {
    const match = categories.find((c) => c.id === learned.categoryId && c.type === txType);
    if (match) {
      return {
        categoryId: match.id,
        categoryName: match.name,
        reason: `Learned rule ("${learned.normalizedMerchant}")`,
      };
    }
  }

  // 2. Built-in keyword rules matched against user's existing categories
  const matchingKeywords = DEFAULT_KEYWORDS.filter(
    (k) => k.type === txType && k.pattern.test(description)
  );
  if (matchingKeywords.length > 1) {
    return {
      categoryId: null,
      categoryName: "Uncategorized",
      reason: "Ambiguous description matches multiple rules",
    };
  }
  if (matchingKeywords.length === 1) {
    const rule = matchingKeywords[0];
    const cat = categories.find(
      (c) => c.type === txType && c.name.trim().toLowerCase() === rule.categoryHint
    );
    if (cat) {
      return {
        categoryId: cat.id,
        categoryName: cat.name,
        reason: `Matched ${rule.label}`,
      };
    }
  }

  return {
    categoryId: null,
    categoryName: "Uncategorized",
    reason: "No matching rule — assign manually",
  };
}
