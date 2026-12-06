import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { ArrowLeft, CheckCircle2, ShieldAlert } from 'lucide-react';
import { CallStatusBadge, SeverityBadge } from '../components/StatusBadges';
import { TranscriptHighlighter } from '../components/TranscriptHighlighter';
import { ApiClientError, voxguardApi } from '../services/api';
import type { CallDetailResponse } from '../types/api';

export function CallDetailPage() {
  const { id } = useParams<{ id: string }>();
  const [call, setCall] = useState<CallDetailResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [focusedRuleId, setFocusedRuleId] = useState<string | null>(null);

  useEffect(() => {
    if (!id) {
      return;
    }
    let active = true;
    const loadCall = async () => {
      setLoading(true);
      setError(null);
      try {
        const res = await voxguardApi.getCallById(id);
        if (active) {
          setCall(res);
        }
      } catch (err) {
        if (active) {
          setError(err instanceof ApiClientError ? err.message : 'Failed to load call detail');
        }
      } finally {
        if (active) {
          setLoading(false);
        }
      }
    };
    void loadCall();
    return () => {
      active = false;
    };
  }, [id]);

  if (loading) {
    return <div className="h-64 animate-pulse rounded-xl border border-slate-800 bg-slate-900/60" />;
  }

  if (error || !call) {
    return (
      <div className="space-y-4">
        <Link to="/calls" className="inline-flex items-center gap-1.5 text-sm text-indigo-400 hover:text-indigo-300">
          <ArrowLeft className="h-4 w-4" />
          Back to Audited Calls
        </Link>
        <div className="rounded-xl border border-rose-500/40 bg-rose-500/10 p-6 text-rose-200">
          {error ?? 'Call not found'}
        </div>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div className="space-y-1">
          <Link to="/calls" className="inline-flex items-center gap-1.5 text-xs font-medium text-indigo-400 hover:text-indigo-300">
            <ArrowLeft className="h-3.5 w-3.5" />
            Back to Audited Calls
          </Link>
          <div className="flex flex-wrap items-center gap-3">
            <h1 className="font-mono text-2xl font-bold text-white">{call.callId}</h1>
            <CallStatusBadge status={call.status} />
            <SeverityBadge severity={call.highestSeverity} />
          </div>
        </div>

        <div className="rounded-xl border border-slate-800 bg-slate-900/80 px-4 py-2.5 text-right">
          <span className="block text-xs text-slate-400">Risk Score</span>
          <span className="font-mono text-2xl font-bold text-white">{call.riskScore}</span>
        </div>
      </div>

      <div className="grid gap-4 rounded-xl border border-slate-800 bg-slate-900/70 p-4 sm:grid-cols-2 lg:grid-cols-4">
        <MetaField label="Synthetic Customer ID" value={call.customerId} mono />
        <MetaField label="Call Timestamp" value={call.timestamp.replace('T', ' ')} />
        <MetaField label="Processed At" value={call.processedAt.replace('T', ' ')} />
        <MetaField label="Batch ID" value={call.batchId ?? 'Single API Ingestion'} mono />
      </div>

      <div className="grid gap-6 lg:grid-cols-12">
        <section className="rounded-xl border border-slate-800 bg-slate-900/70 p-5 lg:col-span-7">
          <div className="mb-3 flex items-center justify-between">
            <h2 className="text-sm font-semibold uppercase tracking-wider text-slate-300">
              Synthetic Transcript &amp; Evidence Highlights
            </h2>
            {focusedRuleId && (
              <button
                type="button"
                onClick={() => setFocusedRuleId(null)}
                className="text-xs text-indigo-400 hover:text-indigo-300"
              >
                Clear focus ({focusedRuleId})
              </button>
            )}
          </div>
          <div className="rounded-lg border border-slate-800 bg-slate-950 p-4">
            <TranscriptHighlighter
              transcriptText={call.transcriptText}
              violations={call.violations}
              focusedRuleId={focusedRuleId}
            />
          </div>
        </section>

        <section className="rounded-xl border border-slate-800 bg-slate-900/70 p-5 lg:col-span-5">
          <h2 className="mb-3 text-sm font-semibold uppercase tracking-wider text-slate-300">
            Detected Violations ({call.violations.length})
          </h2>

          {call.violations.length === 0 ? (
            <div className="flex items-center gap-3 rounded-lg border border-emerald-500/30 bg-emerald-500/10 p-4 text-sm text-emerald-200">
              <CheckCircle2 className="h-5 w-5 shrink-0 text-emerald-400" />
              <span>No safety or compliance violations detected for this call.</span>
            </div>
          ) : (
            <div className="space-y-3">
              {call.violations.map((v, idx) => (
                <button
                  key={v.id ?? `${v.ruleId}-${idx}`}
                  type="button"
                  onClick={() => setFocusedRuleId(v.ruleId === focusedRuleId ? null : v.ruleId)}
                  className={`w-full rounded-lg border p-3.5 text-left transition-colors ${
                    focusedRuleId === v.ruleId
                      ? 'border-indigo-500 bg-indigo-500/10'
                      : 'border-slate-800 bg-slate-950/70 hover:border-slate-700'
                  }`}
                >
                  <div className="flex items-start justify-between gap-2">
                    <div>
                      <div className="flex items-center gap-2">
                        <ShieldAlert className="h-4 w-4 text-rose-400" />
                        <span className="font-mono text-xs font-semibold text-indigo-300">{v.ruleId}</span>
                        {v.category && (
                          <span className="rounded bg-slate-800 px-1.5 py-0.5 text-[10px] text-slate-300">
                            {v.category}
                          </span>
                        )}
                      </div>
                      <p className="mt-1 font-semibold text-white">{v.ruleName}</p>
                    </div>
                    <SeverityBadge severity={v.severity} />
                  </div>

                  <p className="mt-2 text-xs text-slate-400">{v.description}</p>

                  <div className="mt-2.5 rounded border border-slate-800 bg-slate-900 px-2.5 py-1.5 font-mono text-xs text-amber-200">
                    Evidence: &ldquo;{v.evidenceSnippet}&rdquo;
                  </div>

                  <div className="mt-2 flex items-center justify-between text-[11px] text-slate-400">
                    <span>Offset [{v.matchStart}, {v.matchEnd}]</span>
                    <span>Risk +{v.riskContribution}</span>
                  </div>

                  {v.remediation && (
                    <p className="mt-2 border-t border-slate-800/80 pt-2 text-xs text-slate-300">
                      <strong className="text-slate-200">Remediation:</strong> {v.remediation}
                    </p>
                  )}
                </button>
              ))}
            </div>
          )}
        </section>
      </div>
    </div>
  );
}

function MetaField({ label, value, mono = false }: { label: string; value: string; mono?: boolean }) {
  return (
    <div>
      <span className="block text-xs text-slate-400">{label}</span>
      <span className={`mt-0.5 block text-sm font-medium text-slate-100 ${mono ? 'font-mono' : ''}`}>
        {value}
      </span>
    </div>
  );
}
