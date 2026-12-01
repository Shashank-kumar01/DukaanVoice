import { describe, it, beforeEach } from 'node:test';
import assert from 'node:assert/strict';

// Mock browser globals in Node environment before importing api.js
globalThis.localStorage = {
  store: {},
  getItem(key) {
    return this.store[key] || null;
  },
  setItem(key, value) {
    this.store[key] = value;
  },
  removeItem(key) {
    delete this.store[key];
  },
  clear() {
    this.store = {};
  },
};

globalThis.window = {
  location: {
    pathname: '/dashboard.html',
    href: '',
  },
};

// Import api module
const { voiceApi, isTransientNetworkError } = await import('../js/api.js');

describe('isTransientNetworkError unit checks', () => {
  it('returns true for genuine browser fetch failure messages', () => {
    assert.equal(isTransientNetworkError(new TypeError('Failed to fetch')), true);
    assert.equal(isTransientNetworkError(new TypeError('Load failed')), true);
    assert.equal(isTransientNetworkError(new TypeError('NetworkError when attempting to fetch resource.')), true);
  });

  it('returns false for HTTP response errors with status codes (401, 403, 429, 500)', () => {
    const err401 = new Error('Unauthorized');
    err401.status = 401;
    assert.equal(isTransientNetworkError(err401), false);

    const err403 = new Error('Forbidden');
    err403.status = 403;
    assert.equal(isTransientNetworkError(err403), false);

    const err429 = new Error('Too Many Requests');
    err429.status = 429;
    assert.equal(isTransientNetworkError(err429), false);

    const err500 = new Error('Internal Server Error');
    err500.status = 500;
    assert.equal(isTransientNetworkError(err500), false);
  });

  it('returns false for AbortError', () => {
    const abortErr = new Error('The operation was aborted');
    abortErr.name = 'AbortError';
    assert.equal(isTransientNetworkError(abortErr), false);
  });

  it('returns false for general programming TypeErrors', () => {
    assert.equal(isTransientNetworkError(new TypeError("Cannot read properties of undefined (reading 'foo')")), false);
    assert.equal(isTransientNetworkError(new TypeError('myFn is not a function')), false);
  });
});

