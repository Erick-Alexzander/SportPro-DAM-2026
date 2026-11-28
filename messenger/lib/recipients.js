import { config } from './config.js';
import { listCollection } from './firestore.js';
import { normalizePhone, toJid } from './phone.js';

const USER_PHONE_FIELDS = [
  'whatsappPhone',
  'phoneNumber',
  'phone',
  'mobile',
  'whatsapp',
  'contactPhone',
];
const PLAYER_PHONE_FIELDS = ['whatsappPhone', 'phone', 'mobile'];
const ROLE_LABELS = {
  TRAINER: 'entrenador/a',
  PARENT: 'apoderado/a',
  PLAYER: 'jugador/a',
  ADMIN: 'administrador/a',
};

function firstPhone(record, fields) {
  if (!record) return '';
  for (const field of fields) {
    const phone = normalizePhone(record[field]);
    if (phone) return phone;
  }
  return '';
}

function optedOut(record) {
  if (!record) return false;
  if (record.whatsappOptIn === false) return true;
  if (record.notifications?.whatsapp === false) return true;
  if (Array.isArray(record.optOutChannels) && record.optOutChannels.includes('WHATSAPP')) return true;
  return false;
}

function nameOf(user, fallback) {
  const full = [user?.firstName, user?.lastName]
    .filter((part) => typeof part === 'string' && part.trim())
    .join(' ')
    .trim();
  return full || fallback || '';
}

export async function loadDirectory() {
  const [users, players] = await Promise.all([
    listCollection('users'),
    listCollection('players'),
  ]);

  return {
    users,
    players,
    usersByUid: new Map(users.map((user) => [user.id, user])),
  };
}

function allowedIndex(directory) {
  const users = directory.users.filter((user) =>
    config.allowedEmails.includes(String(user.email || '').trim().toLowerCase())
  );
  return {
    users,
    uids: new Set(users.map((user) => user.id)),
    phones: new Set(users.map((user) => firstPhone(user, USER_PHONE_FIELDS)).filter(Boolean)),
  };
}

function finalize(found) {
  const byPhone = new Map();
  for (const recipient of found) {
    if (!byPhone.has(recipient.phone)) byPhone.set(recipient.phone, recipient);
  }

  const priority = { TRAINER: 0, PARENT: 1, PLAYER: 2 };
  return [...byPhone.values()].sort(
    (a, b) => priority[a.role] - priority[b.role] || a.name.localeCompare(b.name)
  );
}

/**
 * Entrenador (ownerUid), apoderados (guardianUids / parentPhone) y jugadores
 * (linkedAuthId) asociados al equipo del evento. Si WHATSAPP_ALLOWED_EMAILS está
 * definido, solo esos perfiles reciben avisos (modo prueba directo).
 */
export function recipientsForEvent(event, directory) {
  const found = [];
  const allow = config.allowedEmails.length ? allowedIndex(directory) : null;

  const addRecipient = ({ phone, name, role, roleLabel, uid }) => {
    if (!phone) return;
    const profile = uid ? directory.usersByUid.get(uid) : null;
    if (optedOut(profile)) return;
    if (allow && !allow.uids.has(String(uid || '')) && !allow.phones.has(phone)) return;
    found.push({ phone, jid: toJid(phone), name: name || '', role, roleLabel, uid: uid || '' });
  };

  if (allow) {
    for (const user of allow.users) {
      const role = String(user.role || '');
      addRecipient({
        phone: firstPhone(user, USER_PHONE_FIELDS),
        name: nameOf(user, ''),
        role,
        roleLabel: ROLE_LABELS[role] || '',
        uid: user.id,
      });
    }
    return finalize(found);
  }

  const owner = directory.usersByUid.get(event.ownerUid);
  addRecipient({
    phone: firstPhone(owner, USER_PHONE_FIELDS),
    name: nameOf(owner, 'Entrenador/a'),
    role: 'TRAINER',
    roleLabel: 'entrenador/a',
    uid: event.ownerUid,
  });

  const teamPlayers = directory.players.filter((player) =>
    event.teamId
      ? String(player.teamId || '') === event.teamId
      : String(player.ownerUid || '') === event.ownerUid
  );

  for (const player of teamPlayers) {
    const playerName = String(player.fullName || '').trim() || 'jugador/a';

    for (const guardianUid of player.guardianUids || []) {
      const guardian = directory.usersByUid.get(String(guardianUid));
      addRecipient({
        phone: firstPhone(guardian, USER_PHONE_FIELDS) || normalizePhone(player.parentPhone),
        name: nameOf(guardian, player.parentName || `Apoderado de ${playerName}`),
        role: 'PARENT',
        roleLabel: `apoderado/a de ${playerName}`,
        uid: String(guardianUid),
      });
    }

    if (!player.guardianUids?.length) {
      addRecipient({
        phone: normalizePhone(player.parentPhone),
        name: player.parentName || `Apoderado de ${playerName}`,
        role: 'PARENT',
        roleLabel: `apoderado/a de ${playerName}`,
      });
    }

    const playerUid = String(player.linkedAuthId || '');
    const playerUser = playerUid ? directory.usersByUid.get(playerUid) : null;
    addRecipient({
      phone: firstPhone(playerUser, USER_PHONE_FIELDS) || firstPhone(player, PLAYER_PHONE_FIELDS),
      name: nameOf(playerUser, playerName),
      role: 'PLAYER',
      roleLabel: 'jugador/a',
      uid: playerUid,
    });
  }

  return finalize(found);
}

export function profileStats(directory) {
  return {
    users: directory.users.length,
    players: directory.players.length,
    withUserPhone: directory.users.filter((user) => firstPhone(user, USER_PHONE_FIELDS)).length,
    withPlayerPhone: directory.players.filter((player) => firstPhone(player, PLAYER_PHONE_FIELDS)).length,
    withParentPhone: directory.players.filter((player) => normalizePhone(player.parentPhone)).length,
  };
}
