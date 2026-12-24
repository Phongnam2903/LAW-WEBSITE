#!/bin/sh
# Runs inside the backup-files service. Files deleted from the storage stay in the backup.
set -eu

mc alias set storage http://minio:9000 "$MINIO_ROOT_USER" "$MINIO_ROOT_PASSWORD" > /dev/null
mc mb --ignore-existing storage/lawfirm-documents

while true; do
  mc mirror --quiet --overwrite storage/lawfirm-documents /backups || echo "BACKUP FAILED" >&2
  sleep 86400
done
