"use client";

import { useState } from "react";
import { api, storeAuth } from "@/lib/api";

interface AuthFormProps {
  onSuccess: (email: string) => void;
}

export function AuthForm({ onSuccess }: AuthFormProps) {
  const [mode, setMode] = useState<"login" | "register">("login");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    setLoading(true);
    try {
      const res =
        mode === "login"
          ? await api.login(email, password)
          : await api.register(email, password);
      storeAuth(res);
      onSuccess(res.email);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Authentication failed");
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="mx-auto mt-16 max-w-sm rounded-lg border border-[#E9E9E7] bg-white p-7">
      <div className="flex items-center gap-3">
        <img
          src="/logo.png"
          alt="Monetra logo"
          className="h-9 w-9 rounded-lg bg-black object-contain p-1"
        />
        <div>
          <h1 className="text-xl font-semibold text-[#37352F]">Monetra</h1>
          <p className="text-xs text-[#787774]">See your money differently.</p>
        </div>
      </div>

      <p className="mt-5 text-sm text-[#55534E]">
        {mode === "login" ? "Sign in to your workspace" : "Create your Monetra workspace"}
      </p>

      <form onSubmit={handleSubmit} className="mt-4 space-y-3.5">
        <div>
          <label className="block text-xs font-medium text-[#55534E]">Email</label>
          <input
            type="email"
            required
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            className="mt-1 w-full rounded-md border border-[#E9E9E7] bg-[#F7F7F5] px-3 py-2 text-sm text-[#37352F] focus:border-[#28805B] focus:bg-white focus:outline-none"
            placeholder="demo@finsight.dev"
          />
        </div>

        <div>
          <label className="block text-xs font-medium text-[#55534E]">Password</label>
          <input
            type="password"
            required
            minLength={8}
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            className="mt-1 w-full rounded-md border border-[#E9E9E7] bg-[#F7F7F5] px-3 py-2 text-sm text-[#37352F] focus:border-[#28805B] focus:bg-white focus:outline-none"
            placeholder="Minimum 8 characters"
          />
        </div>

        {error && (
          <div className="rounded-md border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-700">
            {error}
          </div>
        )}

        <button
          type="submit"
          disabled={loading}
          className="w-full rounded-md bg-[#2F2E2A] px-4 py-2 text-sm font-medium text-white hover:bg-[#1F1E1B] disabled:opacity-50"
        >
          {loading ? "Please wait..." : mode === "login" ? "Continue" : "Create account"}
        </button>
      </form>

      <div className="mt-5 border-t border-[#E9E9E7] pt-4 text-center text-xs text-[#787774]">
        {mode === "login" ? (
          <button
            type="button"
            onClick={() => {
              setMode("register");
              setError(null);
            }}
            className="font-medium text-[#37352F] hover:underline"
          >
            Need an account? Register
          </button>
        ) : (
          <button
            type="button"
            onClick={() => {
              setMode("login");
              setError(null);
            }}
            className="font-medium text-[#37352F] hover:underline"
          >
            Already have an account? Sign in
          </button>
        )}
      </div>
    </div>
  );
}
