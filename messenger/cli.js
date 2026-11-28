#!/usr/bin/env node
import fs from 'node:fs';
import path from 'node:path';
import { assertFirestoreConfig, config, publicConfig } from './lib/config.js';
import {
  exportEventsCsv,
  importEventsCsv,
  loadUpcomingEvents,
} from './lib/events.js';
import { loadDirectory, profileStats, recipientsForEvent } from './lib/recipients.js';
import { buildDigest, buildReminder } from './lib/messages.js';
import { initState, markSent, reminderId, stateBackend, wasSent } from './lib/state.js';
import { connect, disconnect, hasSession, sendText, sleep } from './lib/whatsapp.js';
import { dateKeyInTz, isWithinSendWindow } from './lib/datetime.js';
import { maskPhone, normalizePhone } from './lib/phone.js';
import { exportPhoneCsv, importPhoneCsv, syncParentPhones } from './lib/phones.js';

const HOUR_MS = 60 * 60 * 1000;
const REMINDER_WINDOW_MS = 60 * 60 * 1000;

function parseArgs(argv) {
  const options = { _: [] };
  for (let index = 0; index < argv.length; index += 1) {
    const token = argv[index];
    if (!token.startsWith('--')) {
      options._.push(token);
      continue;
    }
    const key = token.slice(2);
    const next = argv[index + 1];
    if (next !== undefined && !next.startsWith('--')) {
      options[key] = next;
      index += 1;
    } else {
      options[key] = true;
    }
  }
  return options;
}

function showHelp() {
  console.log(`SportPro WhatsApp Messenger (sin Firebase Blaze)

Uso: node messenger/cli.js <comando> [opciones]

Comandos:
  pair                  Emparejar WhatsApp por QR (una sola vez).
  test                  Comprobar que la sesión conecta, sin enviar nada.
  config                Mostrar la configuración activa.
  check                 Simular recordatorios sin enviar ni escribir nada.
  inspect               Resumen de perfiles, teléfonos y eventos próximos.
  sync-phones [--dry-run]  Copiar parentPhone a los apoderados vinculados.
  export-phones         Generar CSV de perfiles sin whatsappPhone.
  import-phones --file archivo.csv  Cargar números desde el CSV.
  export-events         Generar CSV de eventos sin equipo/entrenador.
  import-events --file archivo.csv  Asociar eventos a equipo/entrenador.
  notify [--dry-run]    Enviar recordatorios de partidos/entrenamientos próximos.
  digest                Enviar un resumen diario de los próximos eventos.
  send --to 987654321 --message "Texto"   Enviar un mensaje manual.

Opciones:
  --dry-run             En notify: imprime los mensajes pero no los envía.
  --name "Nombre"       Nombre a saludar en el mensaje manual.
  --file ruta.txt       En send: lee el texto desde un archivo.
`);
}

function printMessage(recipient, text) {
  console.log(`\n${'─'.repeat(64)}`);
  console.log(`PARA: ${recipient.name || '(sin nombre)'} [${recipient.role}] ${maskPhone(recipient.phone)}`);
  console.log(text);
}

function automationReady() {
  if (!config.credentialsPath || !fs.existsSync(config.credentialsPath)) {
    console.log('⚠️ Configuración pendiente: crea messenger/credentials/serviceAccount.json.');
    return false;
  }
  if (!hasSession()) {
    console.log('⚠️ Configuración pendiente: empareja WhatsApp con `node messenger/cli.js pair`.');
    return false;
  }
  return true;
}

