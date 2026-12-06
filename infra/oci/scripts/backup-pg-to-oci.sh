#!/usr/bin/env bash
set -euo pipefail

# Nightly encrypted PostgreSQL backup -> OCI Object Storage (Always Free 20 GB bucket)
TIMESTAMP=$(date -u +"%Y-%m-%dT%H-%M-%SZ")
BACKUP_DIR="/tmp/dd_backups"
RAW_SQL="${BACKUP_DIR}/pg_daily_diary_${TIMESTAMP}.sql.gz"
ENC_FILE="${RAW_SQL}.enc"
BUCKET_NAME="${OCI_BACKUP_BUCKET:-daily-diary-pg-backups}"

mkdir -p "${BACKUP_DIR}"
docker exec dd_postgres pg_dump -U diary_app daily_diary | gzip > "${RAW_SQL}"

# Encrypt with AES-256-CBC + PBKDF2 using backup passphrase from OCI Vault / root env
openssl enc -aes-256-cbc -salt -pbkdf2 -iter 200000 \
  -in "${RAW_SQL}" -out "${ENC_FILE}" -pass env:BACKUP_ENC_PASSPHRASE

oci os object put \
  --bucket-name "${BUCKET_NAME}" \
  --name "postgres/$(basename "${ENC_FILE}")" \
  --file "${ENC_FILE}" \
  --force

rm -f "${RAW_SQL}" "${ENC_FILE}"
echo "Backup uploaded: postgres/$(basename "${ENC_FILE}")"
