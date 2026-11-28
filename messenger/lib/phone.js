import { config } from './config.js';

/**
 * Normaliza cualquier formato guardado en Firestore a un móvil E.164 sin el "+".
 * Equivale a String.peruvianMobileDigits() del código Kotlin, pero con el
 * código de país configurable (Perú por defecto).
 */
export function normalizePhone(raw) {
  if (raw === null || raw === undefined) return '';
  const digits = String(raw).replace(/\D/g, '');
  if (!digits) return '';

  const candidates = [];
  if (digits.length === 9) candidates.push(digits);
  if (digits.length === config.countryCode.length + 9 && digits.startsWith(config.countryCode)) {
    candidates.push(digits.slice(config.countryCode.length));
  }
  if (digits.length > 9) candidates.push(digits.slice(-9));

  const mobile = candidates.find((value) => /^9\d{8}$/.test(value));
  return mobile ? `${config.countryCode}${mobile}` : '';
}

export function toJid(phone) {
  return `${phone}@s.whatsapp.net`;
}

export function maskPhone(phone) {
  if (!phone || phone.length < 4) return '***';
  return `${phone.slice(0, 3)}***${phone.slice(-3)}`;
}
