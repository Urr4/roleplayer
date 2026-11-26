# Roleplayer — GM Toolbox

A set of tools to help a pen & paper game master with mundane tasks: managing
sessions/players/characters (with PDF character sheets), tracking initiative
order in combat, and quickly generating/saving NPCs.

- **Backend**: Java 21 / Spring Boot, hexagonal architecture, SQLite (via JPA)
  for structured data, plain files on the NAS for character-sheet PDFs, recordings and transcripts.
- **Frontend**: React + TypeScript + Vite + MUI, built and embedded into the
  same Spring Boot jar (single container, no separate frontend service),
  styled as a whimsical "tavern notice board".
- **Deployment**: Docker Swarm on a Raspberry Pi cluster, data persisted on a
  Synology NAS via NFS bind mounts.

## Tabs

1. **Session** — create/select the active session; manage its players and
   characters (global roster, importable across sessions); upload character
   sheets as PDFs and view them embedded in the browser. Also records audio
   for the active session (file upload, phone microphone, or a Discord voice
   channel) and shows a live, speaker-labeled German transcript — see
   [Audio recording & transcription](#audio-recording--transcription) below.
2. **Initiative Tracker** — drag-and-drop sortable list of the active
   session's characters; uncheck a character to grey it out (knocked
   out/inactive). Order and checked-state are stored only in a browser
   cookie — they're intentionally volatile and never saved server-side.
3. **NPC Helper** — create NPCs (name, motive, status, mood) by hand or roll
   them randomly (per-field dice buttons or the big "Random NPC" button); save
   NPCs into the active session, or import ones created in another session.

## Audio recording & transcription

Click the record button next to the active session (Session tab) to open a
dialog with three sources:

- **Upload File** — pick an audio file (mp3/wav/m4a/ogg/flac/webm/aac); it's
  stored as a file and transcribed immediately.
- **Microphone** — records continuously from the browser; shows **Pause
  Recording**/**Continue Recording** and **Stop Recording** controls next to
  the session while active. Audio is flushed to disk every 5 minutes (and on
  pause/stop), and transcribed incrementally as it comes in. Browsers only
  expose the microphone API (`getUserMedia`) in a "secure context" — so open
  the app via **`https://pi1:3502`** (self-signed certificate, see the checklist in
  `docker-compose.yml`; accept the
  one-time browser warning) - plain `http://pi1:3002` automatically
  redirects there.
- **Discord** — give a voice channel ID; a Discord bot joins that channel and
  records it the same way, using real Discord usernames as speaker labels
  (no diarization needed, since Discord already separates audio per user).

Opening a session shows its transcript, updating live (via Server-Sent
Events) while a recording is in progress. Audio and transcript files are both
stored as files under `objects/{session name}/{yyyy-MM-dd}/{start}--{end}`.

Transcription is done by **WhisperX** (free, open-source, German-optimized)
running on a separate GPU machine — see the
[`whisperx-server`](https://github.com/Urr4/whisperx-server) repo for that
service, and [`docs/discord-bot-setup.md`](docs/discord-bot-setup.md) for the
Discord bot (including an important ARM64/Raspberry Pi native-library caveat
for voice support).

## Prerequisites

- A Raspberry Pi acting as a Docker Swarm manager (see `../taster` and
  `../mealplaner` for sibling projects using the same cluster).
- A Synology NAS reachable from the Pi with an NFS export configured (the
  same share already used by `mealplaner`/`taster`, typically
  `/volume1/cloudstorage`).
- A separate GPU machine (e.g. "Stefans-PC", already used for Ollama by
  `../mealplaner`) running the [`whisperx-server`](https://github.com/Urr4/whisperx-server)
  transcription service — it needs to exist and be reachable; see that
  repo for setup instructions. Set `ASR_URL` to point at it (defaults to
  `http://Stefans-PC:9090`). If that machine is temporarily unreachable
  (e.g. turned off) when a file is uploaded, the audio is still stored
  safely and the recording is automatically retranscribed in the
  background once the service becomes reachable again — no re-upload
  needed.
- Optionally, a free Discord bot token for Discord voice recording — see
  [`docs/discord-bot-setup.md`](docs/discord-bot-setup.md). Set
  `DISCORD_BOT_TOKEN`; leave it unset to disable Discord recording entirely.

## Synology NAS folder

All persistent data lives in one folder on the NAS (under the NFS export that
is mounted at `/volume1/cloudstorage` on the Pi):

`/volume1/cloudstorage/docker-swarm-data/roleplayer`

| Content | Purpose |
| --- | --- |
| `roleplayer.db` | SQLite database — sessions, players, characters, NPCs |
| `objects/` | Character-sheet PDFs, recordings and transcripts as plain files |
| `tls/` | Self-signed certificate (`cert.pem`, `key.pem`) for HTTPS |

Back up this single folder (e.g. Synology snapshots / Hyper Backup).

## Deployment

Every push to `main` builds an ARM64 image via GitHub Actions
(`.github/workflows/docker.yml`) and pushes it to
`ghcr.io/urr4/roleplayer:latest`. **Shepherd** on the Pi (stack in the
`shepherd-bootstrap` repo) notices the new image and updates the
service automatically — no build or redeploy on the Pi.

First-time setup on the Pi (NFS mount, data folder, TLS certificate, secrets
file `~/secrets/roleplayer.env`, `docker stack deploy`) is described in the
checklist at the top of `docker-compose.yml`. The full-cluster recovery script
lives in the `shepherd-bootstrap` repo.

Rollback to an older version:
`docker service update --image ghcr.io/urr4/roleplayer:sha-<commit> roleplayer_app`
(pause Shepherd first, otherwise it switches back to `latest`).

## Where it's running

- App: `https://pi1:3502` (`http://pi1:3002` redirects here automatically)

## Useful commands

```bash
docker stack ps roleplayer              # service status
docker service logs roleplayer_app      # app logs
```

## Local development

### Quickest: stub mode, no external services

```bash
./run-local.sh
```

Starts the backend under the `local` Spring profile (in-memory stub
repositories instead of SQLite, in-memory object store instead of files — see
`application-local.properties` and `adapter/memory/`) and the Vite frontend
dev server together. No Docker or SQLite file needed — just open
http://localhost:5173. All data is volatile and reset whenever you stop it,
which is exactly the point: a zero-setup sandbox for UI/API iteration.
Press Ctrl+C to stop both.

### Full stack (real SQLite + file storage)

Backend (serves API on port 3002 by default):

```bash
./gradlew bootRun
```

Writes to a local `./data/roleplayer.db` SQLite file and stores PDFs,
recordings and transcripts below `./data/objects/` (override with `STORAGE_DIR`).

Frontend (Vite dev server with API proxy to the backend):

```bash
cd frontend
npm install
npm run dev
```

Full production build (builds the frontend and embeds it into the jar):

```bash
./gradlew build
```
