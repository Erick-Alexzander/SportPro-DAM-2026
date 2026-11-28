import fs from 'node:fs';
import path from 'node:path';
import { config } from './config.js';
import { listCollection, setDocument } from './firestore.js';

const sent = new Set();
let useRemote = false;
let localFile = '';

function localPath() {
  localFile = path.join(config.stateDir, 'sent.json');
  return localFile;
}

function readLocal() {
  const file = localPath();
  try {
    const parsed = JSON.parse(fs.readFileSync(file, 'utf8'));
    for (const id of parsed.ids || []) sent.add(id);
  } catch {
    // Sin estado previo: es la primera ejecución.
  }
}

function writeLocal() {
  const file = localPath();
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, JSON.stringify({ ids: [...sent] }, null, 2), 'utf8');
}

export async function initState() {
  try {
    const documents = await listCollection(config.logCollection);
    for (const document of documents) sent.add(document.id);
    useRemote = true;
  } catch {
    useRemote = false;
    readLocal();
  }
  return { backend: useRemote ? 'Firestore' : 'archivo local', count: sent.size };
}

export function reminderId(event, recipient, key) {
  return `${event.kind}:${event.id}:${key}:${recipient.phone}`;
}

export function wasSent(id) {
  return sent.has(id);
}

export async function markSent(id, metadata = {}) {
  if (sent.has(id)) return false;
  sent.add(id);

  const record = {
    ...metadata,
    phone: metadata.phone || '',
    sentAt: new Date().toISOString(),
  };

  if (useRemote) {
    await setDocument(config.logCollection, id, record);
  } else {
    writeLocal();
  }
  return true;
}

export function stateBackend() {
  return useRemote ? 'Firestore' : 'archivo local';
}
