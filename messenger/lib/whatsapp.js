import fs from 'node:fs';
import path from 'node:path';
import QRCode from 'qrcode';
import makeWASocket, {
  DisconnectReason,
  fetchLatestBaileysVersion,
  useMultiFileAuthState,
} from '@whiskeysockets/baileys';
import { config } from './config.js';

const silentLogger = {
  level: 'silent',
  trace() {},
  debug() {},
  info() {},
  warn() {},
  error() {},
  fatal() {},
  child() {
    return silentLogger;
  },
};

export function hasSession() {
  return fs.existsSync(path.join(config.sessionDir, 'creds.json'));
}

/**
 * Conecta usando la sesión guardada. Con allowPairing=true muestra el QR para
 * vincular el WhatsApp desde el celular (solo se hace una vez).
 */
const MAX_RECONNECTS = 5;

function openSocket(state, saveCreds, version, allowPairing, restarts) {
  const sock = makeWASocket({
    version,
    auth: state,
    logger: silentLogger,
    printQRInTerminal: false,
    browser: ['SportPro Messenger', 'Chrome', '1.0.0'],
    markOnlineOnConnect: false,
    syncFullHistory: false,
  });

  sock.ev.on('creds.update', saveCreds);

  return new Promise((resolve, reject) => {
    let settled = false;
    let qrShown = false;
    const timeout = setTimeout(
      () => {
        if (!settled) {
          settled = true;
          reject(new Error('Timeout esperando WhatsApp. Revisa la conexión o vuelve a emparejar.'));
        }
      },
      allowPairing ? 180000 : 60000
    );
    timeout.unref?.();

    sock.ev.on('connection.update', async (update) => {
      const { connection, lastDisconnect, qr } = update || {};

      if (qr && allowPairing && !qrShown) {
        qrShown = true;
        console.log('\nEscanea este QR con WhatsApp > Dispositivos vinculados:\n');
        console.log(await QRCode.toString(qr, { type: 'terminal', small: true }));
      }

      if (connection === 'open') {
        settled = true;
        clearTimeout(timeout);
        resolve(sock);
        return;
      }

      if (connection === 'close' && !settled) {
        const statusCode = lastDisconnect?.error?.output?.statusCode;
        settled = true;
        clearTimeout(timeout);
        disconnect(sock);

        if (statusCode === DisconnectReason.loggedOut) {
          reject(new Error('La sesión de WhatsApp caducó. Ejecuta `node messenger/cli.js pair`.'));
          return;
        }

        // 515 = restartRequired: WhatsApp pide abrir un nuevo socket, no es un error de sesión.
        if (statusCode === DisconnectReason.restartRequired && restarts < MAX_RECONNECTS) {
          console.log(`🔄 WhatsApp pidió reiniciar la conexión (${restarts + 1}/${MAX_RECONNECTS})…`);
          try {
            resolve(await openSocket(state, saveCreds, version, allowPairing, restarts + 1));
          } catch (error) {
            reject(error);
          }
          return;
        }

        reject(new Error(`WhatsApp se desconectó (código ${statusCode ?? 'desconocido'}).`));
      }
    });
  });
}

export async function connect({ allowPairing = false } = {}) {
  if (!allowPairing && !hasSession()) {
    throw new Error(
      'No hay sesión de WhatsApp emparejada. Ejecuta primero: node messenger/cli.js pair'
    );
  }

  fs.mkdirSync(config.sessionDir, { recursive: true });
  const { state, saveCreds } = await useMultiFileAuthState(config.sessionDir);
  const { version } = await fetchLatestBaileysVersion();

  return openSocket(state, saveCreds, version, allowPairing, 0);
}

export async function sendText(sock, jid, text) {
  if (!text?.trim()) return;
  await sock.sendMessage(jid, { text: text.trim() });
}

export function disconnect(sock) {
  try {
    sock?.ev?.removeAllListeners?.();
    sock?.ws?.close?.();
  } catch {
    // La desconexión es best-effort; el proceso termina de todas formas.
  }
}

export function sleep(ms) {
  return new Promise((resolve) => setTimeout(resolve, ms));
}
