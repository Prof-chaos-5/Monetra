import type {
  AnalyticsSummary,
  ApiErrorBody,
  AuthResponse,
  Budget,
  Category,
  GenerateBudgetRequest,
  InsightsResponse,
  MonthlyTrendItem,
  PagedResponse,
  SavingsGoal,
  SavingsGoalRequest,
  Transaction,
  TransactionRequest,
  TransactionType,
} from "@/types/api";

const API_BASE = process.env.NEXT_PUBLIC_API_URL ?? "http://localhost:8080";
const TOKEN_KEY = "finsight_jwt";
const EMAIL_KEY = "finsight_email";

export function getStoredAuth(): { token: string; email: string } | null {
  if (typeof window === "undefined") return null;
  const token = localStorage.getItem(TOKEN_KEY);
  const email = localStorage.getItem(EMAIL_KEY);
  if (!token || !email) return null;
  return { token, email };
}

export function storeAuth(auth: AuthResponse): void {
  localStorage.setItem(TOKEN_KEY, auth.token);
  localStorage.setItem(EMAIL_KEY, auth.email);
}

export function clearAuth(): void {
  localStorage.removeItem(TOKEN_KEY);
  localStorage.removeItem(EMAIL_KEY);
}

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  const auth = getStoredAuth();
  const headers = new Headers(init.headers);
  if (init.body && !headers.has("Content-Type")) {
    headers.set("Content-Type", "application/json");
  }
  if (auth) {
    headers.set("Authorization", `Bearer ${auth.token}`);
  }

  const res = await fetch(`${API_BASE}${path}`, { ...init, headers });
  if (!res.ok) {
    let message = `Request failed (${res.status})`;
    try {
      const err = (await res.json()) as ApiErrorBody;
      if (err.fieldErrors && err.fieldErrors.length > 0) {
        message = err.fieldErrors.map((f) => `${f.field}: ${f.message}`).join("; ");
      } else if (err.message) {
        message = err.message;
      }
    } catch {
      // ignore non-JSON error body
    }
    throw new Error(message);
  }
  if (res.status === 204) {
    return undefined as T;
  }
  return (await res.json()) as T;
}

export const api = {
  register(email: string, password: string): Promise<AuthResponse> {
    return request<AuthResponse>("/api/auth/register", {
      method: "POST",
      body: JSON.stringify({ email, password }),
    });
  },

  login(email: string, password: string): Promise<AuthResponse> {
    return request<AuthResponse>("/api/auth/login", {
      method: "POST",
      body: JSON.stringify({ email, password }),
    });
  },

  listCategories(): Promise<Category[]> {
    return request<Category[]>("/api/categories");
  },

  createCategory(name: string, type: TransactionType): Promise<Category> {
    return request<Category>("/api/categories", {
      method: "POST",
      body: JSON.stringify({ name, type }),
    });
  },

  listTransactions(params: {
    page?: number;
    size?: number;
    type?: TransactionType | "";
    categoryId?: number | "";
  } = {}): Promise<PagedResponse<Transaction>> {
    const qs = new URLSearchParams();
    qs.set("page", String(params.page ?? 0));
    qs.set("size", String(params.size ?? 10));
    if (params.type) qs.set("type", params.type);
    if (params.categoryId) qs.set("categoryId", String(params.categoryId));
    return request<PagedResponse<Transaction>>(`/api/transactions?${qs.toString()}`);
  },

  createTransaction(payload: TransactionRequest): Promise<Transaction> {
    return request<Transaction>("/api/transactions", {
      method: "POST",
      body: JSON.stringify(payload),
    });
  },

  deleteTransaction(id: number): Promise<void> {
    return request<void>(`/api/transactions/${id}`, { method: "DELETE" });
  },

  getAnalyticsSummary(): Promise<AnalyticsSummary> {
    return request<AnalyticsSummary>("/api/analytics/summary");
  },

  getAnalyticsTrends(): Promise<MonthlyTrendItem[]> {
    return request<MonthlyTrendItem[]>("/api/analytics/trends");
  },

  listBudgets(): Promise<Budget[]> {
    return request<Budget[]>("/api/budgets");
  },

  generateBudget(payload: GenerateBudgetRequest): Promise<Budget> {
    return request<Budget>("/api/budgets/generate", {
      method: "POST",
      body: JSON.stringify(payload),
    });
  },

  generateInsights(consent: boolean): Promise<InsightsResponse> {
    return request<InsightsResponse>("/api/ai/insights", {
      method: "POST",
      body: JSON.stringify({ consent }),
    });
  },

  listSavingsGoals(): Promise<SavingsGoal[]> {
    return request<SavingsGoal[]>("/api/savings-goals");
  },

  createSavingsGoal(payload: SavingsGoalRequest): Promise<SavingsGoal> {
    return request<SavingsGoal>("/api/savings-goals", {
      method: "POST",
      body: JSON.stringify(payload),
    });
  },
};
