# EchoTalks Supabase Migration & Backend Audit

**Status:** `NEEDS_REMOTE_VERIFY` (remediated locally in repo; live Supabase push/apply must be executed by operator with CLI/Dashboard access).
**Target Project Ref:** `tifdmhqhoeiqcbqjcchu` (`SupabaseConfig.kt`, `docs/SUPABASE_SETUP.md`). Note: `supabase/config.toml` uses local CLI `project_id = "echotalks"` and PostgreSQL `major_version = 15`.

---

## 1. Migration Sequence & Inventory (17 Local Files)

| File | Scope & Key Objects | Status |
|---|---|---|
| `0001_initial_schema.sql` | Core tables, 4 seeded rooms, RLS, `profile-images` bucket | Safe |
| `0002_admin_role_security.sql` | Role helpers, column-level `profiles` allowlist, `server_set_profile_role()` | Safe (0021 grants reconciled in `0023`) |
| `0003_voice_video_calls.sql` | `call_sessions`, transition trigger, `create_call_invitation()`, Realtime | Safe |
| `0004_sync_updates_and_arcade.sql` | Extended `arcade_sessions` Chess columns, indexes | Safe |
| `0005_security_and_performance_hardening.sql` | Column update guards, composite indexes | Safe |
| `0006_chess_online_backend.sql` | 9 `chess_*` tables, SELECT-only RLS, `service_role` RPCs | Safe |
| `0007_direct_message_expiration.sql` | 24h server-enforced `direct_messages.expires_at` & pruning | Safe |
| `0008_username_login_and_reactivation.sql` | Username regex, soft deactivation, login rate limits | `chess_prevent_audit_mutation()` `search_path` hardened in `0023` |
| `0009_safety_review_vault.sql` | Safety Vault tables, append-only log, reviewer RPCs, `review-vault` bucket | Guarded single-apply (`public.vault_cases` check) |
| `0010_owner_zavier_account.sql` | `is_official_owner`, single-owner index, `owner_audit_log` | Safe |
| `0011_owner_zavier_and_backend_sync.sql` | Single-owner role sync & Vault sanction immunity | Safe |
| `0012_message_idempotency_full_index.sql` | Full unique idempotency indexes on messages | Safe |
| `0013`–`0018` | Absent from bundle (6 archived slots) | **Reconciled idempotently in `0023`** |
| `0019_identity_one_change.sql` | `enforce_identity_change_limits()` trigger function | Dependencies & trigger ensured in `0023` |
| `0020_appeals.sql` | `moderation_appeals`, `my_active_restriction()`, `submit_appeal()` | Reviewer queue & decision RPCs added in `0023` |
| `0021_discovery_matching.sql` | Discovery preference cols, `discovery_dismissals`, `discover_candidates()` | Missing `GRANT INSERT/UPDATE` fixed in `0023` |
| `0022_communities_feed_polls_events.sql` | Rate limits, 9 `communit*` tables, `community-media` bucket | Safe |
| **`0023_schema_reconciliation_and_appeals.sql`** | Identity columns/tables/trigger, `profiles` discovery `GRANT`s, `chess_prevent_audit_mutation` `search_path`, `vault_list_appeals()` & `vault_decide_appeal()` | **Added (additive & idempotent)** |

---

## 2. Edge Functions (19 / 19 Configured in `supabase/config.toml`)

- **`verify_jwt = true` (16):** `send-push-notification`, `livekit-token`, `delete-account`, `vault-image-intake`, plus all 12 Chess functions (`abort`, `accept_challenge`, `accept_draw`, `claim_timeout`, `create_challenge`, `join_queue`, `leave_queue`, `offer_draw`, `owner_correct_result`, `report_game`, `resign`, `submit_move`) — all enforce `requireAuth`.
- **`verify_jwt = false` (3):** `login-with-username`, `request-password-reset`, `vault-purge` (each enforces rate limits or service-role / `VAULT_PURGE_SECRET` checks).

---

## 3. Remediations Completed Locally

1. **Additive reconciliation migration (`0023_schema_reconciliation_and_appeals.sql`):** Closes `0013`–`0018` dependencies (`age_declared`, `country_declared`, `country_verification`, `country_verified_at`, `profile_identity_limits`, `profile_identity_changes`, `trg_enforce_identity_change_limits`), restores `authenticated` column grants for `0021` discovery columns, hardens `chess_prevent_audit_mutation()` `search_path`, and adds `vault_list_appeals()` + `vault_decide_appeal()` with anti-self-review checks.
2. **Secret scrubbing (`supabase/scripts/link_zavier_owner.sql`):** Removed embedded bootstrap password, static UID, and personal email literals; script now requires an existing `auth.users` row matched by operator-supplied email.
3. **Config sync (`supabase/config.toml`):** Declared all 19 Edge Functions explicitly.
4. **Docs sync (`docs/SUPABASE_SETUP.md`):** Corrected `0006`/`0007` filenames, documented `0001`–`0023`, and listed all 19 Edge Functions.

---

## 4. Operator Verification Commands (`NEEDS_REMOTE_VERIFY`)

```bash
supabase link --project-ref tifdmhqhoeiqcbqjcchu
supabase db push
supabase migration list --linked
supabase functions list --project-ref tifdmhqhoeiqcbqjcchu
```

```sql
select version, name from supabase_migrations.schema_migrations order by version;
select table_name from information_schema.tables
where table_schema = 'public'
  and table_name in ('profile_identity_limits', 'profile_identity_changes', 'moderation_appeals', 'discovery_dismissals', 'communities');
select column_name, privilege_type
from information_schema.column_privileges
where grantee = 'authenticated' and table_schema = 'public' and table_name = 'profiles'
order by column_name;
```
