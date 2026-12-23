-- EchoTalks Migration 0025: Dedicated chat-media Storage Bucket & RLS Policies
-- Additive & idempotent. Moves chat photos, GIFs, doodles, videos, and voice notes
-- out of the 1 MB profile-images bucket into a dedicated 20 MB chat-media bucket.

insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values (
    'chat-media',
    'chat-media',
    true,
    20971520, -- 20 MB max per chat media attachment (matches ChatMediaPreparer.CHAT_MEDIA_MAX_BYTES)
    array[
        'image/jpeg',
        'image/png',
        'image/webp',
        'image/gif',
        'video/mp4',
        'video/webm',
        'video/quicktime',
        'audio/mp4',
        'audio/m4a',
        'audio/aac',
        'audio/mpeg',
        'audio/ogg',
        'audio/wav',
        'audio/webm'
    ]
)
on conflict (id) do update
set public = excluded.public,
    file_size_limit = excluded.file_size_limit,
    allowed_mime_types = excluded.allowed_mime_types;

drop policy if exists "chat_media_authenticated_read" on storage.objects;
create policy "chat_media_authenticated_read" on storage.objects
    for select to authenticated
    using (bucket_id = 'chat-media');

drop policy if exists "chat_media_owner_upload" on storage.objects;
create policy "chat_media_owner_upload" on storage.objects
    for insert to authenticated
    with check (
        bucket_id = 'chat-media'
        and (storage.foldername(name))[1] = auth.uid()::text
    );

drop policy if exists "chat_media_owner_update" on storage.objects;
create policy "chat_media_owner_update" on storage.objects
    for update to authenticated
    using (
        bucket_id = 'chat-media'
        and (storage.foldername(name))[1] = auth.uid()::text
    )
    with check (
        bucket_id = 'chat-media'
        and (storage.foldername(name))[1] = auth.uid()::text
    );

drop policy if exists "chat_media_owner_delete" on storage.objects;
create policy "chat_media_owner_delete" on storage.objects
    for delete to authenticated
    using (
        bucket_id = 'chat-media'
        and (storage.foldername(name))[1] = auth.uid()::text
    );
