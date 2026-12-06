import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  AlertTriangle,
  CheckCircle2,
  FilePlus2,
  PhoneCall,
  RefreshCw,
  ShieldAlert,
  Sparkles,
} from 'lucide-react';
import {
  Bar,
  BarChart,
  Cell,
  Pie,
  PieChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import { IngestTranscriptModal } from '../components/IngestTranscriptModal';
import { CallStatusBadge, SeverityBadge } from '../components/StatusBadges';
import { ApiClientError, voxguardApi } from '../services/api';
import type {
  BatchProcessResponse,
  CallSummaryResponse,
  Severity,
  StatsResponse,
} from '../types/api';

const SEVERITY_ORDER: Severity[] = ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'];
const SEVERITY_COLORS: Record<Severity, string> = {
  LOW: '#38bdf8',
  MEDIUM: '#fbbf24',
  HIGH: '#fb923c',
  CRITICAL: '#f43f5e',
};

export function DashboardPage() {
  const [stats, setStats] = useState<StatsResponse | null>(null);
  const [recentCalls, setRecentCalls] = useState<CallSummaryResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [demoLoading, setDemoLoading] = useState(false);
  const [actionBanner, setActionBanner] = useState<string | null>(null);
  const [modalOpen, setModalOpen] = useState(false);

  const loadDashboard = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [statsData, callsData] = await Promise.all([
        voxguardApi.getStats(),
        voxguardApi.getCalls({ page: 0, size: 6 }),
      ]);
      setStats(statsData);
      setRecentCalls(callsData.content);
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Failed to load dashboard metrics');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadDashboard();
  }, [loadDashboard]);

  const handleGenerateDemo = async () => {
    setDemoLoading(true);
    setActionBanner(null);
    setError(null);
    try {
      const res: BatchProcessResponse = await voxguardApi.generateDemoCalls(100);
      setActionBanner(
        `Generated ${res.acceptedCount} synthetic calls in ${res.durationMs} ms ` +
          `(${res.compliantCount} compliant, ${res.nonCompliantCount} non-compliant).`
      );
      await loadDashboard();
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Failed to generate synthetic calls');
    } finally {
      setDemoLoading(false);
    }
  };

  const compliancePieData = stats
    ? [
        { name: 'Compliant', value: stats.compliantCalls, color: '#10b981' },
        { name: 'Non-Compliant', value: stats.nonCompliantCalls, color: '#f43f5e' },
      ]
    : [];

  const severityBarData = stats
    ? SEVERITY_ORDER.map((sev) => ({
        severity: sev,
        count: stats.violationsBySeverity[sev] ?? 0,
        color: SEVERITY_COLORS[sev],
      }))
    : [];

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-white">Safety &amp; Compliance Overview</h1>
          <p className="mt-1 text-sm text-slate-400">
            Real-time audit telemetry computed over unique synthetic voice calls stored in embedded H2.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2.5">
          <button
            type="button"
            onClick={() => setModalOpen(true)}
            className="inline-flex items-center gap-2 rounded-lg border border-slate-700 bg-slate-900 px-3.5 py-2 text-sm font-medium text-slate-200 hover:bg-slate-800"
          >
            <FilePlus2 className="h-4 w-4 text-indigo-400" />
            Submit Transcript
          </button>

          <button
            type="button"
            onClick={() => void handleGenerateDemo()}
            disabled={demoLoading}
            className="inline-flex items-center gap-2 rounded-lg bg-indigo-600 px-3.5 py-2 text-sm font-semibold text-white hover:bg-indigo-500 disabled:opacity-50"
          >
            <Sparkles className="h-4 w-4" />
            {demoLoading ? 'Generating 100 Calls...' : 'Generate 100 Synthetic Calls'}
          </button>

          <button
            type="button"
            onClick={() => void loadDashboard()}
            disabled={loading}
            aria-label="Refresh dashboard"
            className="inline-flex items-center gap-1.5 rounded-lg border border-slate-800 bg-slate-900 px-3 py-2 text-sm text-slate-300 hover:bg-slate-800 disabled:opacity-50"
          >
            <RefreshCw className={`h-4 w-4 ${loading ? 'animate-spin' : ''}`} />
          </button>
        </div>
      </div>

      {actionBanner && (
        <div className="rounded-xl border border-emerald-500/30 bg-emerald-500/10 px-4 py-3 text-sm text-emerald-200">
          {actionBanner}
        </div>
      )}

      {error && (
        <div className="rounded-xl border border-rose-500/40 bg-rose-500/10 p-4 text-sm text-rose-200">
          <p className="font-semibold">Backend Error</p>
          <p className="mt-1 text-rose-300">{error}</p>
        </div>
      )}

      {loading && !stats ? (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-5">
          {Array.from({ length: 5 }).map((_, i) => (
            <div key={i} className="h-28 animate-pulse rounded-xl border border-slate-800 bg-slate-900/60" />
          ))}
        </div>
      ) : stats ? (
        <>
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-5">
            <KpiCard
              title="Total Unique Calls"
              value={stats.totalUniqueCalls.toLocaleString()}
              subtitle="Deduplicated by callId"
              icon={<PhoneCall className="h-4 w-4 text-indigo-400" />}
            />
            <KpiCard
              title="Compliance Rate"
              value={stats.hasData ? `${stats.complianceRate.toFixed(2)}%` : 'No data'}
              subtitle="100 × compliant / unique calls"
              icon={<CheckCircle2 className="h-4 w-4 text-emerald-400" />}
              accent={stats.hasData && stats.complianceRate >= 80 ? 'emerald' : stats.hasData ? 'amber' : 'slate'}
            />
            <KpiCard
              title="Compliant Calls"
              value={stats.compliantCalls.toLocaleString()}
              subtitle="Zero detected violations"
              icon={<CheckCircle2 className="h-4 w-4 text-emerald-400" />}
            />
            <KpiCard
              title="Non-Compliant Calls"
              value={stats.nonCompliantCalls.toLocaleString()}
              subtitle=">= 1 violation detected"
              icon={<ShieldAlert className="h-4 w-4 text-rose-400" />}
            />
            <KpiCard
              title="Total Violations"
              value={stats.totalViolations.toLocaleString()}
              subtitle={`Avg risk score: ${stats.averageRiskScore.toFixed(2)}`}
              icon={<AlertTriangle className="h-4 w-4 text-amber-400" />}
            />
          </div>

          {!stats.hasData ? (
            <div className="rounded-xl border border-dashed border-slate-700 bg-slate-900/40 p-10 text-center">
              <p className="text-base font-semibold text-white">No audited voice transcripts yet</p>
              <p className="mx-auto mt-2 max-w-md text-sm text-slate-400">
                Submit a synthetic transcript or generate 100 synthetic calls to populate compliance rates,
                severity charts, and audit logs.
              </p>
            </div>
          ) : (
            <div className="grid gap-6 lg:grid-cols-2">
              <section className="rounded-xl border border-slate-800 bg-slate-900/70 p-5">
                <h2 className="text-sm font-semibold uppercase tracking-wider text-slate-300">
                  Unique Call Compliance Split
                </h2>
                <div className="mt-4 grid items-center gap-4 sm:grid-cols-2">
                  <div className="h-56">
                    <ResponsiveContainer width="100%" height="100%">
                      <PieChart>
                        <Pie
                          data={compliancePieData}
                          dataKey="value"
                          nameKey="name"
                          cx="50%"
                          cy="50%"
                          innerRadius={52}
                          outerRadius={80}
                          paddingAngle={3}
                        >
                          {compliancePieData.map((entry) => (
                            <Cell key={entry.name} fill={entry.color} />
                          ))}
                        </Pie>
                        <Tooltip
                          contentStyle={{
                            backgroundColor: '#0f172a',
                            borderColor: '#334155',
                            borderRadius: '0.5rem',
                            color: '#f8fafc',
                          }}
                        />
                      </PieChart>
                    </ResponsiveContainer>
                  </div>
                  <div className="space-y-3">
                    {compliancePieData.map((item) => (
                      <div
                        key={item.name}
                        className="flex items-center justify-between rounded-lg border border-slate-800 bg-slate-950/60 px-3.5 py-2.5"
                      >
                        <div className="flex items-center gap-2.5">
                          <span
                            className="h-3 w-3 rounded-full"
                            style={{ backgroundColor: item.color }}
                          />
                          <span className="text-sm text-slate-200">{item.name}</span>
                        </div>
                        <span className="font-mono text-sm font-semibold text-white">
                          {item.value.toLocaleString()}
                        </span>
                      </div>
                    ))}
                  </div>
                </div>
              </section>

              <section className="rounded-xl border border-slate-800 bg-slate-900/70 p-5">
                <h2 className="text-sm font-semibold uppercase tracking-wider text-slate-300">
                  Violations by Severity
                </h2>
                <div className="mt-4 h-56">
                  <ResponsiveContainer width="100%" height="100%">
                    <BarChart data={severityBarData}>
                      <XAxis dataKey="severity" stroke="#94a3b8" fontSize={12} />
                      <YAxis stroke="#94a3b8" fontSize={12} allowDecimals={false} />
                      <Tooltip
                        contentStyle={{
                          backgroundColor: '#0f172a',
                          borderColor: '#334155',
                          borderRadius: '0.5rem',
                          color: '#f8fafc',
                        }}
                      />
                      <Bar dataKey="count" radius={[6, 6, 0, 0]}>
                        {severityBarData.map((entry) => (
                          <Cell key={entry.severity} fill={entry.color} />
                        ))}
                      </Bar>
                    </BarChart>
                  </ResponsiveContainer>
                </div>
              </section>
            </div>
          )}

          {stats.hasData && (
            <div className="grid gap-6 lg:grid-cols-2">
              <section className="rounded-xl border border-slate-800 bg-slate-900/70 p-5">
                <div className="flex items-center justify-between">
                  <h2 className="text-sm font-semibold uppercase tracking-wider text-slate-300">
                    Top Triggered Rules
                  </h2>
                  <Link to="/policies" className="text-xs font-medium text-indigo-400 hover:text-indigo-300">
                    View all policies →
                  </Link>
                </div>
                {stats.topViolatedRules.length === 0 ? (
                  <p className="mt-4 text-sm text-slate-400">No policy violations recorded yet.</p>
                ) : (
                  <div className="mt-4 divide-y divide-slate-800">
                    {stats.topViolatedRules.slice(0, 6).map((rule) => (
                      <div key={rule.ruleId} className="flex items-center justify-between py-2.5 text-sm">
                        <div className="min-w-0 pr-3">
                          <span className="font-mono text-xs text-slate-400">{rule.ruleId}</span>
                          <p className="truncate font-medium text-slate-200">{rule.ruleName}</p>
                        </div>
                        <div className="flex items-center gap-3">
                          <SeverityBadge severity={rule.severity} />
                          <span className="w-16 text-right font-mono font-semibold text-white">
                            {rule.count.toLocaleString()}
                          </span>
                        </div>
                      </div>
                    ))}
                  </div>
                )}
              </section>

              <section className="rounded-xl border border-slate-800 bg-slate-900/70 p-5">
                <div className="flex items-center justify-between">
                  <h2 className="text-sm font-semibold uppercase tracking-wider text-slate-300">
                    Recent Audited Calls
                  </h2>
                  <Link to="/calls" className="text-xs font-medium text-indigo-400 hover:text-indigo-300">
                    Browse all calls →
                  </Link>
                </div>
                <div className="mt-4 divide-y divide-slate-800">
                  {recentCalls.map((call) => (
                    <Link
                      key={call.callId}
                      to={`/calls/${encodeURIComponent(call.callId)}`}
                      className="flex items-center justify-between py-2.5 text-sm transition-colors hover:bg-slate-800/40"
                    >
                      <div className="min-w-0">
                        <p className="font-mono text-xs font-semibold text-indigo-300">{call.callId}</p>
                        <p className="text-xs text-slate-400">
                          {call.customerId} · {call.violationCount} violation(s)
                        </p>
                      </div>
                      <div className="flex items-center gap-2.5">
                        <SeverityBadge severity={call.highestSeverity} />
                        <CallStatusBadge status={call.status} />
                      </div>
                    </Link>
                  ))}
                </div>
              </section>
            </div>
          )}
        </>
      ) : null}

      <IngestTranscriptModal
        open={modalOpen}
        onClose={() => setModalOpen(false)}
        onSuccess={(created) => {
          setModalOpen(false);
          setActionBanner(
            created.duplicate
              ? `Call ${created.callId} already existed (idempotent replay). Status: ${created.status}.`
              : `Call ${created.callId} audited: ${created.status} (${created.violationCount} violation(s), risk score ${created.riskScore}).`
          );
          void loadDashboard();
        }}
      />
    </div>
  );
}

function KpiCard({
  title,
  value,
  subtitle,
  icon,
  accent = 'slate',
}: {
  title: string;
  value: string;
  subtitle: string;
  icon: React.ReactNode;
  accent?: 'emerald' | 'amber' | 'slate';
}) {
  const valueColor =
    accent === 'emerald'
      ? 'text-emerald-300'
      : accent === 'amber'
        ? 'text-amber-300'
        : 'text-white';
  return (
    <div className="rounded-xl border border-slate-800 bg-slate-900/70 p-4">
      <div className="flex items-center justify-between">
        <span className="text-xs font-medium text-slate-400">{title}</span>
        {icon}
      </div>
      <p className={`mt-2 text-2xl font-bold tracking-tight ${valueColor}`}>{value}</p>
      <p className="mt-1 text-xs text-slate-500">{subtitle}</p>
    </div>
  );
}
