-- migrate-legacy-calendar.sql 을 user_b=0 으로 돌린 뒤, B 가 가입하고 그 방에 들어오면 실행한다.
-- 잠시 '같이'로 둔 예전 B 일정의 주인(과 만든 사람)을 user_b 로 채운다.
--
-- 실행:
--   docker compose -f docker-compose.prod.yml exec -T db sh -c 'psql -U $POSTGRES_USER -d couplecal \
--     -v room_id=1 -v user_b=2' < deploy/assign-legacy-owner.sql

\set ON_ERROR_STOP 1
BEGIN;

SELECT EXISTS (SELECT 1 FROM room_members WHERE room_id = :room_id AND user_id = :user_b) AS member_ok \gset
\if :member_ok
\else
  \echo 'user_b 가 아직 그 방의 멤버가 아니에요. 초대 링크로 먼저 들어오게 해 주세요.'
  SELECT 1 / (SELECT 0) AS stop;
\endif

UPDATE room_events re
   SET owner_user_id = :user_b, created_by = :user_b
  FROM legacy_pending_owner p
 WHERE p.room_event_id = re.id AND p.room_id = :room_id AND p.legacy_owner = 'B'
   AND re.owner_user_id IS NULL; -- 그 사이 누가 주인을 바꿨으면 그대로 둔다

DELETE FROM legacy_pending_owner WHERE room_id = :room_id AND legacy_owner = 'B';

SELECT count(*) AS b_events FROM room_events WHERE room_id = :room_id AND owner_user_id = :user_b;

COMMIT;
