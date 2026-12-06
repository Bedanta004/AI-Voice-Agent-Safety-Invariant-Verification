import type {
  ApiErrorResponse,
  BatchProcessResponse,
  CallDetailResponse,
  CallStatus,
  HealthResponse,
  PagedCallsResponse,
  PoliciesResponse,
  Severity,
  StatsResponse,
  TranscriptSubmissionRequest,
} from '../types/api';

export class ApiClientError extends Error {
  status: number;
  details: string[];

  constructor(message: string, status: number, details: string[] = []) {
    super(message);
    this.name = 'ApiClientError';
    this.status = status;
    this.details = details;
  }
}

async function requestJson<T>(url: string, init?: RequestInit): Promise<T> {
  let response: Response;
  try {
    response = await fetch(url, {
      headers: {
        'Content-Type': 'application/json',
        ...(init?.headers ?? {}),
      },
      ...init,
    });
  } catch {
    throw new ApiClientError(
      'Unable to reach the VoxGuard backend server. Verify the backend is running on port 8080.',
      0
    );
  }

  if (!response.ok) {
    let errorMessage = `Request failed with status ${response.status}`;
    let details: string[] = [];
    try {
      const errBody = (await response.json()) as ApiErrorResponse;
      if (errBody.message) {
        errorMessage = errBody.message;
      }
      if (Array.isArray(errBody.details)) {
        details = errBody.details;
      }
    } catch {
      // Non-JSON error fallback
    }
    throw new ApiClientError(errorMessage, response.status, details);
  }

  return (await response.json()) as T;
}

export interface FetchCallsParams {
  page: number;
  size: number;
  search?: string;
  status?: CallStatus | '';
  severity?: Severity | '';
}

export const voxguardApi = {
  getHealth(): Promise<HealthResponse> {
    return requestJson<HealthResponse>('/api/health');
  },

  getStats(): Promise<StatsResponse> {
    return requestJson<StatsResponse>('/api/stats');
  },

  getCalls(params: FetchCallsParams): Promise<PagedCallsResponse> {
    const query = new URLSearchParams();
    query.set('page', String(params.page));
    query.set('size', String(params.size));
    if (params.search && params.search.trim().length > 0) {
      query.set('search', params.search.trim());
    }
    if (params.status) {
      query.set('status', params.status);
    }
    if (params.severity) {
      query.set('severity', params.severity);
    }
    return requestJson<PagedCallsResponse>(`/api/calls?${query.toString()}`);
  },

  getCallById(callId: string): Promise<CallDetailResponse> {
    return requestJson<CallDetailResponse>(`/api/calls/${encodeURIComponent(callId)}`);
  },

  getPolicies(): Promise<PoliciesResponse> {
    return requestJson<PoliciesResponse>('/api/policies');
  },

  submitTranscript(payload: TranscriptSubmissionRequest): Promise<CallDetailResponse> {
    return requestJson<CallDetailResponse>('/api/transcripts', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },

  generateDemoCalls(count = 100): Promise<BatchProcessResponse> {
    return requestJson<BatchProcessResponse>('/api/demo/generate', {
      method: 'POST',
      body: JSON.stringify({ count }),
    });
  },
};
