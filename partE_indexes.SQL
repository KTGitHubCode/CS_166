DROP INDEX IF EXISTS index_inspects_pid;
DROP INDEX IF EXISTS index_works_on_pid;
DROP INDEX IF EXISTS index_practices_in_pid;
DROP INDEX IF EXISTS index_works_on_pid_reccommends;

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

