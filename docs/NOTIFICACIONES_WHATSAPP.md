# Notificaciones de SportPro por WhatsApp (sin Firebase Blaze)

## Por qué funciona sin costo

| Opción | Problema |
| --- | --- |
| Cloud Functions / Scheduler de Firebase | Exigen plan **Blaze** para desplegarse. |
| WhatsApp Cloud API de Meta | Cobro por conversación y requiere negocio verificado. |
| FCM | Es gratis, pero solo notifica dentro de la app, no a WhatsApp. |

La solución de este repositorio corre **en la máquina local**:

- Lee datos de Firestore mediante la **REST API** con una cuenta de servicio (plan Spark, sin Blaze).
- Envía mensajes con **Baileys** (WhatsApp Web emparejado por QR). No hay costo por mensaje.
- Usa dos tareas locales programadas de OpenCode para ejecutar los recordatorios.
- Registra cada aviso en Firestore para **no duplicar** mensajes si se ejecuta varias veces.

> ⚠️ Baileys usa el cliente unofficial de WhatsApp Web. Para un proyecto académico está bien,
> pero en producción usa la API oficial de Meta: el envío masivo automatizado puede provocar
> bloqueos temporales de la cuenta. Por eso hay límites de seguridad configurables.

---

## 1. Instalación (una vez)

```powershell
cd messenger
npm install
copy .env.example .env
```

### 1.1 Cuenta de servicio de Firebase

1. Firebase Console → **Project settings** → **Service accounts**.
2. **Generate new private key** → descarga un `.json`.
3. Guárdalo como `messenger/credentials/serviceAccount.json`.

Ese archivo **no se sube a git** (ya está en `messenger/.gitignore`). La cuenta de servicio
lee/escribe Firestore sin depender de las reglas del cliente; dale solo el rol
**Cloud Datastore User** si quieres limitar privilegios.

### 1.2 Emparejar WhatsApp

```powershell
node messenger/cli.js pair
```

Aparece un QR en la terminal. En el celular: **WhatsApp → Dispositivos vinculados →
Vincular un dispositivo** y escanea. La sesión queda en `messenger/session/` (también ignorada por git).

### 1.3 Verificar

```powershell
node messenger/cli.js config
node messenger/cli.js inspect
node messenger/cli.js check
```

`inspect` muestra cuántos perfiles tienen teléfono y cuántos destinatarios se detectan por evento.
`check` no envía nada: muestra los recordatorios que se enviarían ahora.

Estado actual del proyecto (`inspect`): hay 39 usuarios (10 entrenadores, 10 apoderados,
19 jugadores) y **5 ya tienen `whatsappPhone`** (2 apoderados copiados por `sync-phones` y
3 importados del CSV). Los otros 34 perfiles siguen en `data/phones-pending.csv`.

Los entrenamientos sí tienen `teamId` y `ownerUid` (se corrigió un bug al normalizarlos),
pero ahora mismo el modo prueba (sección 2.2) manda todos los avisos a los tres usuarios
elegidos: `j@gmail.com`, `bruno@gmail.com` y `coz@gmail.com`. El 28/11 se validó el flujo con
`trainings/prueba-notif-1600` (dejado a las 18:00): `check` detectó 3 avisos, `notify` los envió
y un segundo `notify` confirmó que no quedaban pendientes.

Para completar más destinatarios, rellena más filas del CSV y vuelve a ejecutar
`import-phones`. Para eventos sin equipo/entrenador existe `export-events` / `import-events`.

---

## 2. Campos que se leen de Firestore

La app ya guarda parte de esta información. El messenger la consume así:

