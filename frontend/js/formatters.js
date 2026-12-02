/**
 * Currency & Date Formatters for DukaanVoice (Vanilla JS)
 */

import { getLanguage, t } from './i18n.js';

export const BUSINESS_TIMEZONE = 'Asia/Kolkata';

const CALENDAR_DATE_REGEX = /^(\d{4})-(\d{2})-(\d{2})$/;

export const isCalendarDateString = (value) =>
  typeof value === 'string' && CALENDAR_DATE_REGEX.test(value.trim());

export const parseCalendarDate = (dateStr) => {
  if (typeof dateStr !== 'string') return null;
  const match = CALENDAR_DATE_REGEX.exec(dateStr.trim());
  if (!match) return null;
  return {
    year: Number(match[1]),
    month: Number(match[2]),
    day: Number(match[3]),
  };
};

/**
 * Generates YYYY-MM-DD in the business timezone (Asia/Kolkata)
 * using calendar components rather than UTC toISOString().
 */
export const getBusinessCalendarDate = (date = new Date()) => {
  const parts = new Intl.DateTimeFormat('en-US', {
    timeZone: BUSINESS_TIMEZONE,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).formatToParts(date);
  const year = parts.find((p) => p.type === 'year')?.value;
  const month = parts.find((p) => p.type === 'month')?.value;
  const day = parts.find((p) => p.type === 'day')?.value;
  return `${year}-${month}-${day}`;
};

/**
 * Shifts a YYYY-MM-DD calendar date by deltaDays without local timezone or DST drift.
 */
export const shiftCalendarDate = (dateStr, deltaDays) => {
  const parsed = parseCalendarDate(dateStr);
  if (!parsed) return dateStr;
  const shifted = new Date(Date.UTC(parsed.year, parsed.month - 1, parsed.day + deltaDays));
  const y = shifted.getUTCFullYear();
  const m = String(shifted.getUTCMonth() + 1).padStart(2, '0');
  const d = String(shifted.getUTCDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
};

export const formatCurrency = (amount) => {
  if (amount === null || amount === undefined || isNaN(Number(amount))) {
    return '₹0.00';
  }
  const num = Number(amount);
  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: 'INR',
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  }).format(num);
};

export const formatDate = (dateString) => {
  if (!dateString) return '—';
  try {
    if (isCalendarDateString(dateString)) {
      return formatShortDate(dateString);
    }
    const d = new Date(dateString);
    if (isNaN(d.getTime())) return dateString;
    const locale = getLanguage() === 'hi' ? 'hi-IN' : 'en-IN';
    return new Intl.DateTimeFormat(locale, {
      timeZone: BUSINESS_TIMEZONE,
      day: 'numeric',
      month: 'short',
      year: 'numeric',
      hour: '2-digit',
      minute: '2-digit',
      hour12: true,
    }).format(d);
  } catch {
    return dateString;
  }
};

export const formatShortDate = (dateString) => {
  if (!dateString) return '—';
  try {
    const locale = getLanguage() === 'hi' ? 'hi-IN' : 'en-IN';
    const parsed = parseCalendarDate(dateString);
    if (parsed) {
      const utcDate = new Date(Date.UTC(parsed.year, parsed.month - 1, parsed.day));
      return new Intl.DateTimeFormat(locale, {
        timeZone: 'UTC',
        day: 'numeric',
        month: 'short',
        year: 'numeric',
      }).format(utcDate);
    }
    const d = new Date(dateString);
    if (isNaN(d.getTime())) return dateString;
    return new Intl.DateTimeFormat(locale, {
      timeZone: BUSINESS_TIMEZONE,
      day: 'numeric',
      month: 'short',
      year: 'numeric',
    }).format(d);
  } catch {
    return dateString;
  }
};

export const formatRelativeDate = (dateString) => {
  if (!dateString) return '—';
  try {
    if (isCalendarDateString(dateString)) {
      if (dateString.trim() === getBusinessCalendarDate(new Date())) {
        return t('today');
      }
      return formatShortDate(dateString);
    }
    const d = new Date(dateString);
    if (isNaN(d.getTime())) return dateString;
    const isToday = getBusinessCalendarDate(d) === getBusinessCalendarDate(new Date());

    const locale = getLanguage() === 'hi' ? 'hi-IN' : 'en-IN';

    if (isToday) {
      const timeStr = new Intl.DateTimeFormat(locale, {
        timeZone: BUSINESS_TIMEZONE,
        hour: '2-digit',
        minute: '2-digit',
        hour12: true,
      }).format(d);
      return `${t('today')}, ${timeStr}`;
    }
    return formatDate(dateString);
  } catch {
    return dateString;
  }
};
