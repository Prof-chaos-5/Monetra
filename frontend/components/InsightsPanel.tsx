"use client";

import { useState } from "react";
import { api } from "@/lib/api";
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
    <div className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h2 className="text-base font-semibold text-slate-900">AI Financial Insights & Anomalies</h2>
        {insights && (
          <span className="rounded bg-slate-100 px-2 py-0.5 text-xs font-medium text-slate-700">
            Source: {insights.source}
          </span>
        )}
      </div>

      <form onSubmit={handleGenerate} className="mt-4 flex flex-wrap items-center justify-between gap-3">
        <label className="flex items-center gap-2 text-sm text-slate-700">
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
          className="rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-800 disabled:opacity-50"
        >
          {loading ? "Analyzing..." : "Generate Insights"}
        </button>
      </form>

      {error && (
        <div className="mt-3 rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">
          {error}
        </div>
      )}

      {insights && (
        <div className="mt-5 space-y-4">
          <p className="text-sm text-slate-800">{insights.summary}</p>

          {insights.recommendations.length > 0 && (
            <div>
              <h3 className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                Recommendations
              </h3>
              <ul className="mt-2 list-disc space-y-1 pl-5 text-sm text-slate-700">
                {insights.recommendations.map((rec, idx) => (
                  <li key={idx}>{rec}</li>
                ))}
              </ul>
            </div>
          )}

          {insights.anomalies.length > 0 && (
            <div>
              <h3 className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                Flagged Anomalies (&gt; 2x Monthly Category Average)
              </h3>
              <div className="mt-2 flex flex-wrap gap-2">
                {insights.anomalies.map((a) => (
                  <span
                    key={a.transactionId}
                    className="rounded-md border border-amber-200 bg-amber-50 px-2.5 py-1 text-xs text-amber-900"
                  >
                    {a.categoryName} ({a.date}): ${a.amount.toFixed(2)} vs avg $
                    {a.categoryMonthlyAverage.toFixed(2)} ({a.ratioToAverage}x)
                  </span>
                ))}
              </div>
            </div>
          )}

          {insights.anomalyExplanations.length > 0 && (
            <div>
              <h3 className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                Anomaly Explanations
              </h3>
              <ul className="mt-2 list-disc space-y-1 pl-5 text-sm text-slate-700">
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
