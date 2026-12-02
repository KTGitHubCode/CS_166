
#!/bin/bash

export PGDATA=/data/backup/$USER/myDB/data
export PGPORT=35926

echo "Creating database nfl_team..."

createdb -h localhost -p $PGPORT nfl_team

pg_ctl status

