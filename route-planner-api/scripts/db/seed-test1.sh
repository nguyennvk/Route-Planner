#!/usr/bin/env sh
# Adds (or resets) the test1 test data in the local Docker database. Other data is left alone.
# Run from the project root:  sh scripts/db/seed-test1.sh
set -e

cd "$(dirname "$0")/../.."

docker compose exec -T db sh -c 'psql -v ON_ERROR_STOP=1 -q -U "$POSTGRES_USER" -d "$POSTGRES_DB"' < scripts/db/seed-test1.sql > /dev/null   # stdout is only setval noise; errors still show
echo "test1 data loaded: 2 companies, 3 depots, 10 vehicles, 37 customers, orders for tomorrow and the day after."
