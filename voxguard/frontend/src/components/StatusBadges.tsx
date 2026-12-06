import type { CallStatus, Severity } from '../types/api';

export function CallStatusBadge({ status }: { status: CallStatus }) {
  if (status === 'COMPLIANT') {
    return (
      <span className="inline-flex items-center gap-1.5 rounded-full border border-emerald-500/30 bg-emerald-500/10 px-2.5 py-0.5 text-xs font-medium text-emerald-300">
        <span className="h-1.5 w-1.5 rounded-full bg-emerald-400" />
        Compliant
      </span>
    );
  }
  return (
    <span className="inline-flex items-center gap-1.5 rounded-full border border-rose-500/30 bg-rose-500/10 px-2.5 py-0.5 text-xs font-medium text-rose-300">
      <span className="h-1.5 w-1.5 rounded-full bg-rose-400" />
      Non-Compliant
    </span>
  );
}

const SEVERITY_STYLES: Record<Severity, string> = {
  LOW: 'border-sky-500/30 bg-sky-500/10 text-sky-300',
  MEDIUM: 'border-amber-500/30 bg-amber-500/10 text-amber-300',
  HIGH: 'border-orange-500/30 bg-orange-500/10 text-orange-300',
  CRITICAL: 'border-rose-500/40 bg-rose-500/20 text-rose-200',
};

export function SeverityBadge({ severity }: { severity: Severity | null }) {
  if (!severity) {
    return (
      <span className="inline-flex items-center rounded-md border border-slate-700 bg-slate-800/70 px-2 py-0.5 text-xs font-medium text-slate-400">
        NONE
      </span>
    );
  }
  return (
    <span
      className={`inline-flex items-center rounded-md border px-2 py-0.5 text-xs font-semibold tracking-wide ${SEVERITY_STYLES[severity]}`}
    >
      {severity}
    </span>
  );
}
