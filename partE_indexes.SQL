DROP INDEX IF EXISTS index_inspects_pid;
DROP INDEX IF EXISTS index_works_on_pid;
DROP INDEX IF EXISTS index_practices_in_pid;
DROP INDEX IF EXISTS index_works_on_pid_reccommends;
ANALYZE;

\echo 'Query 4 before index: '
EXPLAIN ANALYZE
SELECT
   tp.pid AS player_id,
   INITCAP(tp.fname || ' ' || tp.lname) AS player_name,
   COALESCE('#' || CAST(tp.jersey_number AS VARCHAR), 'N/A') AS jersey_number,
   UPPER(tp.positions) AS positions,
   INITCAP(tp.regular_practice_squad) AS roster_tier,
   UPPER(tp.health_status) AS health_status,
   COALESCE(CAST(td.did AS VARCHAR), 'N/A') AS doctor_id,
   COALESCE(INITCAP(td.fname || ' ' || td.lname), 'Unassigned') AS assigned_doctor,
   COALESCE(INITCAP(td.speciality), 'N/A') AS doctor_speciality,
   COALESCE(i.diagnosis, 'No active diagnosis') AS diagnosis,
   COALESCE(CAST(i.treatment_length AS VARCHAR) || ' days', 'N/A') AS treatment_length,
   COALESCE(CAST(i.date AS VARCHAR), 'N/A') AS inspection_date,
   COALESCE(CAST(tr.tid AS VARCHAR), 'N/A') AS trainer_id,
   COALESCE(INITCAP(tr.fname || ' ' || tr.lname), 'Unassigned') AS assigned_trainer,
   COALESCE(w.condition_of_player, 'No rehab notes') AS trainer_condition_notes,
   CASE
      WHEN w.recommends IS TRUE THEN 'YES (Cleared to Play)'
      WHEN w.recommends IS FALSE THEN 'NO (Held Out)'
      ELSE 'Pending'
   END AS cleared_to_play,
   COALESCE(CAST(w.date AS VARCHAR), 'N/A') AS rehab_session_date
FROM Team_Players tp
LEFT JOIN Inspects i ON tp.pid = i.pid
LEFT JOIN Team_Doctors td ON i.did = td.did
LEFT JOIN Works_on w ON tp.pid = w.pid
LEFT JOIN Trainers tr ON w.tid = tr.tid
WHERE LOWER(tp.health_status) <> 'healthy'
ORDER BY tp.pid ASC, i.date DESC, w.date DESC;

\echo 'Query 12 before index: '
EXPLAIN ANALYZE
WITH PlayerEvaluation AS (
   SELECT
      tp.pid,
      INITCAP(tp.fname || ' ' || tp.lname) || ' (#' || COALESCE(CAST(tp.jersey_number AS VARCHAR), 'N/A') || ')' AS player_label,
      UPPER(tp.positions) AS positions,
      INITCAP(tp.regular_practice_squad) AS roster_tier,
      UPPER(tp.health_status) AS health_status,
      (SELECT COUNT(*) FROM Practices_In pi WHERE pi.pid = tp.pid) AS assigned_practices,
      (SELECT COUNT(*) FROM Practices_In pi WHERE pi.pid = tp.pid AND pi.did_practice = TRUE) AS practices_attended,
      (SELECT COUNT(*) FROM Practices_In pi WHERE pi.pid = tp.pid AND pi.did_practice = FALSE) AS practices_missed,
      (SELECT COUNT(*) FROM Works_on w WHERE w.pid = tp.pid) AS total_trainer_evals,
      (SELECT COUNT(*) FROM Works_on w WHERE w.pid = tp.pid AND w.recommends IS FALSE) AS trainer_holdouts,
      NOT EXISTS (
         SELECT 1
         FROM Works_on w
         WHERE w.pid = tp.pid
           AND w.recommends IS FALSE
      ) AS cleared_all_trainer_checks
   FROM Team_Players tp
),
PlayerRates AS (
   SELECT
      *,
      CASE
         WHEN assigned_practices > 0
            THEN ROUND((practices_attended::numeric / assigned_practices::numeric) * 100, 0)
         ELSE NULL
      END AS attended_pct,
      CASE
         WHEN assigned_practices > 0
          AND (practices_attended::numeric / assigned_practices::numeric) < 0.80
         THEN TRUE
         ELSE FALSE
      END AS below_80_pct_attendance
   FROM PlayerEvaluation
),
ClassifiedPlayers AS (
   SELECT
      *,
      CASE
         WHEN LOWER(roster_tier) = 'regular'
          AND health_status = 'HEALTHY'
          AND assigned_practices > 0
          AND NOT below_80_pct_attendance
          AND cleared_all_trainer_checks
         THEN 1
         WHEN health_status <> 'HEALTHY'
           OR NOT cleared_all_trainer_checks
           OR below_80_pct_attendance
         THEN 2
         WHEN LOWER(roster_tier) <> 'regular'
         THEN 3
         ELSE 4
      END AS category_code,
      CASE
         WHEN health_status IN ('OUT', 'IR') THEN 1
         WHEN health_status <> 'HEALTHY' THEN 2
         ELSE 3
      END AS severity_order,
      CASE
         WHEN health_status IN ('OUT', 'IR') THEN 'RULED OUT (MEDICAL / TRAINER HOLDOUT)'
         WHEN health_status <> 'HEALTHY' THEN 'GAME-TIME DECISION (QUESTIONABLE)'
         ELSE 'ATTENDANCE HOLD (< 80% PRACTICE PARTICIPATION)'
      END AS severity_banner,
      TRIM(BOTH ' + ' FROM
         (CASE WHEN health_status <> 'HEALTHY' THEN 'Medical (' || health_status || ') + ' ELSE '' END) ||
         (CASE WHEN NOT cleared_all_trainer_checks THEN 'Trainer Holdout + ' ELSE '' END) ||
         (CASE WHEN below_80_pct_attendance THEN '< 80% Practice Participation + ' ELSE '' END)
      ) AS concise_blockers
   FROM PlayerRates
)
SELECT
   category_code,
   severity_order,
   severity_banner,
   pid,
   player_label,
   positions,
   health_status,
   CASE
      WHEN assigned_practices = 0 THEN '0 logged'
      ELSE practices_attended || '/' || assigned_practices || ' (' || attended_pct || '% attended)'
   END AS practice_attendance,
   CASE
      WHEN total_trainer_evals = 0 THEN '0/0 (N/A)'
      WHEN trainer_holdouts > 0 THEN (total_trainer_evals - trainer_holdouts) || '/' || total_trainer_evals || ' (HOLD)'
      ELSE (total_trainer_evals - trainer_holdouts) || '/' || total_trainer_evals || ' (CLEARED)'
   END AS trainer_clearance,
   CASE
      WHEN category_code = 1 THEN 'CLEARED FOR GAME DAY'
      ELSE concise_blockers
   END AS audit_status
