import test from 'node:test';
import assert from 'node:assert/strict';
import { normalizePhone, toJid } from '../lib/phone.js';
import {
  parseEventDateTime,
  partsInTz,
  relativeLabel,
  zonedTimeToUtc,
} from '../lib/datetime.js';
import { buildReminder } from '../lib/messages.js';
import { config } from '../lib/config.js';
import { recipientsForEvent } from '../lib/recipients.js';

const TZ = 'America/Lima';

test('normaliza móviles peruanos en distintos formatos', () => {
  assert.equal(normalizePhone('987654321'), '51987654321');
  assert.equal(normalizePhone('+51 987 654 321'), '51987654321');
  assert.equal(normalizePhone('51987654321'), '51987654321');
  assert.equal(normalizePhone('98765432'), '');
  assert.equal(toJid('51987654321'), '51987654321@s.whatsapp.net');
});

test('interpreta fechas d/M/yyyy en hora local', () => {
  const parsed = parseEventDateTime('5/11/2026', '17:00', TZ);
  assert.ok(parsed);
  const parts = partsInTz(parsed.getTime(), TZ);
  assert.equal(parts.year, 2026);
  assert.equal(parts.month, 11);
  assert.equal(parts.day, 5);
  assert.equal(parts.hour, 17);
  assert.equal(parts.minute, 0);
});

test('interpreta "mañana" y calcula etiquetas relativas', () => {
  const now = zonedTimeToUtc(28, 11, 2026, 9, 0, TZ).getTime();
  const tomorrow = parseEventDateTime('mañana 10:00', '10:00', TZ, now);
  assert.ok(tomorrow);
  assert.equal(relativeLabel(tomorrow, TZ, now), 'mañana');
  assert.equal(relativeLabel(parseEventDateTime('hoy 10:00', '10:00', TZ, now), TZ, now), 'hoy');
});

test('el recordatorio incluye al destinatario y la hora del evento', () => {
  const startsAt = parseEventDateTime('5/11/2026', '17:00', TZ);
  const event = {
    kind: 'match',
    id: 'm1',
    title: 'Partido vs Alianza',
    startsAt,
    timeText: '17:00',
    lines: ['🆚 Local vs Alianza'],
  };
  const text = buildReminder(event, { name: 'Ana', role: 'PARENT' }, 24, TZ);
  assert.match(text, /Hola, Ana:/);
  assert.match(text, /Partido vs Alianza/);
  assert.match(text, /17:00/);
  assert.match(text, /24 horas/);
});

test('dedupe por número y respeta opt-out del perfil', () => {
  const previousAllowlist = config.allowedEmails;
  config.allowedEmails = [];
  try {
    const directory = {
      usersByUid: new Map([
        ['t1', { id: 't1', firstName: 'Luis', role: 'TRAINER', whatsappPhone: '987654321' }],
        ['p1', { id: 'p1', firstName: 'Ana', role: 'PARENT', phone: '987654321' }],
        ['p2', { id: 'p2', firstName: 'Baja', role: 'PARENT', phone: '999888777', whatsappOptIn: false }],
      ]),
      players: [
        {
          id: 'j1',
          fullName: 'Niño Uno',
          teamId: 'eq1',
          ownerUid: 't1',
          guardianUids: ['p1', 'p2'],
        },
      ],
    };

    const recipients = recipientsForEvent(
      { kind: 'match', id: 'm1', teamId: 'eq1', ownerUid: 't1' },
      directory
    );
    assert.deepEqual(
      recipients.map((item) => item.phone),
      ['51987654321']
    );
    assert.equal(recipients[0].role, 'TRAINER');
  } finally {
    config.allowedEmails = previousAllowlist;
  }
});

test('modo prueba: solo los correos permitidos reciben avisos', () => {
  const previousAllowlist = config.allowedEmails;
  config.allowedEmails = ['j@gmail.com', 'bruno@gmail.com', 'coz@gmail.com'];
  try {
    const users = [
      { id: 'u-parent', email: 'J@GMAIL.COM', role: 'PARENT', firstName: 'Jose', whatsappPhone: '978717630' },
      { id: 'u-player', email: 'bruno@gmail.com', role: 'PLAYER', firstName: 'Bruno', whatsappPhone: '963042254' },
      { id: 'u-trainer', email: 'COZ@GMAIL.COM', role: 'TRAINER', firstName: 'Braulio', whatsappPhone: '992071515' },
      { id: 'u-otro', email: 'otro@gmail.com', role: 'ADMIN', whatsappPhone: '999888777' },
    ];
    const directory = {
      users,
      players: [],
      usersByUid: new Map(users.map((user) => [user.id, user])),
    };

    const recipients = recipientsForEvent(
      { kind: 'training', id: 't1', teamId: 'otro', ownerUid: 'u-otro' },
      directory
    );

    assert.deepEqual(
      recipients.map((item) => item.phone),
      ['51992071515', '51978717630', '51963042254']
    );
    assert.deepEqual(
      recipients.map((item) => item.role),
      ['TRAINER', 'PARENT', 'PLAYER']
    );
  } finally {
    config.allowedEmails = previousAllowlist;
  }
});
