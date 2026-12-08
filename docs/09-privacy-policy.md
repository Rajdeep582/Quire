# Quire — Privacy Policy (draft)

_Last updated: 8 December 2026 · Draft for review before publishing on a public URL (required by Google Play)._

Quire is a personal productivity app by Rajdeep Biswas ("we"). This policy explains what the app stores and why.

## What we collect
| Data | Why | Where it lives |
|---|---|---|
| Email address and password (hashed by our provider) | Your account, so your data is restored on any phone | Supabase (authentication) |
| Tasks, lists, tags, events, reminders, alarms, notes, settings | To sync your data and restore it after reinstalling | On your phone and in our Supabase database |
| Diary entries | Your private journal | **End-to-end encrypted** on your phone before upload. We store only unreadable ciphertext and encrypted keys. We cannot read your diary. |
| Technical sync data (device id, timestamps, change counters) | To merge changes from several devices correctly | Supabase |

We do **not** collect location, contacts, advertising ids or analytics, and we do not sell or share data for advertising.

## Optional AI features (off by default)
If you turn on "Smarter quick capture" or "Warmer daily brief", the text you typed into quick capture, or the app's own summary of your day (task/event titles and times), is sent through our server to Google Gemini to produce a suggestion. On Gemini's free tier Google may use this content to improve its products and human reviewers may read it. Diary entries are never sent. You can turn these features off at any time in Settings › AI.

## Security
Data travels over HTTPS. Access to your rows is restricted to your account by database security rules. Your login session on the phone is encrypted with the Android Keystore. Diary keys are derived from your passphrase (Argon2id) and never leave your phone unencrypted.

## Your choices and rights
- **Export**: Settings › Account › Export my data (JSON or Markdown).
- **Delete**: Settings › Account › Delete account permanently deletes your account and all cloud data. Uninstalling alone does not delete cloud data.
- **Diary recovery**: if you lose both your passphrase and recovery key, nobody — including us — can recover your diary.

## Service providers
Supabase (database, authentication, server functions) and, only if you enable AI, Google (Gemini API).

## Children
Quire is not directed at children under 13.

## Contact
brajdeep029@gmail.com
