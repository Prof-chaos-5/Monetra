"use client";

import { useState } from "react";
import { api } from "@/lib/api";
import { formatInr } from "@/lib/simulator";
import type { InsightsResponse } from "@/types/api";

export function InsightsPanel() {
  const [consent, setConsent] = useState(false);
  const [insights, setInsights] = useState<InsightsResponse | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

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

  return (
    <div className="rounded-lg border border-[#E9E9E7] bg-white p-5">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div>
          <h2 className="text-sm font-semibold text-[#37352F]">
            AI Financial Insights & Anomalies
          </h2>
          <p className="mt-0.5 text-xs text-[#787774]">
            Anomalies (&gt;2x category monthly average) are detected deterministically in Java; AI
            explains flagged items when consented.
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

          {insights.anomalies.length > 0 && (
            <div>
              <h3 className="text-xs font-semibold uppercase tracking-wide text-[#787774]">
                Flagged Anomalies (&gt; 2x Monthly Category Average)
              </h3>
              <div className="mt-2 flex flex-wrap gap-2">
                {insights.anomalies.map((a) => (
                  <span
                    key={a.transactionId}
                    className="rounded-md border border-amber-200 bg-amber-50 px-2.5 py-1 text-xs text-amber-900"
                  >
                    {a.categoryName} ({a.date}): {formatInr(a.amount)} vs avg{" "}
                    {formatInr(a.categoryMonthlyAverage)} ({a.ratioToAverage}x)
                  </span>
                ))}
              </div>
            </div>
          )}

          {insights.anomalyExplanations.length > 0 && (
            <div>
              <h3 className="text-xs font-semibold uppercase tracking-wide text-[#787774]">
                Anomaly Explanations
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
