#!/usr/bin/env bash
# Puts a backup back, replacing what the site holds now. Run it on the server, from the project folder:
#   deploy/restore.sh backups/database/lawfirm-20261225-020000.sql.gz
set -euo pipefail

file="${1:?Usage: deploy/restore.sh <file.sql.gz>}"
gzip -t "$file"
compose() { docker compose -f docker-compose.prod.yml --env-file .env.production "$@"; }

read -r -p "This replaces the current database with $file. Type 'restore' to continue: " answer
[ "$answer" = restore ] || exit 1

compose stop backend
# The state just before the restore, in case the wrong file was chosen.
compose run --rm -T --entrypoint bash backup-database /backup.sh now
# Emptied first: tables a newer version added would otherwise stay behind and stop the migrations.
compose exec -T mysql sh -c 'MYSQL_PWD=$MYSQL_ROOT_PASSWORD mysql -uroot -e "DROP DATABASE lawfirm; CREATE DATABASE lawfirm"'
gunzip -c "$file" | compose exec -T mysql sh -c 'MYSQL_PWD=$MYSQL_ROOT_PASSWORD mysql -uroot lawfirm'
# Also returns files that were deleted from the storage since.
compose run --rm -T --entrypoint sh backup-files -c \
  'mc alias set storage http://minio:9000 "$MINIO_ROOT_USER" "$MINIO_ROOT_PASSWORD" > /dev/null && mc mirror --quiet /backups storage/lawfirm-documents'
compose start backend
echo "Restored. Check the site before letting people back in."
