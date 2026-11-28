#!/usr/bin/env node
/** Diagnóstico: finds phone-like values across Firestore without printing secrets. */
import { listCollection, listCollectionIds } from '../lib/firestore.js';

const PHONE = /(?<!\d)9\d{8}(?!\d)/g;

function walk(value, pathName, hits) {
  if (value === null || value === undefined) return;
  if (typeof value === 'string') {
    const matches = value.match(PHONE);
    if (matches && /(phone|tel|cel|mobile|whatsapp)/i.test(pathName)) {
      hits.push({ field: pathName, phones: [...new Set(matches)] });
    }
    return;
  }
  if (Array.isArray(value)) {
    value.forEach((item) => walk(item, pathName, hits));
    return;
  }
  if (typeof value === 'object') {
    for (const [key, child] of Object.entries(value)) walk(child, `${pathName}.${key}`, hits);
  }
}

const collections = await listCollectionIds();
console.log('Colecciones:', collections.join(', '));

for (const collection of collections) {
  const documents = await listCollection(collection);
  const summary = new Map();

  for (const document of documents) {
    const hits = [];
    walk(document, collection, hits);
    if (!hits.length) continue;
    for (const hit of hits) {
      const key = hit.field.replace(/\[\d+\]/g, '');
      const current = summary.get(key) || { documents: 0, phones: new Set() };
      current.documents += 1;
      hit.phones.forEach((phone) => current.phones.add(`${phone.slice(0, 3)}***${phone.slice(-3)}`));
      summary.set(key, current);
    }
  }

  if (summary.size) {
    console.log(`\n${collection} (${documents.length} docs):`);
    for (const [field, data] of summary) {
      console.log(`  ${field}: ${data.documents} doc(s) · ${[...data.phones].join(', ')}`);
    }
  }
}