async function collectReminders(now) {
  const [events, directory] = await Promise.all([loadUpcomingEvents(now), loadDirectory()]);
  await initState();

  const due = [];
  for (const event of events) {
    for (const hours of config.reminderHours) {
      const target = event.startsAt.getTime() - hours * HOUR_MS;
      if (now < target || now > target + REMINDER_WINDOW_MS) continue;
      if (!isWithinSendWindow(now, config.quietStart, config.quietEnd, config.timeZone)) continue;

      for (const recipient of recipientsForEvent(event, directory)) {
        const id = reminderId(event, recipient, `r${hours}`);
        if (wasSent(id)) continue;
        due.push({
          id,
          event,
          recipient,
          text: buildReminder(event, recipient, hours, config.timeZone),
          metadata: {
            eventId: event.id,
            eventKind: event.kind,
            reminderHours: hours,
            role: recipient.role,
            name: recipient.name,
            phone: recipient.phone,
          },
        });
      }
    }
  }

  return { due: due.slice(0, config.maxRecipientsPerRun), events, directory };
}

async function commandConfig() {
  console.log(JSON.stringify(publicConfig(), null, 2));
  console.log(`\nSesión de WhatsApp: ${hasSession() ? 'emparejada' : 'sin emparejar'}`);
}

async function commandTest() {
  const sock = await connect();
  const jid = sock.user?.id || '';
  const phone = jid ? maskPhone(jid.split('@')[0]) : '(sin número)';
  console.log(`✅ WhatsApp conectado correctamente como ${phone}.`);
  disconnect(sock);
}

async function commandPair() {
  console.log('Conectando con WhatsApp para emparejar el dispositivo…');
  const sock = await connect({ allowPairing: true });
  console.log('\n✅ WhatsApp emparejado. La sesión quedó guardada en messenger/session/.');
  disconnect(sock);
}

async function commandCheck(options) {
  assertFirestoreConfig();
  const now = Date.now();
  const { due, events, directory } = await collectReminders(now);
  console.log(`Eventos próximos: ${events.length} · Destinatarios con teléfono: ${profileStats(directory).withUserPhone}`);
  console.log(`Recordatorios pendientes: ${due.length} (registro: ${stateBackend()})`);
  for (const item of due) printMessage(item.recipient, item.text);
  if (!due.length) console.log('\nNo hay recordatorios pendientes en este momento.');
  if (options['dry-run']) console.log('\n(modo simulación)');
}

async function commandInspect() {
  assertFirestoreConfig();
  const [directory, events] = await Promise.all([loadDirectory(), loadUpcomingEvents()]);
  const stats = profileStats(directory);

  const roles = {};
  for (const user of directory.users) {
    const role = user.role || '(sin rol)';
    roles[role] = (roles[role] || 0) + 1;
  }

  console.log('Usuarios por rol:', roles);
  console.log('Usuarios con teléfono en users:', stats.withUserPhone);
  console.log('Jugadores con parentPhone:', stats.withParentPhone);
  console.log('Jugadores con whatsappPhone:', stats.withPlayerPhone);
  console.log('Jugadores con guardianUids:', directory.players.filter((p) => p.guardianUids?.length).length);
  console.log('Jugadores con linkedAuthId:', directory.players.filter((p) => p.linkedAuthId).length);

  console.log('\nEventos próximos y destinatarios detectados:');
  if (!events.length) console.log('  (ninguno)');
  for (const event of events) {
    const recipients = recipientsForEvent(event, directory);
    console.log(
      `  ${event.kind === 'match' ? '⚽' : '👟'} ${event.title} · ${event.dateText} ${event.timeText} · ` +
        `equipo ${event.teamId || '(sin equipo)'} · owner ${event.ownerUid || '(sin owner)'} · ` +
        `${directory.players.filter((p) => String(p.ownerUid || '') === event.ownerUid).length} jugadores del owner · ` +
        `${recipients.length} destinatario(s): ` +
        recipients.map((r) => `${r.role}/${maskPhone(r.phone)}`).join(', ')
    );
  }
}

