import fs from 'node:fs';
import path from 'node:path';
import { MESSENGER_DIR } from './config.js';
import { csvCell, parseCsv } from './csv.js';
import { setDocument } from './firestore.js';
import { normalizePhone } from './phone.js';
import { loadDirectory } from './recipients.js';

function normalizeName(value) {
  return String(value || '')
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase()
    .replace(/[^a-z\s]/g, ' ')
    .replace(/\s+/g, ' ')
    .trim();
}

function userPhone(user) {
  return normalizePhone(user?.whatsappPhone || user?.phoneNumber || user?.phone || user?.mobile);
}

function fullName(user) {
  return [user?.firstName, user?.lastName].filter(Boolean).join(' ');
}

/**
 * Copia `players.parentPhone` al campo `whatsappPhone` del apoderado cuando el
 * vínculo es inequívoco (guardianUids o coincidencia exacta de parentName).
 */
export async function syncParentPhones({ dryRun = false } = {}) {
  const directory = await loadDirectory();
  const usersByUid = directory.usersByUid;
  const parents = directory.users.filter((user) => user.role === 'PARENT');
  const planned = new Map();

  for (const player of directory.players) {
    const phone = normalizePhone(player.parentPhone);
    if (!phone) continue;

    const linkedUids = (player.guardianUids || [])
      .map(String)
      .filter((uid) => usersByUid.get(uid)?.role === 'PARENT');

    let targetUids = linkedUids;
    if (!targetUids.length) {
      const wanted = normalizeName(player.parentName);
      const matches = wanted
        ? parents.filter((user) => normalizeName(fullName(user)) === wanted)
        : [];
      targetUids = matches.length === 1 ? [matches[0].id] : [];
    }

    for (const uid of targetUids) {
      const user = usersByUid.get(uid);
      if (!user || userPhone(user)) continue;

      const previous = planned.get(uid);
      if (previous && previous.phone !== phone) {
        previous.conflict = true;
        previous.phones.push(phone);
        continue;
      }
      if (previous) {
        previous.phones.push(phone);
        continue;
      }
      planned.set(uid, {
        uid,
        name: fullName(user),
        phone,
        phones: [phone],
        source: linkedUids.includes(uid) ? `guardianUids:${player.id}` : `parentName:${player.id}`,
        conflict: false,
      });
    }
  }

  const changes = [...planned.values()].filter((item) => !item.conflict);
  const conflicts = [...planned.values()].filter((item) => item.conflict);

  if (!dryRun) {
    for (const item of changes) await setDocument('users', item.uid, { whatsappPhone: item.phone });
  }

  return { changes, conflicts, directory };
}

/** Exporta un CSV con los perfiles que aún no tienen WhatsApp. */
export async function exportPhoneCsv(destination) {
  const directory = await loadDirectory();
  const file = path.resolve(MESSENGER_DIR, destination);
  const pending = directory.users.filter((user) => !userPhone(user));

  const lines = [
    ['uid', 'role', 'firstName', 'lastName', 'email', 'whatsappPhone'],
    ...pending.map((user) => [
      user.id,
      user.role,
      user.firstName || '',
      user.lastName || '',
      user.email || '',
      '',
    ]),
  ];
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, `\uFEFF${lines.map((line) => line.map(csvCell).join(',')).join('\r\n')}\r\n`, 'utf8');
  return { file, count: pending.length };
}

/** Importa `whatsappPhone` desde un CSV con columnas uid y whatsappPhone. */
export async function importPhoneCsv(source) {
  const file = path.resolve(source);
  const records = parseCsv(fs.readFileSync(file, 'utf8'));
  const results = { updated: 0, skipped: 0, invalid: 0 };

  for (const record of records) {
    const uid = String(record.uid || '').trim();
    if (!uid) {
      results.skipped += 1;
      continue;
    }
    const phone = normalizePhone(record.whatsappPhone);
    if (!phone) {
      results.invalid += 1;
      continue;
    }
    await setDocument('users', uid, { whatsappPhone: phone });
    results.updated += 1;
  }

  return results;
}
