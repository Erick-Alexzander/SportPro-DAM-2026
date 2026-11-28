/**
 * Utilidades de fecha para datos guardados como texto local (por ejemplo
 * "5/11/2026" + "17:00"). Toda la lógica usa la zona horaria de la academia
 * para que el recordatorio llegue "24 horas antes" en hora local real.
 */

const DAY_MS = 24 * 60 * 60 * 1000;

function formatter(tz) {
  return new Intl.DateTimeFormat('en-US', {
    timeZone: tz,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
    hourCycle: 'h23',
  });
}

export function partsInTz(epochMs, tz) {
  const parts = formatter(tz).formatToParts(new Date(epochMs));
  const output = {};
  for (const part of parts) {
    if (part.type !== 'literal') output[part.type] = Number(part.value);
  }
  return output;
}

function offsetMs(epochMs, tz) {
  const parts = partsInTz(epochMs, tz);
  const asUtc = Date.UTC(
    parts.year,
    parts.month - 1,
    parts.day,
    parts.hour % 24,
    parts.minute,
    parts.second
  );
  return asUtc - Math.floor(epochMs / 1000) * 1000;
}

/** Convierte una fecha/hora "de pared" en la zona indicada a un instante real. */
export function zonedTimeToUtc(year, month, day, hour, minute, tz) {
  const guess = Date.UTC(year, month - 1, day, hour, minute);
  let result = guess - offsetMs(guess, tz);
  result = guess - offsetMs(result, tz);
  return new Date(result);
}

export function todayInTz(tz) {
  const parts = partsInTz(Date.now(), tz);
  return { year: parts.year, month: parts.month, day: parts.day };
}

function normalizeTime(timeRaw) {
  const match = String(timeRaw || '').trim().match(/^(\d{1,2}):(\d{2})$/);
  if (!match) return null;
  const hour = Number(match[1]);
  const minute = Number(match[2]);
  if (hour > 23 || minute > 59) return null;
  return { hour, minute };
}

/**
 *Interpreta los formatos que usa la app: "d/M/yyyy", "yyyy-MM-dd", ISO,
 * y los textos relativos "hoy", "mañana" y "ayer" del dashboard.
 */
export function parseEventDateTime(dateRaw, timeRaw, tz = 'America/Lima', now = Date.now()) {
  const date = String(dateRaw || '').trim();
  if (!date) return null;

  const time = normalizeTime(timeRaw);
  if (!time) return null;

  if (/^\d{4}-\d{2}-\d{2}T/.test(date)) {
    const parsed = new Date(date);
    return Number.isNaN(parsed.getTime()) ? null : parsed;
  }

  let base = null;
  const lower = date.toLowerCase();
  const current = partsInTz(now, tz);

  if (lower.startsWith('hoy')) {
    base = { year: current.year, month: current.month, day: current.day };
  } else if (lower.startsWith('mañana') || lower.startsWith('manana')) {
    const tomorrow = new Date(Date.UTC(current.year, current.month - 1, current.day) + DAY_MS);
    base = { year: tomorrow.getUTCFullYear(), month: tomorrow.getUTCMonth() + 1, day: tomorrow.getUTCDate() };
  } else if (lower.startsWith('ayer')) {
    const yesterday = new Date(Date.UTC(current.year, current.month - 1, current.day) - DAY_MS);
    base = { year: yesterday.getUTCFullYear(), month: yesterday.getUTCMonth() + 1, day: yesterday.getUTCDate() };
  } else {
    let match = date.match(/^(\d{4})-(\d{1,2})-(\d{1,2})$/);
    if (match) {
      base = { year: Number(match[1]), month: Number(match[2]), day: Number(match[3]) };
    } else {
      match = date.match(/^(\d{1,2})\/(\d{1,2})\/(\d{4})$/);
      if (match) {
        base = { year: Number(match[3]), month: Number(match[2]), day: Number(match[1]) };
      }
    }
  }

  if (!base) return null;
  return zonedTimeToUtc(base.year, base.month, base.day, time.hour, time.minute, tz);
}

export function relativeLabel(startsAt, tz = 'America/Lima', now = Date.now()) {
  const today = partsInTz(now, tz);
  const event = partsInTz(startsAt.getTime(), tz);
  const diff = Math.round(
    (Date.UTC(event.year, event.month - 1, event.day) -
      Date.UTC(today.year, today.month - 1, today.day)) /
      DAY_MS
  );

  if (diff === 0) return 'hoy';
  if (diff === 1) return 'mañana';
  if (diff === 2) return 'pasado mañana';
  if (diff < 0) return `hace ${Math.abs(diff)} ${Math.abs(diff) === 1 ? 'día' : 'días'}`;
  return `en ${diff} días`;
}

export function formatEventDate(startsAt, tz = 'America/Lima') {
  return new Intl.DateTimeFormat('es-PE', {
    timeZone: tz,
    weekday: 'long',
    day: 'numeric',
    month: 'long',
  }).format(startsAt);
}

export function isWithinSendWindow(now, quietStart, quietEnd, tz) {
  const toMinutes = (value) => {
    const match = String(value || '').match(/^(\d{1,2}):(\d{2})$/);
    return match ? Number(match[1]) * 60 + Number(match[2]) : null;
  };
  const start = toMinutes(quietStart);
  const end = toMinutes(quietEnd);
  if (start === null || end === null) return true;

  const parts = partsInTz(now, tz);
  const current = parts.hour * 60 + parts.minute;
  if (start === end) return true;
  if (start < end) return current >= start && current < end;
  return current >= start || current < end;
}

export function dateKeyInTz(tz, now = Date.now()) {
  const parts = partsInTz(now, tz);
  return `${parts.year}-${String(parts.month).padStart(2, '0')}-${String(parts.day).padStart(2, '0')}`;
}
