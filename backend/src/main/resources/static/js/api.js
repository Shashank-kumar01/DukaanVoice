/**
 * DukaanVoice Fetch API Client
 * Native browser Fetch API with token injection & error handling
 */

const API_BASE = '/api';

export const request = async (endpoint, options = {}) => {
  const token = localStorage.getItem('dukaanvoice_token');
  
  const headers = {
    'Content-Type': 'application/json',
    ...(options.headers || {}),
  };

  if (token) {
    headers['Authorization'] = `Bearer ${token}`;
  }

  const config = {
    ...options,
    headers,
  };

  if (config.body && typeof config.body === 'object' && !(config.body instanceof FormData)) {
    config.body = JSON.stringify(config.body);
  }

  const url = endpoint.startsWith('http') ? endpoint : `${API_BASE}${endpoint}`;
  const response = await fetch(url, config);

  // 401 Unauthorized Session Handling
  if (response.status === 401) {
    const currentPath = window.location.pathname;
    if (!currentPath.includes('login.html') && !currentPath.includes('register.html')) {
      localStorage.removeItem('dukaanvoice_token');
      localStorage.removeItem('dukaanvoice_user');
      window.location.href = 'login.html?expired=true';
    }
  }

  // Handle 204 No Content
  if (response.status === 204) {
    return null;
  }

  // Parse JSON response
  let data;
  const contentType = response.headers.get('content-type');
  if (contentType && contentType.includes('application/json')) {
    data = await response.json();
  } else {
    data = await response.text();
  }

  if (!response.ok) {
    const error = new Error(data?.message || data?.error || `HTTP ${response.status}`);
    error.status = response.status;
    error.data = data;
    throw error;
  }

  return data;
};

// Auth API
export const authApi = {
  register: (data) => request('/auth/register', { method: 'POST', body: data }),
  login: (data) => request('/auth/login', { method: 'POST', body: data }),
  getProfile: () => request('/auth/me', { method: 'GET' }),
};

// Customer API
export const customerApi = {
  getAll: (search) => {
    const query = search ? `?search=${encodeURIComponent(search)}` : '';
    return request(`/customers${query}`, { method: 'GET' });
  },
  getById: (id) => request(`/customers/${id}`, { method: 'GET' }),
  create: (data) => request('/customers', { method: 'POST', body: data }),
  update: (id, data) => request(`/customers/${id}`, { method: 'PUT', body: data }),
  delete: (id) => request(`/customers/${id}`, { method: 'DELETE' }),
};

// Ledger API
export const ledgerApi = {
  createEntry: (data) => request('/ledger/entries', { method: 'POST', body: data }),
  getCustomerHistory: (customerId) => request(`/ledger/customers/${customerId}/entries`, { method: 'GET' }),
  getCustomerBalance: (customerId) => request(`/ledger/customers/${customerId}/balance`, { method: 'GET' }),
};

// Expense API
export const expenseApi = {
  getAll: (startDate, endDate) => {
    const params = new URLSearchParams();
    if (startDate) params.append('startDate', startDate);
    if (endDate) params.append('endDate', endDate);
    const qs = params.toString() ? `?${params.toString()}` : '';
    return request(`/expenses${qs}`, { method: 'GET' });
  },
  create: (data) => request('/expenses', { method: 'POST', body: data }),
  delete: (id) => request(`/expenses/${id}`, { method: 'DELETE' }),
  getCategories: () => request('/expenses/categories', { method: 'GET' }),
  createCategory: (data) => request('/expenses/categories', { method: 'POST', body: data }),
};

// Dashboard & Reports API
export const dashboardApi = {
  getStats: () => request('/dashboard/stats', { method: 'GET' }),
};

export const reportApi = {
  getDailySummary: (date) => {
    const qs = date ? `?date=${encodeURIComponent(date)}` : '';
    return request(`/reports/daily${qs}`, { method: 'GET' });
  },
};

// Voice Assistant API (Phase 2)
let isVoiceInterpretInProgress = false;

/**
 * Validates if an error is a genuine transient network failure (e.g. socket reset,
 * HTTP/2 protocol reset, connection drop) where no HTTP response was ever received.
 * Does NOT retry programming TypeErrors, aborts/timeouts, or HTTP error responses (4xx, 5xx).
 */
export function isTransientNetworkError(err) {
  // If an HTTP response was received (401, 403, 429, 500, etc.), err.status is set -> NEVER retry
  if (err && typeof err.status === 'number') {
    return false;
  }
  // Client abort or timeout -> NEVER retry
  if (err?.name === 'AbortError') {
    return false;
  }
  // Must be a TypeError originating from fetch rejection with genuine network failure messages
  if (err?.name !== 'TypeError') {
    return false;
  }
  const msg = (err?.message || '').toLowerCase();
  return (
    msg === 'failed to fetch' ||
    msg === 'load failed' ||
    msg.includes('networkerror') ||
    msg.includes('network error') ||
    msg.includes('err_http2_protocol_error') ||
    msg.includes('connection reset')
  );
}

export const voiceApi = {
  interpret: async (transcript, language = 'hi-IN', timeoutMs = 40000) => {
    // Prevent duplicate simultaneous requests
    if (isVoiceInterpretInProgress) {
      const busyError = new Error('A voice command is already being processed.');
      busyError.status = 409;
      throw busyError;
    }

    isVoiceInterpretInProgress = true;

    const executeCall = () => {
      const controller = typeof AbortController !== 'undefined' ? new AbortController() : null;
      const timeoutId = controller ? setTimeout(() => controller.abort(), timeoutMs) : null;

      return request('/voice/interpret', {
        method: 'POST',
        body: { transcript, language },
        signal: controller ? controller.signal : undefined,
      }).finally(() => {
        if (timeoutId) clearTimeout(timeoutId);
      });
    };

    try {
      try {
        return await executeCall();
      } catch (firstErr) {
        // Only retry genuine transient network failures (fetch rejected without any HTTP response headers)
        // Never retry if an HTTP response was received (401, 403, 429, 500, etc.)
        // Never retry programming TypeErrors, manual user aborts, or timeouts
        if (!isTransientNetworkError(firstErr)) {
          throw firstErr;
        }

        console.warn('Transient network failure on /voice/interpret. Retrying once...', firstErr.message);
        // Brief delay before single retry to allow socket to reset cleanly
        await new Promise((resolve) => setTimeout(resolve, 300));
        return await executeCall();
      }
    } finally {
      isVoiceInterpretInProgress = false;
    }
  },
};
