import type { ReactNode } from 'react';
import type { Severity, ViolationResponse } from '../types/api';

interface HighlightSpan {
  start: number;
  end: number;
  severity: Severity;
  ruleIds: string[];
  focused: boolean;
}

const MARK_STYLES: Record<Severity, string> = {
  LOW: 'bg-sky-500/25 text-sky-100 ring-1 ring-sky-400/50',
  MEDIUM: 'bg-amber-500/25 text-amber-100 ring-1 ring-amber-400/50',
  HIGH: 'bg-orange-500/30 text-orange-100 ring-1 ring-orange-400/60',
  CRITICAL: 'bg-rose-500/35 text-rose-100 ring-1 ring-rose-400/70',
};

const SEVERITY_RANK: Record<Severity, number> = {
  LOW: 1,
  MEDIUM: 2,
  HIGH: 3,
  CRITICAL: 4,
};

function mergeSpans(
  violations: ViolationResponse[],
  textLength: number,
  focusedRuleId: string | null
): HighlightSpan[] {
  const valid = violations
    .filter((v) => v.matchStart >= 0 && v.matchEnd > v.matchStart && v.matchEnd <= textLength)
    .sort((a, b) => a.matchStart - b.matchStart || a.matchEnd - b.matchEnd);

  const merged: HighlightSpan[] = [];
  for (const v of valid) {
    const isFocused = focusedRuleId !== null && v.ruleId === focusedRuleId;
    const last = merged[merged.length - 1];
    if (last && v.matchStart < last.end) {
      last.end = Math.max(last.end, v.matchEnd);
      if (SEVERITY_RANK[v.severity] > SEVERITY_RANK[last.severity]) {
        last.severity = v.severity;
      }
      if (!last.ruleIds.includes(v.ruleId)) {
        last.ruleIds.push(v.ruleId);
      }
      last.focused = last.focused || isFocused;
    } else {
      merged.push({
        start: v.matchStart,
        end: v.matchEnd,
        severity: v.severity,
        ruleIds: [v.ruleId],
        focused: isFocused,
      });
    }
  }
  return merged;
}

interface TranscriptHighlighterProps {
  transcriptText: string;
  violations: ViolationResponse[];
  focusedRuleId?: string | null;
}

/**
 * Safely renders transcript text using React text nodes and <mark> spans derived
 * from exact match indices. Never injects raw HTML or corrupts repeated text.
 */
export function TranscriptHighlighter({
  transcriptText,
  violations,
  focusedRuleId = null,
}: TranscriptHighlighterProps) {
  if (!transcriptText) {
    return <p className="text-sm text-slate-400">No transcript text available.</p>;
  }

  const spans = mergeSpans(violations, transcriptText.length, focusedRuleId);
  if (spans.length === 0) {
    return (
      <p className="whitespace-pre-wrap break-words font-mono text-sm leading-relaxed text-slate-200">
        {transcriptText}
      </p>
    );
  }

  const nodes: ReactNode[] = [];
  let cursor = 0;

  spans.forEach((span, idx) => {
    if (span.start > cursor) {
      nodes.push(transcriptText.slice(cursor, span.start));
    }
    const fragment = transcriptText.slice(span.start, span.end);
    nodes.push(
      <mark
        key={`${span.start}-${span.end}-${idx}`}
        title={`Matched policy: ${span.ruleIds.join(', ')}`}
        className={`rounded px-1 py-0.5 transition-all ${MARK_STYLES[span.severity]} ${
          span.focused ? 'ring-2 ring-white shadow-sm' : ''
        }`}
      >
        {fragment}
      </mark>
    );
    cursor = span.end;
  });

  if (cursor < transcriptText.length) {
    nodes.push(transcriptText.slice(cursor));
  }

  return (
    <p className="whitespace-pre-wrap break-words font-mono text-sm leading-relaxed text-slate-200">
      {nodes}
    </p>
  );
}
