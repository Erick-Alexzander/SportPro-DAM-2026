import { JWT } from 'google-auth-library';
import { assertFirestoreConfig, config } from './config.js';

const API = 'https://firestore.googleapis.com/v1';
let cachedToken = null;

async function accessToken() {
  assertFirestoreConfig();
  if (cachedToken) return cachedToken;

  const client = new JWT({
    keyFile: config.credentialsPath,
    scopes: ['https://www.googleapis.com/auth/datastore'],
  });
  const response = await client.getAccessToken();
  if (!response.token) throw new Error('No se pudo obtener un token de acceso para Firestore.');
  cachedToken = response.token;
  return cachedToken;
}

function toValue(value) {
  if (value === null || value === undefined) return { nullValue: null };
  if (typeof value === 'string') return { stringValue: value };
  if (typeof value === 'boolean') return { booleanValue: value };
  if (typeof value === 'number') {
    return Number.isInteger(value) ? { integerValue: String(value) } : { doubleValue: value };
  }
  if (value instanceof Date) return { timestampValue: value.toISOString() };
  if (Array.isArray(value)) return { arrayValue: { values: value.map(toValue) } };
  if (typeof value === 'object') return { mapValue: { fields: toFields(value) } };
  return { stringValue: String(value) };
}

function toFields(object) {
  const fields = {};
  for (const [key, value] of Object.entries(object)) fields[key] = toValue(value);
  return fields;
}

function fromValue(value) {
  if (!value || typeof value !== 'object') return null;
  if ('stringValue' in value) return value.stringValue;
  if ('integerValue' in value) return Number(value.integerValue);
  if ('doubleValue' in value) return Number(value.doubleValue);
  if ('booleanValue' in value) return value.booleanValue;
  if ('nullValue' in value) return null;
  if ('timestampValue' in value) return value.timestampValue;
  if ('arrayValue' in value) return (value.arrayValue.values || []).map(fromValue);
  if ('mapValue' in value) return fromDocument(value.mapValue.fields || {}, '');
  return null;
}

function fromDocument(fields, name) {
  const record = {};
  for (const [key, value] of Object.entries(fields || {})) record[key] = fromValue(value);
  if (name) record.id = name.split('/').pop();
  return record;
}

function documentsUrl(collection) {
  return `${API}/projects/${config.projectId}/databases/(default)/documents/${collection}`;
}

async function request(url, options = {}) {
  const token = await accessToken();
  const response = await fetch(url, {
    ...options,
    headers: {
      Authorization: `Bearer ${token}`,
      'Content-Type': 'application/json',
      ...(options.headers || {}),
    },
  });

  if (!response.ok) {
    const body = await response.text();
    throw new Error(`Firestore ${response.status}: ${body.slice(0, 400)}`);
  }
  return response.json();
}

/** Descubre las colecciones disponibles en la base de datos. */
export async function listCollectionIds() {
  const data = await request(
    `${API}/projects/${config.projectId}/databases/(default)/documents:listCollectionIds`,
    { method: 'POST', body: JSON.stringify({}) }
  );
  return data.collectionIds || [];
}

/** Lista todos los documentos de una colección (compatible con el plan Spark). */
export async function listCollection(collection, pageSize = 1000) {
  const documents = [];
  let pageToken = '';

  do {
    const params = new URLSearchParams({ pageSize: String(pageSize) });
    if (pageToken) params.set('pageToken', pageToken);
    const data = await request(`${documentsUrl(collection)}?${params}`);
    for (const document of data.documents || []) {
      documents.push(fromDocument(document.fields || {}, document.name || ''));
    }
    pageToken = data.nextPageToken || '';
  } while (pageToken);

  return documents;
}

/** Crea o actualiza un documento con ID determinista. */
export async function setDocument(collection, documentId, values) {
  const params = new URLSearchParams();
  for (const key of Object.keys(values)) params.append('updateMask.fieldPaths', key);
  const url = `${documentsUrl(collection)}/${encodeURIComponent(documentId)}?${params}`;
  return request(url, {
    method: 'PATCH',
    body: JSON.stringify({ fields: toFields(values) }),
  });
}
