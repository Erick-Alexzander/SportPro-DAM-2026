import fs from 'node:fs';
import path from 'node:path';
import { listCollection, setDocument } from './firestore.js';
import { config, MESSENGER_DIR } from './config.js';
import { csvCell, parseCsv } from './csv.js';
import { parseEventDateTime } from './datetime.js';

const SKIP_STATUSES = ['Finalizado', 'Cancelado', 'Cancelada', 'En vivo'];

function common(event, fields) {
  const source = event.raw || event;
  return {
    ...event,
    ownerUid: String(source.ownerUid || ''),
    teamId: String(source.teamId || ''),
    status: String(source.status || ''),
    ...fields,
  };
}

function normalizeMatch(raw, tz) {
  const startsAt = parseEventDateTime(raw.date, raw.time, tz);
  if (!startsAt) return null;
  const rival = String(raw.rival || 'equipo rival');
  const side = raw.isHome === false ? 'Visitante' : 'Local';
  return common(
    { kind: 'match', id: raw.id, raw },
    {
      startsAt,
      dateText: String(raw.date || ''),
      timeText: String(raw.time || ''),
      title: `Partido vs ${rival}`,
      lines: [
        `🆚 ${side} vs ${rival}`,
        `📍 ${String(raw.stadium || '').trim() || 'Por confirmar'}`,
        raw.category ? `🏅 Categoría ${raw.category}` : '',
      ].filter(Boolean),
    }
  );
}

function normalizeTraining(raw, tz) {
  const startsAt = parseEventDateTime(raw.date, raw.startTime, tz);
  if (!startsAt) return null;
  return common(
    { kind: 'training', id: raw.id, raw },
    {
      startsAt,
      dateText: String(raw.date || ''),
      timeText: String(raw.startTime || ''),
      title: String(raw.title || '').trim() || 'Entrenamiento',
      lines: [
        raw.objective ? `🎯 ${String(raw.objective).trim()}` : '',
        raw.durationMinutes ? `⏱️ ${raw.durationMinutes} minutos` : '',
        raw.category ? `🏅 Categoría ${raw.category}` : '',
      ].filter(Boolean),
    }
  );
}

/** Devuelve partidos y entrenamientos programados dentro del horizonte configurado. */
export async function loadUpcomingEvents(now = Date.now()) {
  const [matches, trainings] = await Promise.all([
    listCollection('matches'),
    listCollection('trainings'),
  ]);

  const horizon = now + config.lookaheadHours * 60 * 60 * 1000;
  const events = [
    ...matches.map((raw) => normalizeMatch(raw, config.timeZone)),
    ...trainings.map((raw) => normalizeTraining(raw, config.timeZone)),
  ]
    .filter(Boolean)
    .filter((event) => !SKIP_STATUSES.includes(event.status))
    .filter((event) => event.startsAt.getTime() >= now - 10 * 60 * 1000)
    .filter((event) => event.startsAt.getTime() <= horizon)
    .sort((a, b) => a.startsAt.getTime() - b.startsAt.getTime());

  return events;
}

const EVENT_COLLECTIONS = { match: 'matches', training: 'trainings' };

/** Exporta los eventos sin teamId/ownerUid para poder completarlos en CSV. */
export async function exportEventsCsv(destination) {
  const [matches, trainings] = await Promise.all([
    listCollection('matches'),
    listCollection('trainings'),
  ]);
  const events = [
    ...matches.map((raw) => ({ kind: 'match', raw })),
    ...trainings.map((raw) => ({ kind: 'training', raw })),
  ].filter(({ raw }) => !String(raw.teamId || '').trim() || !String(raw.ownerUid || '').trim());

  const lines = [
    ['id', 'kind', 'title', 'date', 'time', 'teamId', 'ownerUid'],
    ...events.map(({ kind, raw }) => [
      raw.id,
      kind,
      kind === 'match' ? `Partido vs ${raw.rival || ''}` : raw.title || '',
      raw.date || '',
      raw.time || raw.startTime || '',
      raw.teamId || '',
      raw.ownerUid || '',
    ]),
  ];

  const file = path.resolve(MESSENGER_DIR, destination);
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(
    file,
    `\uFEFF${lines.map((line) => line.map(csvCell).join(',')).join('\r\n')}\r\n`,
    'utf8'
  );
  return { file, count: events.length };
}

/** Aplica teamId/ownerUid desde un CSV con columnas id, kind, teamId, ownerUid. */
export async function importEventsCsv(source) {
  const records = parseCsv(fs.readFileSync(path.resolve(source), 'utf8'));
  const results = { updated: 0, skipped: 0, invalid: 0 };

  for (const record of records) {
    const id = String(record.id || '').trim();
    const kind = String(record.kind || '').trim();
    const collection = EVENT_COLLECTIONS[kind];
    if (!id || !collection) {
      results.invalid += 1;
      continue;
    }

    const values = {};
    if (String(record.teamId || '').trim()) values.teamId = String(record.teamId).trim();
    if (String(record.ownerUid || '').trim()) values.ownerUid = String(record.ownerUid).trim();
    if (!Object.keys(values).length) {
      results.skipped += 1;
      continue;
    }

    await setDocument(collection, id, values);
    results.updated += 1;
  }

  return results;
}
