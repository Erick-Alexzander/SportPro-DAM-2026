import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import dotenv from 'dotenv';

const libDir = path.dirname(fileURLToPath(import.meta.url));
export const MESSENGER_DIR = path.resolve(libDir, '..');
export const PROJECT_ROOT = path.resolve(MESSENGER_DIR, '..');

dotenv.config({ path: path.join(MESSENGER_DIR, '.env') });

function projectIdFromFirebaserc() {
  try {
    const raw = JSON.parse(fs.readFileSync(path.join(PROJECT_ROOT, '.firebaserc'), 'utf8'));
    return String(raw.projects?.default || '');
  } catch {
    return '';
  }
}

function numberFromEnv(name, fallback) {
  const value = Number(process.env[name]);
  return Number.isFinite(value) && value >= 0 ? value : fallback;
}

function hoursFromEnv() {
  const raw = process.env.REMINDER_HOURS || '24,2';
  const hours = raw
    .split(',')
    .map((item) => Number(item.trim()))
    .filter((item) => Number.isFinite(item) && item > 0);
  return hours.length ? hours : [24, 2];
}

function allowedEmailsFromEnv() {
  return [...new Set(
    String(process.env.WHATSAPP_ALLOWED_EMAILS || '')
      .split(',')
      .map((item) => item.trim().toLowerCase())
      .filter(Boolean)
  )];
}

export const config = {
  projectId: process.env.FIREBASE_PROJECT_ID || projectIdFromFirebaserc(),
  credentialsPath: process.env.GOOGLE_APPLICATION_CREDENTIALS
    ? path.resolve(MESSENGER_DIR, process.env.GOOGLE_APPLICATION_CREDENTIALS)
    : '',
  sessionDir: path.resolve(MESSENGER_DIR, process.env.WHATSAPP_SESSION_DIR || './session'),
  stateDir: path.join(MESSENGER_DIR, '.state'),
  timeZone: process.env.TZ || 'America/Lima',
  countryCode: String(process.env.WHATSAPP_COUNTRY_CODE || '51').replace(/\D/g, '') || '51',
  reminderHours: hoursFromEnv(),
  lookaheadHours: numberFromEnv('LOOKAHEAD_HOURS', 48),
  quietStart: process.env.QUIET_START || '07:00',
  quietEnd: process.env.QUIET_END || '22:00',
  maxRecipientsPerRun: numberFromEnv('MAX_RECIPIENTS_PER_RUN', 200),
  messageDelayMs: numberFromEnv('MESSAGE_DELAY_MS', 1200),
  logCollection: process.env.WHATSAPP_LOG_COLLECTION || 'whatsappNotifications',
  allowedEmails: allowedEmailsFromEnv(),
};

export function assertFirestoreConfig() {
  if (!config.projectId) {
    throw new Error('Falta FIREBASE_PROJECT_ID en messenger/.env (o en .firebaserc).');
  }
  if (!config.credentialsPath || !fs.existsSync(config.credentialsPath)) {
    throw new Error(
      `No se encontró la cuenta de servicio en ${config.credentialsPath || '(sin definir)'}. ` +
        'Crea messenger/credentials/serviceAccount.json desde Firebase Console > Project settings > Service accounts.'
    );
  }
}

export function publicConfig() {
  return {
    projectId: config.projectId || '(sin definir)',
    credentials: config.credentialsPath || '(sin definir)',
    sessionDir: config.sessionDir,
    timeZone: config.timeZone,
    countryCode: `+${config.countryCode}`,
    reminderHours: config.reminderHours,
    lookaheadHours: config.lookaheadHours,
    sendWindow: `${config.quietStart}-${config.quietEnd}`,
    logCollection: config.logCollection,
    allowedEmails: config.allowedEmails.length ? config.allowedEmails.join(', ') : '(todos)',
  };
}