FROM ClassifiedPlayers
ORDER BY category_code ASC, severity_order ASC, pid ASC;



CREATE INDEX index_inspects_pid
ON Inspects
USING BTREE
(pid);

CREATE INDEX index_works_on_pid
ON Works_on
USING BTREE
(pid);

CREATE INDEX index_practices_in_pid
ON Practices_In
USING BTREE
(pid);

CREATE INDEX index_works_on_pid_reccommends
ON Works_on
USING BTREE
(pid,recommends);

\echo 'Query 4 after index: '
EXPLAIN ANALYZE
SELECT
   tp.pid AS player_id,
   INITCAP(tp.fname || ' ' || tp.lname) AS player_name,
   COALESCE('#' || CAST(tp.jersey_number AS VARCHAR), 'N/A') AS jersey_number,
   UPPER(tp.positions) AS positions,
   INITCAP(tp.regular_practice_squad) AS roster_tier,
   UPPER(tp.health_status) AS health_status,
   COALESCE(CAST(td.did AS VARCHAR), 'N/A') AS doctor_id,
   COALESCE(INITCAP(td.fname || ' ' || td.lname), 'Unassigned') AS assigned_doctor,
   COALESCE(INITCAP(td.speciality), 'N/A') AS doctor_speciality,
   COALESCE(i.diagnosis, 'No active diagnosis') AS diagnosis,
   COALESCE(CAST(i.treatment_length AS VARCHAR) || ' days', 'N/A') AS treatment_length,
   COALESCE(CAST(i.date AS VARCHAR), 'N/A') AS inspection_date,
   COALESCE(CAST(tr.tid AS VARCHAR), 'N/A') AS trainer_id,
   COALESCE(INITCAP(tr.fname || ' ' || tr.lname), 'Unassigned') AS assigned_trainer,
   COALESCE(w.condition_of_player, 'No rehab notes') AS trainer_condition_notes,
   CASE
      WHEN w.recommends IS TRUE THEN 'YES (Cleared to Play)'
      WHEN w.recommends IS FALSE THEN 'NO (Held Out)'
      ELSE 'Pending'
   END AS cleared_to_play,
   COALESCE(CAST(w.date AS VARCHAR), 'N/A') AS rehab_session_date
FROM Team_Players tp
LEFT JOIN Inspects i ON tp.pid = i.pid
LEFT JOIN Team_Doctors td ON i.did = td.did
LEFT JOIN Works_on w ON tp.pid = w.pid
LEFT JOIN Trainers tr ON w.tid = tr.tid
WHERE LOWER(tp.health_status) <> 'healthy'
ORDER BY tp.pid ASC, i.date DESC, w.date DESC;

