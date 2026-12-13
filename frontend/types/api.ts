export type TransactionType = "INCOME" | "EXPENSE";
export type BudgetPeriod = "WEEKLY" | "MONTHLY";
export type BudgetSource = "AI" | "FALLBACK";

export interface AuthResponse {
  token: string;
  userId: number;
  email: string;
}

export interface Category {
  id: number;
  name: string;
  type: TransactionType;
}

export interface Transaction {
  id: number;
  type: TransactionType;
  amount: number;
  date: string;
  categoryId: number;
  categoryName: string;
  paymentMethod: string;
  description: string | null;
  fixed: boolean;
}

export interface TransactionRequest {
  type: TransactionType;
  amount: number;
  date: string;
  categoryId: number;
  paymentMethod: string;
  description: string | null;
  fixed: boolean;
}

export interface PagedResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  first: boolean;
  last: boolean;
}

export interface CategoryBreakdownItem {
  categoryId: number;
  categoryName: string;
  type: TransactionType;
  totalAmount: number;
  percentageOfTypeTotal: number;
}

export interface AnalyticsSummary {
  startDate: string | null;
  endDate: string | null;
  totalIncome: number;
  totalExpenditure: number;
  netSavings: number;
  savingsRatePercent: number;
  categoryBreakdown: CategoryBreakdownItem[];
}

export interface MonthlyTrendItem {
  month: string;
  totalIncome: number;
  totalExpenditure: number;
  netSavings: number;
}

export interface BudgetAllocation {
  categoryId: number;
  categoryName: string;
  amount: number;
}

export interface Budget {
  id: number;
  period: BudgetPeriod;
  startDate: string;
  totalIncome: number;
  savingsTarget: number;
  totalAllocated: number;
  source: BudgetSource;
  createdAt: string;
  allocations: BudgetAllocation[];
}

export interface GenerateBudgetRequest {
  period: BudgetPeriod;
  startDate: string;
  totalIncome: number;
  minimumSavingsTarget: number;
  consentForAi: boolean;
}

export interface AnomalyItem {
  transactionId: number;
  categoryId: number;
  categoryName: string;
  date: string;
  amount: number;
  categoryMonthlyAverage: number;
  ratioToAverage: number;
  expectedMin: number;
  expectedMax: number;
  reason: string;
}

export interface InsightsResponse {
  source: BudgetSource;
  summary: string;
  recommendations: string[];
  anomalyExplanations: string[];
  anomalies: AnomalyItem[];
}

export interface SavingsGoal {
  id: number;
  name: string;
  targetAmount: number;
  monthlyContribution: number;
  targetDate: string;
}

export interface SavingsGoalRequest {
  name: string;
  targetAmount: number;
  monthlyContribution: number;
  targetDate: string;
}

export interface ApiErrorBody {
  timestamp: string;
  status: number;
  error: string;
  message: string;
  path: string;
  fieldErrors?: { field: string; message: string }[];
}