describe('voiceApi.interpret retry and concurrency behavior', () => {
  beforeEach(() => {
    globalThis.localStorage.setItem('dukaanvoice_token', 'mock-valid-token');
  });

  it('retries once on transient network failure and succeeds when second attempt succeeds', async () => {
    let callCount = 0;
    globalThis.fetch = async () => {
      callCount++;
      if (callCount === 1) {
        throw new TypeError('Failed to fetch');
      }
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({ status: 'SUCCESS', intent: 'RECORD_CREDIT', message: 'Success' }),
      };
    };

    const result = await voiceApi.interpret('Ramesh ko 200 udhaar diya', 'hi-IN', 5000);
    assert.equal(callCount, 2, 'Should have executed exactly 1 retry');
    assert.equal(result.status, 'SUCCESS');
    assert.equal(result.intent, 'RECORD_CREDIT');
  });

  it('stops after at most one retry on two consecutive network failures', async () => {
    let callCount = 0;
    globalThis.fetch = async () => {
      callCount++;
      throw new TypeError('Failed to fetch');
    };

    await assert.rejects(
      async () => {
        await voiceApi.interpret('Show recent transactions', 'hi-IN', 5000);
      },
      (err) => {
        assert.equal(err.message, 'Failed to fetch');
        return true;
      }
    );

    assert.equal(callCount, 2, 'Should attempt initially + at most 1 retry, then fail');
  });

  it('does NOT retry HTTP 401 Unauthorized', async () => {
    let callCount = 0;
    globalThis.fetch = async () => {
      callCount++;
      return {
        ok: false,
        status: 401,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({ status: 401, message: 'Full authentication is required' }),
      };
    };

    await assert.rejects(
      async () => {
        await voiceApi.interpret('Show recent transactions', 'hi-IN', 5000);
      },
      (err) => {
        assert.equal(err.status, 401);
        return true;
      }
    );

    assert.equal(callCount, 1, 'HTTP 401 must NEVER be retried');
  });

  it('does NOT retry HTTP 403 Forbidden', async () => {
    let callCount = 0;
    globalThis.fetch = async () => {
      callCount++;
      return {
        ok: false,
        status: 403,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({ status: 403, message: 'Access denied' }),
      };
    };

    await assert.rejects(
      async () => {
        await voiceApi.interpret('Show recent transactions', 'hi-IN', 5000);
      },
      (err) => {
        assert.equal(err.status, 403);
        return true;
      }
    );

    assert.equal(callCount, 1, 'HTTP 403 must NEVER be retried');
  });

  it('does NOT retry HTTP 429 Rate Limit Exceeded', async () => {
    let callCount = 0;
    globalThis.fetch = async () => {
      callCount++;
      return {
        ok: false,
        status: 429,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({ status: 429, message: 'Rate limit exceeded' }),
      };
    };

    await assert.rejects(
      async () => {
        await voiceApi.interpret('Show recent transactions', 'hi-IN', 5000);
      },
      (err) => {
        assert.equal(err.status, 429);
        return true;
      }
    );

    assert.equal(callCount, 1, 'HTTP 429 must NEVER be retried');
  });

  it('does NOT retry HTTP 500 Internal Server Error', async () => {
    let callCount = 0;
    globalThis.fetch = async () => {
      callCount++;
      return {
        ok: false,
        status: 500,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({ status: 500, message: 'Internal Server Error' }),
      };
    };

    await assert.rejects(
      async () => {
        await voiceApi.interpret('Show recent transactions', 'hi-IN', 5000);
      },
      (err) => {
        assert.equal(err.status, 500);
        return true;
      }
    );

    assert.equal(callCount, 1, 'HTTP 500 must NEVER be retried');
  });

  it('does NOT retry on AbortError', async () => {
    let callCount = 0;
    globalThis.fetch = async () => {
      callCount++;
      const abortErr = new Error('The operation was aborted');
      abortErr.name = 'AbortError';
      throw abortErr;
    };

    await assert.rejects(
      async () => {
        await voiceApi.interpret('Show recent transactions', 'hi-IN', 5000);
      },
      (err) => {
        assert.equal(err.name, 'AbortError');
        return true;
      }
    );

    assert.equal(callCount, 1, 'AbortError must NEVER be retried');
  });

  it('prevents concurrent duplicate voice interpret requests with HTTP 409', async () => {
    let resolveFirst;
    const firstPromise = new Promise((resolve) => {
      resolveFirst = resolve;
    });

    let fetchCount = 0;
    globalThis.fetch = async () => {
      fetchCount++;
      await firstPromise;
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({ status: 'SUCCESS' }),
      };
    };

    // Launch first call (remains pending until resolveFirst is called)
    const call1 = voiceApi.interpret('First command', 'hi-IN', 5000);

    // Launch second concurrent call while first is in progress
    await assert.rejects(
      async () => {
        await voiceApi.interpret('Second command', 'hi-IN', 5000);
      },
      (err) => {
        assert.equal(err.status, 409);
        assert.match(err.message, /already being processed/);
        return true;
      }
    );

    // Now resolve first call
    resolveFirst();
    const result1 = await call1;
    assert.equal(result1.status, 'SUCCESS');
    assert.equal(fetchCount, 1, 'Only the first request should have executed fetch');
  });

  it('handles client timeout via signal and aborts cleanly without retry', async () => {
    let fetchAttemptCount = 0;
    globalThis.fetch = async (url, config) => {
      fetchAttemptCount++;
      return new Promise((resolve, reject) => {
        if (config.signal) {
          config.signal.addEventListener('abort', () => {
            const err = new Error('The operation was aborted');
            err.name = 'AbortError';
            reject(err);
          });
        }
      });
    };

    await assert.rejects(
      async () => {
        // Very short timeout: 50ms
        await voiceApi.interpret('Timeout command', 'hi-IN', 50);
      },
      (err) => {
        assert.equal(err.name, 'AbortError');
        return true;
      }
    );

    assert.equal(fetchAttemptCount, 1, 'Timed out request must not trigger retry');
  });
});
