import { useEffect, useState } from 'react';
import { Info } from 'lucide-react';
import { SeverityBadge } from '../components/StatusBadges';
import { ApiClientError, voxguardApi } from '../services/api';
import type { PoliciesResponse } from '../types/api';

export function PoliciesPage() {
  const [data, setData] = useState<PoliciesResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    const loadPolicies = async () => {
      setLoading(true);
      setError(null);
      try {
        const res = await voxguardApi.getPolicies();
        if (active) {
          setData(res);
        }
      } catch (err) {
        if (active) {
          setError(err instanceof ApiClientError ? err.message : 'Failed to load policy rules');
        }
      } finally {
        if (active) {
          setLoading(false);
        }
      }
    };
    void loadPolicies();
    return () => {
      active = false;
    };
  }, []);

  return (
    <div className="space-y-5">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-white">Configured Policy Rules</h1>
        <p className="mt-1 text-sm text-slate-400">
          Deterministic pattern-based safety and compliance rules loaded from backend configuration.
        </p>
      </div>

      <div className="flex items-start gap-3 rounded-xl border border-indigo-500/30 bg-indigo-500/10 p-4 text-sm text-indigo-200">
        <Info className="mt-0.5 h-4 w-4 shrink-0 text-indigo-300" />
        <p>
          Policy rules are read-only in the web UI and configured via{' '}
          <code className="rounded bg-slate-900 px-1.5 py-0.5 font-mono text-xs">
            src/main/resources/policies.json
          </code>
          . Rules use validated, bounded regex patterns rather than external LLM inference.
        </p>
      </div>

      {error && (
        <div className="rounded-xl border border-rose-500/40 bg-rose-500/10 p-4 text-sm text-rose-200">
          {error}
        </div>
      )}

      {loading ? (
        <div className="h-64 animate-pulse rounded-xl border border-slate-800 bg-slate-900/60" />
      ) : data ? (
        <>
          <div className="flex flex-wrap gap-4 text-sm">
            <span className="rounded-lg border border-slate-800 bg-slate-900 px-3 py-1.5 text-slate-300">
              Configured: <strong className="text-white">{data.totalConfigured}</strong>
            </span>
            <span className="rounded-lg border border-emerald-500/30 bg-emerald-500/10 px-3 py-1.5 text-emerald-200">
              Active: <strong>{data.activeRules}</strong>
            </span>
            {data.invalidRules > 0 && (
              <span className="rounded-lg border border-rose-500/30 bg-rose-500/10 px-3 py-1.5 text-rose-200">
                Invalid: <strong>{data.invalidRules}</strong>
              </span>
            )}
          </div>

          <div className="grid gap-4 md:grid-cols-2">
            {data.rules.map((rule) => (
              <article
                key={rule.ruleId}
                className="flex flex-col justify-between rounded-xl border border-slate-800 bg-slate-900/70 p-5"
              >
                <div>
                  <div className="flex items-start justify-between gap-3">
                    <div>
                      <div className="flex flex-wrap items-center gap-2">
                        <span className="font-mono text-xs font-semibold text-indigo-300">{rule.ruleId}</span>
                        {rule.category && (
                          <span className="rounded bg-slate-800 px-2 py-0.5 text-xs text-slate-300">
                            {rule.category}
                          </span>
                        )}
                        <span
                          className={`rounded px-2 py-0.5 text-xs font-medium ${
                            rule.enabled
                              ? 'bg-emerald-500/10 text-emerald-300'
                              : 'bg-slate-800 text-slate-400'
                          }`}
                        >
                          {rule.enabled ? 'Enabled' : 'Disabled'}
                        </span>
                      </div>
                      <h2 className="mt-1.5 text-base font-semibold text-white">{rule.name}</h2>
                    </div>
                    <SeverityBadge severity={rule.severity} />
                  </div>

                  <p className="mt-2 text-sm text-slate-300">{rule.description}</p>

                  {rule.pattern && (
                    <div className="mt-3">
                      <span className="text-[11px] font-medium uppercase tracking-wider text-slate-500">
                        Regex Pattern
                      </span>
                      <pre className="mt-1 overflow-x-auto rounded-lg border border-slate-800 bg-slate-950 p-2.5 font-mono text-xs text-slate-300">
                        {rule.pattern}
                      </pre>
                    </div>
                  )}

                  {rule.validationError && (
                    <p className="mt-2 text-xs text-rose-300">Config error: {rule.validationError}</p>
                  )}
                </div>

                {rule.remediation && (
                  <p className="mt-4 border-t border-slate-800 pt-3 text-xs text-slate-400">
                    <strong className="text-slate-200">Remediation:</strong> {rule.remediation}
                  </p>
                )}
              </article>
            ))}
          </div>
        </>
      ) : null}
    </div>
  );
}
