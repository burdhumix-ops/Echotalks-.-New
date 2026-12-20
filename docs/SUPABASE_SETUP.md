# EchoTalks — Zero-Cost Supabase + FCM Backend Setup Guide

This guide walks you step by step through connecting EchoTalks to a **100% free** live cloud backend using **Supabase Free** + **Firebase Cloud Messaging (FCM Spark)**. No credit card or paid plan is required.

---

## 1. Create a Free Supabase Project

1. Go to [https://supabase.com](https://supabase.com) and sign in with GitHub or email.
2. Click **New project** and choose the **Free** plan (`$0/month`).
3. Enter a project name (for example `echotalks`) and choose a strong **Database Password**.
   - **Important:** Keep your Database Password private. **Never** put it into the Android app, `.env`, or Git.
4. Select the region closest to your users and click **Create new project**.

---

## 2. Create the Database Schema, RLS Policies & Storage Buckets

Run the migrations in `supabase/migrations/` **in strict numerical order** (via `supabase db push` or in separate **New query** windows in the Supabase Dashboard SQL Editor):

| Migration | Purpose |
|---|---|
| `0001_initial_schema.sql` | Core tables, 4 seeded rooms, Zero-Trust RLS, `profile-images` bucket |
| `0002_admin_role_security.sql` | Role helpers, column-level `profiles` allowlist, `server_set_profile_role()` |
| `0003_voice_video_calls.sql` | `call_sessions`, incoming-call prefs, `create_call_invitation()`, Realtime |
| `0004_sync_updates_and_arcade.sql` | Extended `arcade_sessions` Chess slate columns, indexes |
| `0005_security_and_performance_hardening.sql` | Column update guards, composite indexes |
| `0006_chess_online_backend.sql` | 9 `chess_*` tables, SELECT-only RLS, `service_role` match/finish RPCs |
| `0007_direct_message_expiration.sql` | Server-enforced 24h `direct_messages.expires_at` & pruning |
| `0008_username_login_and_reactivation.sql` | Expanded username regex, case-insensitive unique index, soft deactivation, login rate limits |
| `0009_safety_review_vault.sql` | `account_state`, Safety Vault tables, append-only audit log, reviewer RPCs, `review-vault` bucket |
| `0010_owner_zavier_account.sql` | `is_official_owner`, single-owner constraint, `owner_audit_log`, transfer/preview RPCs |
| `0011_owner_zavier_and_backend_sync.sql` | Single-owner role sync & sanction immunity checks |
| `0012_message_idempotency_full_index.sql` | Full unique idempotency indexes on `room_messages` and `direct_messages` |
| `0013`–`0018` | Archived / omitted from bundle; identity prerequisites are reconciled idempotently in `0023` |
| `0019_identity_one_change.sql` | `enforce_identity_change_limits()` (one post-setup age/country change) |
| `0020_appeals.sql` | `moderation_appeals`, `my_active_restriction()`, `submit_appeal()` |
| `0021_discovery_matching.sql` | Discovery preference columns, `discovery_dismissals`, `discover_candidates()` |
| `0022_communities_feed_polls_events.sql` | Communities, posts, comments, polls, events, rate limits, `community-media` bucket |
| `0023_schema_reconciliation_and_appeals.sql` | Idempotent `0013`–`0018` reconciliation, `profiles` discovery `GRANT`s, `search_path` fix, `vault_list_appeals()` & `vault_decide_appeal()` |

- To link an **already-registered** owner account, sign up via Supabase Auth first, replace the email placeholder in `supabase/scripts/link_zavier_owner.sql`, and run it in the SQL Editor. Never commit passwords or static credentials to SQL scripts.
- To promote another account to `owner` or `admin`, use `supabase/scripts/promote_user_role.sql` in the SQL Editor.
- *(Optional)* Run `supabase/tests/rls_security_test.sql` in the SQL Editor to verify RLS isolation and role-escalation protection.

---

## 3. Configure Authentication (Email + Google Sign-In)

1. In Supabase Dashboard → **Authentication → Providers**, ensure **Email** is enabled.
2. Expand **Google** and enable it:
   - In Google Cloud Console (**APIs & Services → Credentials**), create an **OAuth 2.0 Web Client ID** and add your Android SHA-1 + package name `co.znxdnd.echotalk`.
   - Paste your Google **Client ID** and **Client Secret** into the Supabase Google provider settings.
   - Add `default_web_client_id` to `google-services.json` / `app/src/main/res/values/strings.xml` so Android Credential Manager can request Google ID Tokens.
3. Under **Authentication → URL Configuration**, add `co.znxdnd.echotalk://auth-callback`.

---

## 4. Set Up Free Firebase Cloud Messaging (FCM Only — Spark Plan)

1. Open [https://console.firebase.google.com](https://console.firebase.google.com) on the **Spark (Free)** plan.
2. Add Android app `co.znxdnd.echotalk` and place `google-services.json` in `app/google-services.json`.
3. Under **Project Settings → Service Accounts**, generate a Firebase Admin JSON key.
   - **CRITICAL:** Keep this JSON file completely off Android and out of Git — store it only in Supabase Edge Function Secrets.

---

## 5. Set Up LiveKit Cloud (Build $0 Free) & Deploy All 19 Edge Functions

- **LiveKit Build Limits:** `$0/month`, `5,000` participant-minutes/month, `50 GB/month` transfer, `100` concurrent connections.
- **Zero-Secret Rule:** `LIVEKIT_API_KEY`, `LIVEKIT_API_SECRET`, and `VAULT_PURGE_SECRET` live only in Supabase Edge Function secrets.

```bash
supabase login
supabase link --project-ref tifdmhqhoeiqcbqjcchu

supabase secrets set FCM_SERVICE_ACCOUNT_JSON="$(cat path/to/firebase-service-account.json)"
supabase secrets set LIVEKIT_URL="wss://YOUR-PROJECT.livekit.cloud" LIVEKIT_API_KEY="YOUR_KEY" LIVEKIT_API_SECRET="YOUR_SECRET"
supabase secrets set VAULT_PURGE_SECRET="YOUR_RANDOM_32_BYTE_SECRET"
```

Deploy all **19 Edge Functions** (all declared in `supabase/config.toml`):

**Core Auth, Calling, Account, Push & Safety Vault (7):**
```bash
supabase functions deploy send-push-notification
supabase functions deploy livekit-token
supabase functions deploy login-with-username
supabase functions deploy request-password-reset
supabase functions deploy delete-account
supabase functions deploy vault-image-intake
supabase functions deploy vault-purge
```

**Online Chess (12 — all enforce `verify_jwt = true`):**
```bash
supabase functions deploy abort accept_challenge accept_draw claim_timeout \
  create_challenge join_queue leave_queue offer_draw \
  owner_correct_result report_game resign submit_move
```

Note: `login-with-username`, `request-password-reset`, and `vault-purge` intentionally set `verify_jwt = false` in `supabase/config.toml` and enforce their own rate limits / service-role or purge-secret header validation.

---

## 6. Connect the Android App via AI Studio Secrets

Only **two public client-safe values** are placed into AI Studio Secrets (or untracked local `.env`):
- `SUPABASE_URL=https://tifdmhqhoeiqcbqjcchu.supabase.co`
- `SUPABASE_PUBLISHABLE_KEY=YOUR_PUBLISHABLE_OR_ANON_KEY`

**Never** place the `service_role` key inside Android code or `.env`.

---

## 7. Free-Tier Guardrails

- **Calling:** `livekit-token` enforces the 5,000 participant-minutes/month cap (`429 free_limit_reached`), disables recording/transcription/SIP, and defaults video to 540p.
- **Storage:** Images uploaded via Android Photo Picker are compressed on-device (`<= 720px`, `<= 300 KB` JPEG) under a strict 1 MB bucket cap.
- **Database:** DM threads paginate in pages of 30 messages; room messages expire server-side; presence heartbeats throttle to 25s; `client_msg_id` guarantees idempotent retries.