\echo 'Query 12 after index: '
EXPLAIN ANALYZE
WITH PlayerEvaluation AS (
   SELECT
      tp.pid,
      INITCAP(tp.fname || ' ' || tp.lname) || ' (#' || COALESCE(CAST(tp.jersey_number AS VARCHAR), 'N/A') || ')' AS player_label,
      UPPER(tp.positions) AS positions,
      INITCAP(tp.regular_practice_squad) AS roster_tier,
      UPPER(tp.health_status) AS health_status,
      (SELECT COUNT(*) FROM Practices_In pi WHERE pi.pid = tp.pid) AS assigned_practices,
      (SELECT COUNT(*) FROM Practices_In pi WHERE pi.pid = tp.pid AND pi.did_practice = TRUE) AS practices_attended,
      (SELECT COUNT(*) FROM Practices_In pi WHERE pi.pid = tp.pid AND pi.did_practice = FALSE) AS practices_missed,
      (SELECT COUNT(*) FROM Works_on w WHERE w.pid = tp.pid) AS total_trainer_evals,
      (SELECT COUNT(*) FROM Works_on w WHERE w.pid = tp.pid AND w.recommends IS FALSE) AS trainer_holdouts,
      NOT EXISTS (
         SELECT 1
         FROM Works_on w
         WHERE w.pid = tp.pid
           AND w.recommends IS FALSE
      ) AS cleared_all_trainer_checks
   FROM Team_Players tp
),
PlayerRates AS (
   SELECT
      *,
      CASE
         WHEN assigned_practices > 0
            THEN ROUND((practices_attended::numeric / assigned_practices::numeric) * 100, 0)
         ELSE NULL
      END AS attended_pct,
      CASE
         WHEN assigned_practices > 0
          AND (practices_attended::numeric / assigned_practices::numeric) < 0.80
         THEN TRUE
         ELSE FALSE
      END AS below_80_pct_attendance
   FROM PlayerEvaluation
),
ClassifiedPlayers AS (
   SELECT
      *,
      CASE
         WHEN LOWER(roster_tier) = 'regular'
          AND health_status = 'HEALTHY'
          AND assigned_practices > 0
          AND NOT below_80_pct_attendance
          AND cleared_all_trainer_checks
         THEN 1
         WHEN health_status <> 'HEALTHY'
           OR NOT cleared_all_trainer_checks
           OR below_80_pct_attendance
         THEN 2
         WHEN LOWER(roster_tier) <> 'regular'
         THEN 3
         ELSE 4
      END AS category_code,
      CASE
         WHEN health_status IN ('OUT', 'IR') THEN 1
         WHEN health_status <> 'HEALTHY' THEN 2
         ELSE 3
      END AS severity_order,
      CASE
         WHEN health_status IN ('OUT', 'IR') THEN 'RULED OUT (MEDICAL / TRAINER HOLDOUT)'
         WHEN health_status <> 'HEALTHY' THEN 'GAME-TIME DECISION (QUESTIONABLE)'
         ELSE 'ATTENDANCE HOLD (< 80% PRACTICE PARTICIPATION)'
      END AS severity_banner,
      TRIM(BOTH ' + ' FROM
         (CASE WHEN health_status <> 'HEALTHY' THEN 'Medical (' || health_status || ') + ' ELSE '' END) ||
         (CASE WHEN NOT cleared_all_trainer_checks THEN 'Trainer Holdout + ' ELSE '' END) ||
         (CASE WHEN below_80_pct_attendance THEN '< 80% Practice Participation + ' ELSE '' END)
      ) AS concise_blockers
   FROM PlayerRates
)
SELECT
   category_code,
   severity_order,
   severity_banner,
   pid,
   player_label,
   positions,
   health_status,
   CASE
      WHEN assigned_practices = 0 THEN '0 logged'
      ELSE practices_attended || '/' || assigned_practices || ' (' || attended_pct || '% attended)'
   END AS practice_attendance,
   CASE
      WHEN total_trainer_evals = 0 THEN '0/0 (N/A)'
      WHEN trainer_holdouts > 0 THEN (total_trainer_evals - trainer_holdouts) || '/' || total_trainer_evals || ' (HOLD)'
      ELSE (total_trainer_evals - trainer_holdouts) || '/' || total_trainer_evals || ' (CLEARED)'
   END AS trainer_clearance,
   CASE
      WHEN category_code = 1 THEN 'CLEARED FOR GAME DAY'
      ELSE concise_blockers
   END AS audit_status
FROM ClassifiedPlayers
ORDER BY category_code ASC, severity_order ASC, pid ASC;



