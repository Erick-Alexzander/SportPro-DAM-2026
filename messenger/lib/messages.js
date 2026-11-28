import { formatEventDate, relativeLabel } from './datetime.js';

const HEADER = '🏟️ *SportPro · Aviso de la academia*';
const FOOTER = '_Mensaje automático. Ante cualquier cambio, contacta con tu entrenador._';

const OPENING = {
  match: {
    TRAINER: 'Tienes un partido programado',
    PARENT: 'El partido de tu jugador/a está programado',
    PLAYER: 'Tu partido está programado',
  },
  training: {
    TRAINER: 'Tienes un entrenamiento programado',
    PARENT: 'El entrenamiento de tu jugador/a está programado',
    PLAYER: 'Tu entrenamiento está programado',
  },
};

function greeting(recipient) {
  const name = String(recipient.name || '').trim();
  return name && name !== 'Entrenador/a' ? `Hola, ${name}:` : 'Hola:';
}

export function buildReminder(event, recipient, reminderHours, tz) {
  const icon = event.kind === 'match' ? '⚽' : '👟';
  const label = event.kind === 'match' ? 'partido' : 'entrenamiento';
  const opening = OPENING[event.kind]?.[recipient.role] || `Tu ${label} está programado`;
  const when = relativeLabel(event.startsAt, tz);
  const date = formatEventDate(event.startsAt, tz);

  return [
    HEADER,
    '',
    `${greeting(recipient)} ${opening} *${when}*.`,
    '',
    `${icon} *${event.title}*`,
    `🗓️ ${date} · 🕐 ${event.timeText}`,
    ...event.lines,
    '',
    `Te avisamos con ${reminderHours} ${reminderHours === 1 ? 'hora' : 'horas'} de anticipación.`,
    FOOTER,
  ].join('\n');
}

export function buildDigest(events, recipient, tz, hours) {
  if (!events.length) return '';

  const lines = events.map((event) => {
    const icon = event.kind === 'match' ? '⚽' : '👟';
    const when = relativeLabel(event.startsAt, tz);
    return `${icon} *${event.title}* · ${when} ${event.timeText}\n   ${event.dateText}`;
  });

  return [
    HEADER,
    '',
    `${greeting(recipient)} este es el resumen de los próximos ${hours} horas:`,
    '',
    ...lines,
    '',
    FOOTER,
  ].join('\n');
}
