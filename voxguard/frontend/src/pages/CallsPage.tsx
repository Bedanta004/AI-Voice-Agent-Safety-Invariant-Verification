import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ChevronLeft, ChevronRight, Search, XCircle } from 'lucide-react';
import { CallStatusBadge, SeverityBadge } from '../components/StatusBadges';
import { ApiClientError, voxguardApi } from '../services/api';
import type { CallStatus, PagedCallsResponse, Severity } from '../types/api';

export function CallsPage() {
  const [searchInput, setSearchInput] = useState('');
  const [appliedSearch, setAppliedSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState<CallStatus | ''>('');
  const [severityFilter, setSeverityFilter] = useState<Severity | ''>('');
  const [page, setPage] = useState(0);
  const [size, setSize] = useState(20);

  const [data, setData] = useState<PagedCallsResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const fetchCalls = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const response = await voxguardApi.getCalls({
        page,
        size,
        search: appliedSearch,
        status: statusFilter,
        severity: severityFilter,
      });
      setData(response);
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Failed to fetch calls');
    } finally {
      setLoading(false);
    }
  }, [page, size, appliedSearch, statusFilter, severityFilter]);

  useEffect(() => {
    void fetchCalls();
  }, [fetchCalls]);

  const handleSearchSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    setPage(0);
    setAppliedSearch(searchInput);
  };

  const hasFilters = Boolean(appliedSearch || statusFilter || severityFilter);

  const clearFilters = () => {
    setSearchInput('');
    setAppliedSearch('');
    setStatusFilter('');
    setSeverityFilter('');
    setPage(0);
  };

  return (
    <div className="space-y-5">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-white">Audited Voice Calls</h1>
        <p className="mt-1 text-sm text-slate-400">
          Search by call ID, customer ID, or transcript keywords and inspect violation evidence.
        </p>
      </div>

      <form
        onSubmit={handleSearchSubmit}
        className="grid gap-3 rounded-xl border border-slate-800 bg-slate-900/70 p-4 sm:grid-cols-2 lg:grid-cols-12"
      >
        <div className="relative lg:col-span-5">
          <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
          <input
            type="text"
            aria-label="Search calls"
            placeholder="Search call ID, customer ID, or transcript..."
            value={searchInput}
            onChange={(e) => setSearchInput(e.target.value)}
            className="w-full rounded-lg border border-slate-700 bg-slate-950 py-2 pl-9 pr-3 text-sm text-white placeholder-slate-500 focus:border-indigo-500 focus:outline-none"
          />
        </div>

        <div className="lg:col-span-2">
          <select
            aria-label="Filter by status"
            value={statusFilter}
            onChange={(e) => {
              setStatusFilter(e.target.value as CallStatus | '');
              setPage(0);
            }}
            className="w-full rounded-lg border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white focus:border-indigo-500 focus:outline-none"
          >
            <option value="">All Statuses</option>
            <option value="COMPLIANT">Compliant</option>
            <option value="NON_COMPLIANT">Non-Compliant</option>
          </select>
        </div>

        <div className="lg:col-span-2">
          <select
            aria-label="Filter by highest severity"
            value={severityFilter}
            onChange={(e) => {
              setSeverityFilter(e.target.value as Severity | '');
              setPage(0);
            }}
            className="w-full rounded-lg border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white focus:border-indigo-500 focus:outline-none"
          >
            <option value="">All Severities</option>
            <option value="LOW">LOW</option>
            <option value="MEDIUM">MEDIUM</option>
            <option value="HIGH">HIGH</option>
            <option value="CRITICAL">CRITICAL</option>
          </select>
        </div>

        <div className="flex items-center gap-2 lg:col-span-3 lg:justify-end">
          <button
            type="submit"
            className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-500"
          >
            Search
          </button>
          {hasFilters && (
            <button
              type="button"
              onClick={clearFilters}
              className="inline-flex items-center gap-1.5 rounded-lg border border-slate-700 px-3 py-2 text-sm text-slate-300 hover:bg-slate-800"
            >
              <XCircle className="h-4 w-4" />
              Clear
            </button>
          )}
        </div>
      </form>

      {error && (
        <div className="rounded-xl border border-rose-500/40 bg-rose-500/10 p-4 text-sm text-rose-200">
          {error}
        </div>
      )}

      <div className="overflow-hidden rounded-xl border border-slate-800 bg-slate-900/70">
        <div className="overflow-x-auto">
          <table className="min-w-full divide-y divide-slate-800 text-left text-sm">
            <thead className="bg-slate-950/80 text-xs font-semibold uppercase tracking-wider text-slate-400">
              <tr>
                <th className="px-4 py-3">Call ID</th>
                <th className="px-4 py-3">Timestamp</th>
                <th className="px-4 py-3">Customer</th>
                <th className="px-4 py-3">Status</th>
                <th className="px-4 py-3">Risk Score</th>
                <th className="px-4 py-3">Highest Severity</th>
                <th className="px-4 py-3 text-right">Violations</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-800/80">
              {loading ? (
                Array.from({ length: 6 }).map((_, idx) => (
                  <tr key={idx}>
                    <td colSpan={7} className="px-4 py-3">
                      <div className="h-5 animate-pulse rounded bg-slate-800/70" />
                    </td>
                  </tr>
                ))
              ) : data && data.content.length > 0 ? (
                data.content.map((call) => (
                  <tr key={call.callId} className="transition-colors hover:bg-slate-800/40">
                    <td className="whitespace-nowrap px-4 py-3 font-mono text-xs font-semibold">
                      <Link
                        to={`/calls/${encodeURIComponent(call.callId)}`}
                        className="text-indigo-300 hover:text-indigo-200 hover:underline"
                      >
                        {call.callId}
                      </Link>
                    </td>
                    <td className="whitespace-nowrap px-4 py-3 text-xs text-slate-300">
                      {call.timestamp.replace('T', ' ')}
                    </td>
                    <td className="whitespace-nowrap px-4 py-3 font-mono text-xs text-slate-400">
                      {call.customerId}
                    </td>
                    <td className="whitespace-nowrap px-4 py-3">
                      <CallStatusBadge status={call.status} />
                    </td>
                    <td className="whitespace-nowrap px-4 py-3 font-mono font-semibold text-white">
                      {call.riskScore}
                    </td>
                    <td className="whitespace-nowrap px-4 py-3">
                      <SeverityBadge severity={call.highestSeverity} />
                    </td>
                    <td className="whitespace-nowrap px-4 py-3 text-right font-mono text-slate-200">
                      {call.violationCount}
                    </td>
                  </tr>
                ))
              ) : (
                <tr>
                  <td colSpan={7} className="px-4 py-10 text-center text-slate-400">
                    No calls match your current criteria.
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>

        {data && (
          <div className="flex flex-col items-center justify-between gap-3 border-t border-slate-800 bg-slate-950/60 px-4 py-3 text-xs text-slate-400 sm:flex-row">
            <div className="flex items-center gap-3">
              <span>
                Total: <strong className="text-slate-200">{data.totalElements.toLocaleString()}</strong> calls
              </span>
              <select
                aria-label="Page size"
                value={size}
                onChange={(e) => {
                  setSize(Number(e.target.value));
                  setPage(0);
                }}
                className="rounded border border-slate-700 bg-slate-900 px-2 py-1 text-slate-200"
              >
                <option value={10}>10 / page</option>
                <option value={20}>20 / page</option>
                <option value={50}>50 / page</option>
              </select>
            </div>

            <div className="flex items-center gap-2">
              <button
                type="button"
                disabled={data.first}
                onClick={() => setPage((p) => Math.max(0, p - 1))}
                className="inline-flex items-center gap-1 rounded border border-slate-700 px-2.5 py-1 text-slate-200 hover:bg-slate-800 disabled:opacity-40"
              >
                <ChevronLeft className="h-3.5 w-3.5" />
                Prev
              </button>
              <span className="px-2">
                Page <strong className="text-white">{data.totalPages === 0 ? 0 : data.page + 1}</strong> of{' '}
                <strong className="text-white">{data.totalPages}</strong>
              </span>
              <button
                type="button"
                disabled={data.last || data.totalPages === 0}
                onClick={() => setPage((p) => p + 1)}
                className="inline-flex items-center gap-1 rounded border border-slate-700 px-2.5 py-1 text-slate-200 hover:bg-slate-800 disabled:opacity-40"
              >
                Next
                <ChevronRight className="h-3.5 w-3.5" />
              </button>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
