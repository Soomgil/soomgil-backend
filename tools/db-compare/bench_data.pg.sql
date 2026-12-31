-- 채팅 50만 건: 1번 여행방 10만 건, 나머지 40개 방 각 1만 건. 시간순으로 섞어 넣는다.
INSERT INTO auth.users (id) SELECT ('00000000-0000-4000-9000-' || lpad(i::text, 12, '0'))::uuid FROM generate_series(1, 50) i;
INSERT INTO auth.user_profiles (user_id, display_name) SELECT ('00000000-0000-4000-9000-' || lpad(i::text, 12, '0'))::uuid, '측정 사용자 ' || i FROM generate_series(1, 50) i;
INSERT INTO trip.trips (id, owner_user_id, title, created_at, updated_at)
SELECT ('00000000-0000-4000-8000-' || lpad(i::text, 12, '0'))::uuid, '00000000-0000-4000-9000-000000000001', '측정 여행 ' || i, now(), now() FROM generate_series(1, 41) i;
INSERT INTO chat.trip_chat_messages (id, trip_id, sender_user_id, content, created_at)
SELECT gen_random_uuid(),
       ('00000000-0000-4000-8000-' || lpad((CASE WHEN i % 5 = 0 THEN 1 ELSE 2 + (i / 5) % 40 END)::text, 12, '0'))::uuid,
       ('00000000-0000-4000-9000-' || lpad((1 + i % 50)::text, 12, '0'))::uuid,
       '측정용 채팅 메시지 ' || i || ' 이번 여행 일정 같이 정해요',
       timestamptz '2026-01-01' + i * interval '30 seconds'
FROM generate_series(1, 500000) i;