async function commandSyncPhones(options) {
  assertFirestoreConfig();
  const dryRun = Boolean(options['dry-run']);
  const { changes, conflicts, directory } = await syncParentPhones({ dryRun });
  console.log(`${dryRun ? 'Simulación' : 'Actualizados'}: ${changes.length} apoderado(s).`);
  for (const item of changes) {
    console.log(`  ${item.name || '(sin nombre)'} → ${maskPhone(item.phone)} (${item.source})`);
  }
  if (conflicts.length) {
    console.log(`Omitidos por teléfono ambiguo: ${conflicts.length}`);
    for (const item of conflicts) {
      console.log(`  ${item.name} (${item.uid}) · números: ${item.phones.map(maskPhone).join(' / ')}`);
    }
  }
  const missing = directory.users.filter(
    (user) =>
      !normalizePhone(user.whatsappPhone || user.phoneNumber || user.phone || user.mobile)
  );
  const byRole = {};
  for (const user of missing) byRole[user.role || '(sin rol)'] = (byRole[user.role || '(sin rol)'] || 0) + 1;
  console.log('\nPerfiles sin WhatsApp después de la sincronización:', byRole);
}

async function commandExportPhones(options) {
  assertFirestoreConfig();
  const destination = String(options.file || 'data/phones-pending.csv');
  const result = await exportPhoneCsv(destination);
  console.log(`CSV generado: ${result.file}`);
  console.log(`${result.count} perfil(es) sin whatsappPhone. Rellena la columna y ejecuta import-phones.`);
}

async function commandImportPhones(options) {
  assertFirestoreConfig();
  if (typeof options.file !== 'string') throw new Error('Falta --file ruta.csv');
  const result = await importPhoneCsv(options.file);
  console.log(`Actualizados: ${result.updated} · Omitidos: ${result.skipped} · Inválidos: ${result.invalid}`);
}

async function commandExportEvents(options) {
  assertFirestoreConfig();
  const destination = String(options.file || 'data/events-pending.csv');
  const result = await exportEventsCsv(destination);
  console.log(`CSV generado: ${result.file}`);
  console.log(`${result.count} evento(s) sin teamId/ownerUid. Rellena y ejecuta import-events.`);
}

async function commandImportEvents(options) {
  assertFirestoreConfig();
  if (typeof options.file !== 'string') throw new Error('Falta --file ruta.csv');
  const result = await importEventsCsv(options.file);
  console.log(`Actualizados: ${result.updated} · Omitidos: ${result.skipped} · Inválidos: ${result.invalid}`);
}

async function commandNotify(options) {
  if (!automationReady()) return;
  assertFirestoreConfig();
  const { due } = await collectReminders(Date.now());
  if (!due.length) {
    console.log('No hay recordatorios pendientes.');
    return;
  }

  if (options['dry-run']) {
    for (const item of due) printMessage(item.recipient, item.text);
    console.log(`\nSimulación: ${due.length} mensaje(s) no enviados.`);
    return;
  }

  let sock = null;
  try {
    sock = await connect();
    let sentCount = 0;
    for (const item of due) {
      await sendText(sock, item.recipient.jid, item.text);
      await markSent(item.id, item.metadata);
      sentCount += 1;
      console.log(`✅ Enviado a ${item.recipient.name || maskPhone(item.recipient.phone)} · ${item.event.title}`);
      if (config.messageDelayMs) await sleep(config.messageDelayMs);
    }
    console.log(`\n${sentCount} mensaje(s) enviados.`);
  } finally {
    disconnect(sock);
  }
}

