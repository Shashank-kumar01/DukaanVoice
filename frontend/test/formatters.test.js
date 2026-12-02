import { describe, it, beforeEach, afterEach } from 'node:test';
import assert from 'node:assert/strict';

globalThis.localStorage = {
  store: { dukaanvoice_lang: 'en' },
  getItem(key) {
    return this.store[key] ?? null;
  },
  setItem(key, value) {
    this.store[key] = value;
  },
};

globalThis.window = {
  dispatchEvent() {},
};

const {
  BUSINESS_TIMEZONE,
  getBusinessCalendarDate,
  shiftCalendarDate,
  formatDate,
  formatShortDate,
  formatRelativeDate,
} = await import('../js/formatters.js');

describe('Timezone & Calendar Date Helpers (2 Dec 2026, 00:22 IST = 1 Dec 2026, 18:52 UTC)', () => {
  const OriginalDate = globalThis.Date;

  afterEach(() => {
    globalThis.Date = OriginalDate;
    globalThis.localStorage.setItem('dukaanvoice_lang', 'en');
  });

  it('computes current business date, previous day, next day, and Today check accurately after midnight IST', () => {
    const midnightIstInstant = new OriginalDate('2026-12-01T18:52:00Z'); // 2 Dec 2026 00:22:00 IST

    assert.equal(BUSINESS_TIMEZONE, 'Asia/Kolkata');
    const currentBizDate = getBusinessCalendarDate(midnightIstInstant);
    assert.equal(currentBizDate, '2026-12-02', 'Must resolve to 2026-12-02 (NOT 2026-12-01 UTC)');
    assert.equal(shiftCalendarDate(currentBizDate, -1), '2026-12-01');
    assert.equal(shiftCalendarDate(currentBizDate, 1), '2026-12-03');
    assert.equal(shiftCalendarDate('2026-03-01', -1), '2026-02-28');
  });

  it('formats UTC Instant timestamps in Asia/Kolkata (2 Dec 2026, 12:22 am) for English & Hindi', () => {
    globalThis.localStorage.setItem('dukaanvoice_lang', 'en');
    const enFormatted = formatDate('2026-12-01T18:52:00Z').toLowerCase();
    assert.match(enFormatted, /2 dec 2026/);
    assert.match(enFormatted, /12:22\s*am/);

    globalThis.localStorage.setItem('dukaanvoice_lang', 'hi');
    const hiFormatted = formatDate('2026-12-01T18:52:00Z').toLowerCase();
    assert.match(hiFormatted, /2.*2026/);
    assert.match(hiFormatted, /12:22/);
  });

  it('formats relative date as Today when frozen browser time is 2 Dec 2026 00:30 IST', () => {
    const frozenNowMs = new OriginalDate('2026-12-01T19:00:00Z').getTime(); // 2 Dec 00:30 IST

    class MockDate extends OriginalDate {
      constructor(...args) {
        if (args.length === 0) {
          super(frozenNowMs);
        } else {
          super(...args);
        }
      }
      static now() {
        return frozenNowMs;
      }
    }
    globalThis.Date = MockDate;

    assert.equal(getBusinessCalendarDate(), '2026-12-02');
    const relEn = formatRelativeDate('2026-12-01T18:52:00Z').toLowerCase();
    assert.match(relEn, /^today, 12:22\s*am$/);

    globalThis.localStorage.setItem('dukaanvoice_lang', 'hi');
    const relHi = formatRelativeDate('2026-12-01T18:52:00Z').toLowerCase();
    assert.match(relHi, /^आज, 12:22\s*am$/);
  });

  it('distinguishes YYYY-MM-DD calendar dates from timestamps and never shifts date-only values across TZ offsets', () => {
    globalThis.localStorage.setItem('dukaanvoice_lang', 'en');
    // Regardless of whether process TZ is America/New_York (-05:00), UTC, or Asia/Kolkata (+05:30),
    // '2026-12-02' must always format as 2 Dec 2026
    const formatted = formatShortDate('2026-12-02');
    assert.match(formatted, /^2 Dec 2026$/);

    // formatDate on calendar date should NOT fabricate a time component like 5:30 am or 12:00 am
    assert.equal(formatDate('2026-12-02'), '2 Dec 2026');
  });
});
