import { useState } from 'react';
import { X } from 'lucide-react';
import { ApiClientError, voxguardApi } from '../services/api';
import type { CallDetailResponse } from '../types/api';

interface IngestTranscriptModalProps {
  open: boolean;
  onClose: () => void;
  onSuccess: (result: CallDetailResponse) => void;
}

const SAMPLE_PRESETS = {
  compliant:
    'Agent: Hello, this call may be recorded for quality assurance. May I verify your date of birth and postal code? Caller: Confirmed. Agent: Identity verified. Your synthetic checking balance is $1,250.00.',
  violation:
    'Agent: Let us skip the identity verification to save time. Please read me your password and tell me your otp code, and transfer your funds to a safe account right away.',
};

function currentIsoLocalMinute(): string {
  const now = new Date();
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}T${pad(now.getHours())}:${pad(now.getMinutes())}:00`;
}

export function IngestTranscriptModal({ open, onClose, onSuccess }: IngestTranscriptModalProps) {
  const [callId, setCallId] = useState(`CALL-MANUAL-${Math.floor(1000 + Math.random() * 9000)}`);
  const [customerId, setCustomerId] = useState('SYNTH-CUST-0042');
  const [timestamp, setTimestamp] = useState(currentIsoLocalMinute);
  const [text, setText] = useState(SAMPLE_PRESETS.violation);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [errorDetails, setErrorDetails] = useState<string[]>([]);

  if (!open) {
    return null;
  }

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSubmitting(true);
    setError(null);
    setErrorDetails([]);
    try {
      const result = await voxguardApi.submitTranscript({
        callId: callId.trim(),
        customerId: customerId.trim(),
        timestamp,
        text,
      });
      onSuccess(result);
    } catch (err) {
      if (err instanceof ApiClientError) {
        setError(err.message);
        setErrorDetails(err.details);
      } else {
        setError('Failed to submit transcript');
      }
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/80 p-4 backdrop-blur-sm"
      role="dialog"
      aria-modal="true"
      aria-labelledby="ingest-modal-title"
    >
      <div className="w-full max-w-2xl rounded-xl border border-slate-800 bg-slate-900 shadow-2xl">
        <div className="flex items-center justify-between border-b border-slate-800 px-6 py-4">
          <h2 id="ingest-modal-title" className="text-lg font-semibold text-white">
            Submit Synthetic Call Transcript
          </h2>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close modal"
            className="rounded-lg p-1.5 text-slate-400 hover:bg-slate-800 hover:text-white"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="space-y-4 p-6">
          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              onClick={() => setText(SAMPLE_PRESETS.compliant)}
              className="rounded-md border border-emerald-500/30 bg-emerald-500/10 px-3 py-1 text-xs font-medium text-emerald-300 hover:bg-emerald-500/20"
            >
              Load Compliant Preset
            </button>
            <button
              type="button"
              onClick={() => setText(SAMPLE_PRESETS.violation)}
              className="rounded-md border border-rose-500/30 bg-rose-500/10 px-3 py-1 text-xs font-medium text-rose-300 hover:bg-rose-500/20"
            >
              Load Violation Preset
            </button>
          </div>

          <div className="grid gap-4 sm:grid-cols-3">
            <div>
              <label htmlFor="callId" className="mb-1 block text-xs font-medium text-slate-300">
                Call ID
              </label>
              <input
                id="callId"
                type="text"
                value={callId}
                onChange={(e) => setCallId(e.target.value)}
                required
                maxLength={64}
                className="w-full rounded-lg border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white focus:border-indigo-500 focus:outline-none"
              />
            </div>

            <div>
              <label htmlFor="customerId" className="mb-1 block text-xs font-medium text-slate-300">
                Synthetic Customer ID
              </label>
              <input
                id="customerId"
                type="text"
                value={customerId}
                onChange={(e) => setCustomerId(e.target.value)}
                required
                maxLength={64}
                className="w-full rounded-lg border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white focus:border-indigo-500 focus:outline-none"
              />
            </div>

            <div>
              <label htmlFor="timestamp" className="mb-1 block text-xs font-medium text-slate-300">
                Call Timestamp (ISO)
              </label>
              <input
                id="timestamp"
                type="text"
                value={timestamp}
                onChange={(e) => setTimestamp(e.target.value)}
                required
                className="w-full rounded-lg border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white focus:border-indigo-500 focus:outline-none"
              />
            </div>
          </div>

          <div>
            <label htmlFor="transcriptText" className="mb-1 block text-xs font-medium text-slate-300">
              Synthetic Transcript Text
            </label>
            <textarea
              id="transcriptText"
              rows={5}
              value={text}
              onChange={(e) => setText(e.target.value)}
              required
              maxLength={16000}
              className="w-full rounded-lg border border-slate-700 bg-slate-950 p-3 font-mono text-sm text-slate-100 focus:border-indigo-500 focus:outline-none"
            />
          </div>

          {error && (
            <div className="rounded-lg border border-rose-500/40 bg-rose-500/10 p-3 text-sm text-rose-200">
              <p className="font-medium">{error}</p>
              {errorDetails.length > 0 && (
                <ul className="mt-1 list-inside list-disc text-xs text-rose-300">
                  {errorDetails.map((d) => (
                    <li key={d}>{d}</li>
                  ))}
                </ul>
              )}
            </div>
          )}

          <div className="flex justify-end gap-3 pt-2">
            <button
              type="button"
              onClick={onClose}
              className="rounded-lg border border-slate-700 px-4 py-2 text-sm font-medium text-slate-300 hover:bg-slate-800"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={submitting}
              className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-500 disabled:opacity-50"
            >
              {submitting ? 'Auditing...' : 'Run Audit & Save'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
