-- 예전 2인 달력(calendars/events) 하나를 새 구조의 방(rooms/room_members/room_events)으로 옮긴다.
-- 두 사람이 새 버전에서 한 번씩 로그인(회원 생성)한 뒤에 실행한다. 예전 테이블은 지우지 않는다.
--
-- 실행 (운영 서버 /opt/couple-calendar 에서):
--   docker compose -f docker-compose.prod.yml exec -T db sh -c 'psql -U $POSTGRES_USER -d couplecal -v ON_ERROR_STOP=1 \
--     -v calendar_id=3 -v user_a=<A 회원 id> -v user_b=<B 회원 id> -v room_name="'"'"'방 이름'"'"'"' \
--     < deploy/migrate-legacy-calendar.sql
--
-- 예전 owner → 새 "누구 일정": A → user_a, B → user_b, BOTH → 같이(null)
-- 만든 사람(created_by): A·BOTH → user_a, B → user_b

\set ON_ERROR_STOP 1
BEGIN;

-- 이미 옮긴 달력이면 멈춘다 (두 번 실행 방지)
CREATE TABLE IF NOT EXISTS legacy_calendar_migrations (
  calendar_id bigint PRIMARY KEY,
  room_id     bigint NOT NULL,
  migrated_at timestamptz NOT NULL DEFAULT now()
);
SELECT EXISTS (SELECT 1 FROM legacy_calendar_migrations WHERE calendar_id = :calendar_id) AS already_migrated \gset
\if :already_migrated
  \echo '이미 옮긴 달력이에요. 멈춥니다.'
  SELECT 1 / (SELECT 0) AS stop; -- 일부러 오류를 내서 멈춘다 (ON_ERROR_STOP)
\endif

-- 두 회원이 있는지 확인
SELECT (SELECT count(*) FROM users WHERE id IN (:user_a, :user_b)) = 2 AND :user_a <> :user_b AS users_ok \gset
\if :users_ok
\else
  \echo 'user_a, user_b 회원을 찾을 수 없어요. 멈춥니다.'
  SELECT 1 / (SELECT 0) AS stop; -- 일부러 오류를 내서 멈춘다 (ON_ERROR_STOP)
\endif

INSERT INTO rooms (name, invite_code, created_at, updated_at)
VALUES (:room_name, substr(md5(random()::text || clock_timestamp()::text), 1, 16), now(), now())
RETURNING id AS room_id \gset

INSERT INTO room_members (room_id, user_id, color_index, joined_at, notify_enabled) VALUES
  (:room_id, :user_a, 0, now(), true),
  (:room_id, :user_b, 1, now() + interval '1 second', true);

INSERT INTO room_events (room_id, created_by, owner_user_id, title, start_date, end_date, start_time, end_time,
                         location, memo, created_at, updated_at)
SELECT :room_id,
       CASE e.owner WHEN 'B' THEN :user_b ELSE :user_a END,
       CASE e.owner WHEN 'A' THEN :user_a WHEN 'B' THEN :user_b ELSE NULL END,
       e.title, e.start_date, e.end_date, e.start_time, e.end_time, e.location, e.memo, e.created_at, e.updated_at
FROM events e
WHERE e.calendar_id = :calendar_id
ORDER BY e.id;

INSERT INTO legacy_calendar_migrations (calendar_id, room_id) VALUES (:calendar_id, :room_id);

-- 결과 확인: 예전 개수와 새 개수가 같아야 한다
SELECT (SELECT count(*) FROM events WHERE calendar_id = :calendar_id) AS old_events,
       (SELECT count(*) FROM room_events WHERE room_id = :room_id) AS new_events,
       :room_id AS room_id;

COMMIT;
