#!/usr/bin/env bash
# Runs inside the backup-database service. `bash /backup.sh now` makes one dump and exits.
set -euo pipefail

KEEP=14

dump() {
  local file="/backups/lawfirm-$(date +%Y%m%d-%H%M%S).sql.gz"
  # Under a temporary name first, so an interrupted dump is never taken for a good one.
  if mysqldump -h mysql -uroot --single-transaction --no-tablespaces --routines lawfirm | gzip > "$file.part"; then
    mv "$file.part" "$file"
    echo "Backed up to $file"
    ls -1 /backups/lawfirm-*.sql.gz | sort -r | tail -n +$((KEEP + 1)) | while read -r old; do rm -- "$old"; done
  else
    rm -f "$file.part"
    echo "BACKUP FAILED" >&2
    return 1
  fi
}

if [ "${1:-}" = now ]; then
  dump
  exit
fi

while true; do
  sleep $(( $(date -d 'tomorrow 02:00' +%s) - $(date +%s) ))
  dump || true
done