async function commandDigest() {
  if (!automationReady()) return;
  assertFirestoreConfig();
  const now = Date.now();
  const [events, directory] = await Promise.all([loadUpcomingEvents(now), loadDirectory()]);
  await initState();

  if (!events.length) {
    console.log('No hay eventos próximos para el resumen.');
    return;
  }

  const key = `digest:${dateKeyInTz(config.timeZone, now)}`;
  const grouped = new Map();
  for (const event of events) {
    for (const recipient of recipientsForEvent(event, directory)) {
      if (wasSent(reminderId(event, recipient, key))) continue;
      if (!grouped.has(recipient.phone)) grouped.set(recipient.phone, { recipient, events: [] });
      grouped.get(recipient.phone).events.push(event);
    }
  }

  const pending = [...grouped.values()].slice(0, config.maxRecipientsPerRun);
  if (!pending.length) {
    console.log('El resumen de hoy ya fue enviado a todos.');
    return;
  }

  let sock = null;
  try {
    sock = await connect();
    let sentCount = 0;
    for (const group of pending) {
      const text = buildDigest(group.events, group.recipient, config.timeZone, config.lookaheadHours);
      await sendText(sock, group.recipient.jid, text);
      for (const event of group.events) {
        await markSent(reminderId(event, group.recipient, key), {
          digest: key,
          eventId: event.id,
          eventKind: event.kind,
          role: group.recipient.role,
          phone: group.recipient.phone,
        });
      }
      sentCount += 1;
      console.log(`✅ Resumen enviado a ${group.recipient.name || maskPhone(group.recipient.phone)}`);
      if (config.messageDelayMs) await sleep(config.messageDelayMs);
    }
    console.log(`\n${sentCount} resumen(es) enviados.`);
  } finally {
    disconnect(sock);
  }
}

async function commandSend(options) {
  const rawTo = options.to;
  const message = options.file
    ? fs.readFileSync(path.resolve(String(options.file)), 'utf8')
    : options.message;

  if (typeof rawTo !== 'string' || !rawTo.trim()) throw new Error('Falta --to con el número de WhatsApp.');
  if (typeof message !== 'string' || !message.trim()) {
    throw new Error('Falta --message "texto" o --file ruta.txt');
  }

  const phone = normalizePhone(rawTo);
  if (!phone) throw new Error(`El número ${rawTo} no es un móvil válido (${config.countryCode}).`);

  if (config.allowedEmails.length) {
    const directory = await loadDirectory();
    const allowedPhones = new Set(
      directory.users
        .filter((user) => config.allowedEmails.includes(String(user.email || '').trim().toLowerCase()))
        .map((user) => normalizePhone(user.whatsappPhone || user.phoneNumber || user.phone || user.mobile))
        .filter(Boolean)
    );
    if (!allowedPhones.has(phone)) {
      throw new Error(
        `El número ${maskPhone(phone)} no está en la lista permitida (WHATSAPP_ALLOWED_EMAILS).`
      );
    }
  }

  const recipient = {
    phone,
    jid: `${phone}@s.whatsapp.net`,
    name: String(options.name || '').trim(),
    role: 'MANUAL',
  };

  let sock = null;
  try {
    sock = await connect();
    await sendText(sock, recipient.jid, message);
    await initState();
    await markSent(`manual:${phone}:${Date.now()}`, {
      manual: true,
      phone,
      name: recipient.name,
    });
    console.log(`✅ Mensaje enviado a ${recipient.name || maskPhone(phone)}.`);
  } finally {
    disconnect(sock);
  }
}

async function main() {
  const options = parseArgs(process.argv.slice(3));
  const command = process.argv[2] || 'help';

  switch (command) {
    case 'pair':
      return commandPair();
    case 'test':
      return commandTest();
    case 'config':
      return commandConfig();
    case 'check':
      return commandCheck(options);
    case 'inspect':
      return commandInspect();
    case 'sync-phones':
      return commandSyncPhones(options);
    case 'export-phones':
      return commandExportPhones(options);
    case 'import-phones':
      return commandImportPhones(options);
    case 'export-events':
      return commandExportEvents(options);
    case 'import-events':
      return commandImportEvents(options);
    case 'notify':
      return commandNotify(options);
    case 'digest':
      return commandDigest();
    case 'send':
      return commandSend(options);
    case 'help':
    case '--help':
    case '-h':
      return showHelp();
    default:
      throw new Error(`Comando desconocido: ${command}. Usa "help" para ver las opciones.`);
  }
}

main().catch((error) => {
  console.error(`\n❌ ${error?.message || error}`);
  process.exitCode = 1;
});
