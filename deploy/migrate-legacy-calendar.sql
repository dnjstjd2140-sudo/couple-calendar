-- 예전 2인 달력(calendars/events) 하나의 일정을 새 구조의 방(rooms/room_events)으로 옮긴다. 예전 테이블은 지우지 않는다.
--
-- 변수
--   calendar_id : 옮길 예전 달력 id
--   user_a      : 예전 A 를 맡을 회원 id (새 버전에서 한 번 로그인해야 생긴다)
--   user_b      : 예전 B 를 맡을 회원 id. 아직 가입 전이면 0
--                 → B 일정은 잠시 '같이'로 두고 legacy_pending_owner 에 적어 둔다.
--                   B 가 가입·입장한 뒤 deploy/assign-legacy-owner.sql 로 주인을 채운다.
--   room_id     : 넣을 방 id. 0 이면 room_name 으로 새 방을 만든다
--   room_name   : 새 방 이름 (room_id=0 일 때만 씀)
--
-- 실행 (운영 서버 /opt/couple-calendar 에서):
--   docker compose -f docker-compose.prod.yml exec -T db sh -c 'psql -U $POSTGRES_USER -d couplecal \
--     -v calendar_id=3 -v user_a=1 -v user_b=0 -v room_id=1 -v room_name=x' < deploy/migrate-legacy-calendar.sql
--
-- 예전 owner → 새 "누구 일정": A → user_a, B → user_b (없으면 잠시 같이), BOTH → 같이(null)

\set ON_ERROR_STOP 1
BEGIN;

CREATE TABLE IF NOT EXISTS legacy_calendar_migrations (
  calendar_id bigint PRIMARY KEY,
  room_id     bigint NOT NULL,
  migrated_at timestamptz NOT NULL DEFAULT now()
);
-- 주인이 아직 정해지지 않은 예전 B 일정
CREATE TABLE IF NOT EXISTS legacy_pending_owner (
  room_event_id bigint PRIMARY KEY,
  room_id       bigint NOT NULL,
  legacy_owner  varchar(10) NOT NULL
);

-- 이미 옮긴 달력이면 멈춘다 (두 번 실행 방지)
SELECT EXISTS (SELECT 1 FROM legacy_calendar_migrations WHERE calendar_id = :calendar_id) AS already_migrated \gset
\if :already_migrated
  \echo '이미 옮긴 달력이에요. 멈춥니다.'
  SELECT 1 / (SELECT 0) AS stop; -- 일부러 오류를 내서 멈춘다 (ON_ERROR_STOP)
\endif

-- 회원 확인: user_a 는 꼭 있어야 하고, user_b 는 0 이거나 user_a 가 아닌 있는 회원
SELECT EXISTS (SELECT 1 FROM users WHERE id = :user_a)
   AND (:user_b = 0 OR (EXISTS (SELECT 1 FROM users WHERE id = :user_b) AND :user_b <> :user_a)) AS users_ok \gset
\if :users_ok
\else
  \echo 'user_a / user_b 회원을 찾을 수 없어요. 멈춥니다.'
  SELECT 1 / (SELECT 0) AS stop;
\endif

-- 방: 기존 방이면 user_a 가 멤버여야 한다. 0 이면 새로 만든다.
SELECT :room_id = 0 AS new_room \gset
\if :new_room
  INSERT INTO rooms (name, invite_code, created_at, updated_at)
  VALUES (:'room_name', substr(md5(random()::text || clock_timestamp()::text), 1, 16), now(), now())
  RETURNING id AS room_id \gset
  INSERT INTO room_members (room_id, user_id, color_index, joined_at, notify_enabled)
  VALUES (:room_id, :user_a, 0, now(), true);
\else
  SELECT EXISTS (SELECT 1 FROM room_members WHERE room_id = :room_id AND user_id = :user_a) AS room_ok \gset
  \if :room_ok
  \else
    \echo 'user_a 가 그 방의 멤버가 아니에요. 멈춥니다.'
    SELECT 1 / (SELECT 0) AS stop;
  \endif
\endif

-- user_b 가 있으면 방 멤버로 (이미 있으면 그대로). 색은 비어 있는 번호 중 가장 작은 것
INSERT INTO room_members (room_id, user_id, color_index, joined_at, notify_enabled)
SELECT :room_id, :user_b,
       (SELECT coalesce(min(c), 1) FROM generate_series(0, 7) c
         WHERE c NOT IN (SELECT color_index FROM room_members WHERE room_id = :room_id)),
       now(), true
WHERE :user_b <> 0
  AND NOT EXISTS (SELECT 1 FROM room_members WHERE room_id = :room_id AND user_id = :user_b);

SELECT count(*) AS before_count FROM room_events WHERE room_id = :room_id \gset

-- 일정 옮기기. 새 일정 id 를 알아야 해서 한 줄씩 넣는다.
CREATE TEMP TABLE mig_params AS SELECT :calendar_id::bigint AS calendar_id, :room_id::bigint AS room_id,
  :user_a::bigint AS user_a, nullif(:user_b, 0)::bigint AS user_b;
DO $$
DECLARE
  p   mig_params%ROWTYPE;
  e   record;
  nid bigint;
BEGIN
  SELECT * INTO p FROM mig_params;
  FOR e IN SELECT * FROM events WHERE calendar_id = p.calendar_id ORDER BY id LOOP
    INSERT INTO room_events (room_id, created_by, owner_user_id, title, start_date, end_date, start_time, end_time,
                             location, memo, created_at, updated_at)
    VALUES (p.room_id,
            CASE WHEN e.owner = 'B' AND p.user_b IS NOT NULL THEN p.user_b ELSE p.user_a END,
            CASE e.owner WHEN 'A' THEN p.user_a WHEN 'B' THEN p.user_b ELSE NULL END,
            e.title, e.start_date, e.end_date, e.start_time, e.end_time, e.location, e.memo, e.created_at, e.updated_at)
    RETURNING id INTO nid;
    IF e.owner = 'B' AND p.user_b IS NULL THEN
      INSERT INTO legacy_pending_owner (room_event_id, room_id, legacy_owner) VALUES (nid, p.room_id, 'B');
    END IF;
  END LOOP;
END $$;

UPDATE rooms SET updated_at = now() WHERE id = :room_id;
INSERT INTO legacy_calendar_migrations (calendar_id, room_id) VALUES (:calendar_id, :room_id);

-- 결과 확인: old_events 와 moved 가 같아야 한다
SELECT (SELECT count(*) FROM events WHERE calendar_id = :calendar_id) AS old_events,
       (SELECT count(*) FROM room_events WHERE room_id = :room_id) - :before_count AS moved,
       (SELECT count(*) FROM legacy_pending_owner WHERE room_id = :room_id) AS pending_b,
       :room_id AS room_id;

COMMIT;
