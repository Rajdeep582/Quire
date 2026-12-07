# 02 — Information Architecture, Navigation Map, Key Flows

Status: **Draft** · Date: 2026-12-07

## 1. Information architecture

```mermaid
graph TD
  App --> Home
  App --> Tasks
  App --> Calendar
  App --> Notes
  App --> Diary
  Home --> Search
  Home --> Alarms
  Home --> AccountSheet[Account & Settings sheet]
  AccountSheet --> Settings
  Settings --> Appearance[Appearance: theme, dynamic colour opt-in]
  Settings --> Defaults[Defaults: reminder, delivery mode, week start, date/time format]
  Settings --> Notif[Notifications & Reliability Check]
  Settings --> DiarySec[Diary security: lock timeout, passphrase, recovery key]
  Settings --> AI[AI: features on/off + disclosure]
  Settings --> Account[Account: sync status, export, sign out, delete]
  Settings --> About[About & licences]
  Tasks --> TaskDetail
  Calendar --> EventDetail --> EventEditor
  Notes --> NoteEditor
  Diary --> DiaryLock --> DiaryHome --> EntryEditor
  DiaryHome --> EntryReader
  Alarms --> AlarmEditor
```

## 2. Navigation map and deep links

| Destination | Route / deep link | Entry points |
|---|---|---|
| Home | `app://home` | Launch, bottom bar, shortcut "Today" |
| Tasks (filter) | `app://tasks?filter=` | Bottom bar, "Needs a date" card |
| Task detail | `app://task/{id}` | Any task row, notification Open, search |
| Calendar | `app://calendar?view=&date=` | Bottom bar, week strip date, next event card |
| Event detail | `app://event/{id}?occurrence=` | Event cards, notification Open |
| Notes / Note | `app://notes`, `app://note/{id}` | Bottom bar, mentions, search |
| Diary | `app://diary` (always via lock) | Bottom bar only (no external deep links into entries) |
| Alarms / Alarm | `app://alarms`, `app://alarm/{id}` | Home top bar, alarm notification |
| Alarm ring | full-screen intent activity | System at fire time |
| Search | `app://search` | Home top bar |
| Settings / Reliability | `app://settings`, `app://settings/reliability` | Account sheet, permission notifications |
| Quick capture | sheet over current screen | FAB, shortcuts, share target |

Rules: features never import each other; navigation via keys in `core:navigation`. Predictive back everywhere. Diary state cleared from back stack on lock.

## 3. Key flows

### 3.1 First launch and onboarding
```mermaid
flowchart TD
  A[Launch] --> B[Welcome: 3 calm slides, skippable]
  B --> C[Sign in: Google or email]
  C -->|new account| D[Defaults: theme, week start, default reminder mode]
  C -->|existing account| R[Restore from cloud with progress] --> S[Reschedule reminders] --> H
  D --> E[Permissions rationale: notifications, alarms & reminders, full-screen]
  E --> H[Home: designed empty state + 'Add your first task']
```

### 3.2 Universal quick capture
```mermaid
flowchart TD
  A[FAB / shortcut / share] --> B[Capture sheet: single input + type chips]
  B --> C[Deterministic parser live preview: type, date, time, repeat, reminders]
  C -->|ambiguous + AI enabled| D[AI parse via Edge Function] --> E
  C -->|clear or AI off| E[Preview chips editable]
  E --> F[Save: Room write + outbox in one transaction] --> G[Snackbar with Undo + Open]
```

### 3.3 Task lifecycle
```mermaid
stateDiagram-v2
  [*] --> Unscheduled: created without date
  [*] --> Scheduled: created with date
  Unscheduled --> Scheduled: set date
  Scheduled --> Unscheduled: clear date
  Scheduled --> Overdue: time passes
  Overdue --> Scheduled: reschedule
  Scheduled --> Done: complete
  Overdue --> Done: complete
  Unscheduled --> Done: complete
  Done --> Scheduled: undo
  Done --> NextOccurrence: repeat rule
  NextOccurrence --> Scheduled
  Scheduled --> Deleted: delete (undo 5 s, tombstone synced)
```

### 3.4 Event with recurrence and reminders
```mermaid
flowchart TD
  A[New event] --> B[Title, start/end, TZ, all-day]
  B --> C[Repeat: preset or custom RRULE]
  C --> D[Reminders: presets/custom, mode per reminder]
  D --> E[Save] --> F[ReminderScheduler.reconcile: next occurrences in rolling window]
  G[Edit occurrence] --> H{Scope}
  H -->|This| I[Override row keyed by original start]
  H -->|This & following| J[Split series: UNTIL on old, new series with deterministic ID]
  H -->|All| K[Update master; keep overrides]
  I & J & K --> F
```

### 3.5 Alarm ring
```mermaid
sequenceDiagram
  participant AM as AlarmManager (setAlarmClock)
  participant R as AlarmReceiver
  participant S as RingingService (FGS)
  participant UI as AlarmRingScreen
  AM->>R: fire at exact time (Doze-exempt)
  R->>S: start foreground, alarm audio stream, vibration
  S->>UI: full-screen intent (if allowed) else heads-up + ongoing
  UI->>S: Snooze -> reschedule +N min
  UI->>S: Dismiss -> stop, mark fired, schedule next repeat
  S->>R: reconcile next occurrence
```

### 3.6 Diary setup, unlock, write
```mermaid
flowchart TD
  A[Open Diary first time] --> B[Explain privacy in plain words]
  B --> C[Create passphrase + strength meter]
  C --> D[Show recovery key once; user confirms saved]
  D --> E[Generate DEK; wrap with Argon2id key + recovery key + Keystore key]
  E --> F[Diary home]
  G[Open Diary later] --> H{Unlocked recently?}
  H -->|no| I[Biometric / device PIN] --> F
  I -->|keys lost on this device| J[Enter passphrase] --> F
  F --> K[New entry: page editor, date header, font sheet, mood]
  K --> L[Autosave: encrypt -> Room -> outbox]
  M[App to background / timeout] --> N[Lock: clear plaintext from memory + back stack]
```

### 3.7 Sync on a second device
```mermaid
sequenceDiagram
  participant D2 as Device 2
  participant SB as Supabase (Auth + Postgres + RLS)
  D2->>SB: Sign in (Google / email)
  SB-->>D2: session
  D2->>SB: Pull all since cursor=0 (paged)
  SB-->>D2: rows + server_seq
  D2->>D2: Apply in Room transactions, save cursor
  D2->>D2: ReminderScheduler.reconcile()
  Note over D2: Diary rows stay ciphertext until passphrase entered
  D2->>SB: Later local edits -> outbox push (idempotent op_id)
```

### 3.8 Sign-out
```mermaid
flowchart TD
  A[Sign out] --> B{Outbox empty?}
  B -->|no, online| C[Push pending; wait]
  B -->|no, offline| D[Warn: N unsynced changes will be lost. Cancel / Sign out anyway]
  B -->|yes| E
  C --> E[Cancel all alarms/reminders]
  D -->|confirmed| E
  E --> F[Wipe Room DB, DataStore user prefs, Keystore diary keys, tokens]
  F --> G[Sign-in screen]
```
