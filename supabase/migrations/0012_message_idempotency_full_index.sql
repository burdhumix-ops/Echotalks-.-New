-- Upgrade message idempotency indexes to non-partial unique indexes so any ON CONFLICT
-- upsert on (sender_id, room_id, client_msg_id) or (sender_id, conversation_id, client_msg_id)
-- works cleanly alongside client .insert() + 23505 fallback.
-- Multiple NULL client_msg_id rows remain permitted in standard PostgreSQL UNIQUE indexes.

drop index if exists public.idx_room_messages_idempotency;
create unique index if not exists idx_room_messages_idempotency
    on public.room_messages (sender_id, room_id, client_msg_id);

drop index if exists public.idx_direct_messages_idempotency;
create unique index if not exists idx_direct_messages_idempotency
    on public.direct_messages (sender_id, conversation_id, client_msg_id);