| Documento | Campo | Uso |
| --- | --- | --- |
| `users/{uid}` | `firstName`, `lastName`, `role` | Nombre y rol del destinatario. |
| `users/{uid}` | `whatsappPhone` (o `phoneNumber`, `phone`, `mobile`) | WhatsApp del entrenador / apoderado / jugador. |
| `users/{uid}` | `whatsappOptIn: false` | Excluye a la persona de todos los avisos. |
| `players/{id}` | `teamId`, `ownerUid`, `fullName` | Para encontrar a quién avisar según el equipo del evento. |
| `players/{id}` | `guardianUids[]` | Uids de los apoderados vinculados. |
| `players/{id}` | `parentPhone` | Fallback para el apoderado si su `users/{uid}` no tiene teléfono. |
| `players/{id}` | `linkedAuthId` | UID de la cuenta del jugador, para buscar su teléfono. |
| `players/{id}` | `whatsappPhone` | Fallback para el jugador. |
| `matches/{id}` | `date`, `time`, `rival`, `stadium`, `category`, `isHome`, `status`, `teamId`, `ownerUid` | Partido. |
| `trainings/{id}` | `date`, `startTime`, `title`, `objective`, `durationMinutes`, `status`, `teamId`, `ownerUid` | Entrenamiento. |

Formatos de fecha admitidos: `d/M/yyyy`, `yyyy-MM-dd`, ISO y los textos relativos
`hoy` / `mañana` / `ayer` que usa el dashboard. La hora se interpreta en `TZ` (Por defecto `America/Lima`).

Si un entrenador o jugador aún no tiene teléfono en su documento `users/{uid}`, puedes agregarlo
manualmente en Firestore con el campo `whatsappPhone` (por ejemplo `"987654321"`).
Los apoderados ya funcionan con `players.parentPhone`.

---

## 2.1 Completar `whatsappPhone` en los perfiles

El proyecto no tenía teléfonos en `users`; solo `players.parentPhone` y `players.emergencyPhone`.
Para no inventar datos:

```powershell
node messenger/cli.js sync-phones --dry-run   # ve qué copias se harían
node messenger/cli.js sync-phones             # copia parentPhone a apoderados vinculados
node messenger/cli.js export-phones           # genera data/phones-pending.csv
```

El CSV tiene las columnas `uid,role,firstName,lastName,email,whatsappPhone`. Rellena solo
`whatsappPhone` con el móvil (por ejemplo `987654321` o `+51 987 654 321`) y ejecuta:

```powershell
node messenger/cli.js import-phones --file data/phones-pending.csv
```

Los números ambiguos (un apoderado con dos teléfonos distintos en sus jugadores) se omiten
a propósito y deben resolverse en el CSV.

---

## 2.2 Modo prueba: solo tres usuarios

En `messenger/.env` quedó activo:

```env
WHATSAPP_ALLOWED_EMAILS=j@gmail.com,bruno@gmail.com,coz@gmail.com
```

Con esa línea el Messenger **ignora las relaciones equipo/jugador** y envía cada evento
solo a esos tres perfiles, tomando el rol desde Firestore (`PARENT`, `PLAYER` y `TRAINER`).
Ningún otro número recibe avisos, aunque tenga `whatsappPhone` guardado. El envío manual
(`send`) también rechaza números que no estén en la lista.

Teléfonos fijados en sus perfiles: `j@gmail.com` → `519***630`, `bruno@gmail.com` → `519***254`
y `coz@gmail.com` → `519***515`.

Para volver al modo normal de equipos, deja la variable vacía:

```env
WHATSAPP_ALLOWED_EMAILS=
```

---

## 2.3 Al crear una nueva cuenta

1. Registra al usuario en la app con rol `TRAINER`, `PARENT` o `PLAYER`. Eso crea
   `users/{uid}` con `firstName`, `lastName`, `email` y `role`.
2. Agrega `whatsappPhone` en ese documento (en Firebase Console o con el CSV de la sección 2.1).
   Formatos aceptados: `987654321`, `+51 987 654 321` o `51987654321`.
3. En modo prueba, agrega el correo a `WHATSAPP_ALLOWED_EMAILS` en `messenger/.env`.
   Si no está en esa lista, se ignora aunque tenga teléfono guardado.
4. Verifica con `node messenger/cli.js inspect` y `node messenger/cli.js check`.

Para dejar de notificar a alguien: pon `whatsappOptIn: false` en su perfil o quita el correo
de la lista permitida.

## 2.4 Cómo probar un recordatorio automático

