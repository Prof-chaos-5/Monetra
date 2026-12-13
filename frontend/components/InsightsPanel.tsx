"use client";

import { useEffect, useState } from "react";
import { api } from "@/lib/api";
import { formatInr } from "@/lib/simulator";
import type { InsightsResponse } from "@/types/api";

const DISMISSED_KEY = "monetra_dismissed_anomalies";

export function InsightsPanel() {
  const [consent, setConsent] = useState(false);
  const [insights, setInsights] = useState<InsightsResponse | null>(null);
  const [dismissedIds, setDismissedIds] = useState<number[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    if (typeof window === "undefined") return;
    try {
      const raw = localStorage.getItem(DISMISSED_KEY);
      if (raw) setDismissedIds(JSON.parse(raw) as number[]);
    } catch {
      // ignore
    }
  }, []);

  function dismissAnomaly(txId: number) {
    const next = Array.from(new Set([...dismissedIds, txId]));
    setDismissedIds(next);
    if (typeof window !== "undefined") {
      localStorage.setItem(DISMISSED_KEY, JSON.stringify(next));
    }
  }

  async function handleGenerate(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    setLoading(true);
    try {
      const res = await api.generateInsights(consent);
      setInsights(res);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to generate insights");
    } finally {
      setLoading(false);
    }
  }

  const visibleAnomalies =
    insights?.anomalies.filter((a) => !dismissedIds.includes(a.transactionId)) ?? [];

  return (
    <div className="rounded-lg border border-[#E9E9E7] bg-white p-5">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div>
          <h2 className="text-sm font-semibold text-[#37352F]">
            AI Financial Insights & Unusual Spending
          </h2>
          <p className="mt-0.5 text-xs text-[#787774]">
            Flags unusual spending (not fraud detection) using local median/MAD thresholds; AI
            explains flagged items only when consented.
          </p>
        </div>
        {insights && (
          <span
            className={`rounded px-2 py-0.5 text-[11px] font-medium ${
              insights.source === "AI"
                ? "bg-emerald-50 text-[#28805B]"
                : "bg-[#EAEAE6] text-[#55534E]"
            }`}
          >
            Source: {insights.source}
          </span>
        )}
      </div>

      <form onSubmit={handleGenerate} className="mt-4 flex flex-wrap items-center justify-between gap-3">
        <label className="flex items-center gap-2 text-xs text-[#55534E]">
          <input
            type="checkbox"
            checked={consent}
            onChange={(e) => setConsent(e.target.checked)}
          />
          I consent to sending anonymized aggregates and flagged anomaly numbers to AI
        </label>
        <button
          type="submit"
          disabled={loading}
          className="rounded-md bg-[#2F2E2A] px-4 py-1.5 text-sm font-medium text-white hover:bg-[#1F1E1B] disabled:opacity-50"
        >
          {loading ? "Analyzing..." : "Generate Insights"}
        </button>
      </form>

      {error && (
        <div className="mt-3 rounded-md border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-700">
          {error}
        </div>
      )}

      {insights && (
        <div className="mt-5 space-y-4 border-t border-[#E9E9E7] pt-4">
          <p className="text-sm text-[#37352F]">{insights.summary}</p>

          {insights.recommendations.length > 0 && (
            <div>
              <h3 className="text-xs font-semibold uppercase tracking-wide text-[#787774]">
                Recommendations
              </h3>
              <ul className="mt-2 list-disc space-y-1 pl-5 text-sm text-[#55534E]">
                {insights.recommendations.map((rec, idx) => (
                  <li key={idx}>{rec}</li>
                ))}
              </ul>
            </div>
          )}

          {visibleAnomalies.length > 0 && (
            <div>
              <h3 className="text-xs font-semibold uppercase tracking-wide text-[#787774]">
                Unusual Spending Observations (Median/MAD)
              </h3>
              <div className="mt-2 space-y-2">
                {visibleAnomalies.map((a) => (
                  <div
                    key={a.transactionId}
                    className="flex flex-wrap items-center justify-between gap-2 rounded-md border border-amber-200 bg-amber-50 px-3 py-2 text-xs text-amber-900"
                  >
                    <div>
                      <span className="font-semibold">
                        {a.categoryName} ({a.date}): {formatInr(a.amount)}
                      </span>{" "}
                      · Expected range: {formatInr(a.expectedMin)}–{formatInr(a.expectedMax)}
                      <p className="mt-0.5 text-[11px] text-amber-800">{a.reason}</p>
                    </div>
                    <button
                      type="button"
                      onClick={() => dismissAnomaly(a.transactionId)}
                      className="rounded border border-amber-300 bg-white px-2 py-0.5 text-[11px] font-medium text-amber-900 hover:bg-amber-100"
                    >
                      Dismiss
                    </button>
                  </div>
                ))}
              </div>
            </div>
          )}

          {insights.anomalyExplanations.length > 0 && (
            <div>
              <h3 className="text-xs font-semibold uppercase tracking-wide text-[#787774]">
                Explanations
              </h3>
              <ul className="mt-2 list-disc space-y-1 pl-5 text-sm text-[#55534E]">
                {insights.anomalyExplanations.map((exp, idx) => (
                  <li key={idx}>{exp}</li>
                ))}
              </ul>
            </div>
          )}
        </div>
      )}
    </div>
  );
}