El aviso se dispara cuando la hora actual cae en la ventana:

```text
inicio - N horas  ≤  ahora  ≤  inicio - N horas + 1 hora
```

Por tanto:

| Recordatorio | El evento debe empezar entre |
| --- | --- |
| 24 h antes | 23 h y 24 h después de ahora |
| 2 h antes | 1 h y 2 h después de ahora |

Ejemplo: para un evento a las 16:00, la ventana del aviso de 2 h cerró a las 15:00.
Para probar en ese momento hay que usar las 17:00 o 18:00. Por eso el evento de prueba
`trainings/prueba-notif-1600` se dejó a las **18:00** y se enviaron los 3 avisos correctamente.

Secuencia de prueba:

```powershell
node messenger/cli.js inspect
node messenger/cli.js check
node messenger/cli.js notify --dry-run
node messenger/cli.js notify
node messenger/cli.js notify   # debe decir "No hay recordatorios pendientes"
```

Usa `status: Programado`. Se ignoran `Finalizado`, `Cancelado`, `Cancelada` y `En vivo`.

---

## 3. Comandos

```powershell
# Emparejar / comprobar
node messenger/cli.js pair
node messenger/cli.js check

# Recordatorios (24 h y 2 h antes por defecto)
node messenger/cli.js notify --dry-run
node messenger/cli.js notify

# Resumen diario de los próximos eventos
node messenger/cli.js digest

# Mensaje manual (lo puedo ejecutar yo cuando me lo pidas)
node messenger/cli.js send --to 987654321 --name "Ana" --message "El partido se adelanta a las 5 pm"
```

Los eventos con estado `Finalizado`, `En vivo` o `Cancelado` se ignoran. Los envíos solo
ocurren entre `QUIET_START` y `QUIET_END` y se limitan a `MAX_RECIPIENTS_PER_RUN`.

---

## 4. Tareas automáticas ya creadas

| Tarea | Horario | Acción |
| --- | --- | --- |
| `SportPro · Recordatorios WhatsApp` | Cada 30 min, 07:00–21:00 (America/Lima) | `node messenger/cli.js notify` |
| `SportPro · Resumen diario WhatsApp` | 08:00 (America/Lima) | `node messenger/cli.js digest` |

Mientras no estén configuradas la cuenta de servicio y la sesión, las tareas solo imprimen
una advertencia y no envían nada. Puedes pausarlas/reanudarlas diciéndomelo en el chat.

---

## 5. Seguridad y privacidad

- Nunca subas `messenger/.env`, `messenger/credentials/` ni `messenger/session/`.
- Respeta `whatsappOptIn: false`: esa persona deja de recibir avisos.
- El registro `whatsappNotifications/{id}` evita enviar el mismo recordatorio dos veces.
- Si cambias los horarios de recordatorio en `.env`, usa un nombre de clave distinto para no
  colisionar con el registro anterior (por ejemplo `REMINDER_HOURS=24,3`).

## 6. Problemas comunes

| Síntoma | Solución |
| --- | --- |
| `No se encontró la cuenta de servicio` | Revisa `GOOGLE_APPLICATION_CREDENTIALS` en `messenger/.env`. |
| `No hay sesión de WhatsApp emparejada` | Ejecuta `node messenger/cli.js pair`. |
| `La sesión de WhatsApp caducó` | Vuelve a emparejar; WhatsApp cierra sesiones inactivas. |
| `WhatsApp se desconectó (código 515)` | Es normal: WhatsApp pide reiniciar el socket. El Messenger reconecta automáticamente hasta 5 veces. |
| `Firestore 403` | La cuenta de servicio necesita acceso a Firestore en ese proyecto. |
| No aparece ningún destinatario | En modo prueba revisa `WHATSAPP_ALLOWED_EMAILS`; en modo normal revisa `teamId`/`ownerUid` y los teléfonos. Ejecuta `node messenger/cli.js inspect`. |
| Perfiles sin teléfono | Agrega `whatsappPhone` a `users/{uid}` para entrenadores y jugadores; los apoderados pueden usar `players.parentPhone`. |
