# Oracle Cloud Infrastructure (OCI) Free-Tier Setup Runbook

1. **Create Compartment & VCN (`10.0.0.0/16`):**
   - Public Subnet (`10.0.1.0/24`): Allow ingress TCP `80`, `443` (and WireGuard UDP `51820`).
   - Private Subnet (`10.0.2.0/24`): No public IP; internal traffic only.
2. **Provision Always-Free Compute (`VM.Standard.A1.Flex`):**
   - Image: Ubuntu 24.04 Minimal `aarch64` (`linux/arm64`).
   - Shape: `4 OCPUs`, `24 GB RAM`, `100 GB` Boot Volume (within Always Free `200 GB` ceiling).
3. **Hardening & SSH:**
   - Disable root password SSH; configure OCI Bastion or WireGuard VPN before opening `/api/v1/admin/*` outside VPN.
4. **Deploy Stack:**
   - Install Docker Engine + Docker Compose v2.
   - Copy `.env.example` -> `.env`, generate strong 64-char secrets (`openssl rand -hex 32`).
   - Run `docker compose -f infra/oci/docker-compose.prod.yml up -d --build`.
   - Run Prisma DB migration: `docker exec dd_api npx --workspace=apps/api prisma migrate deploy`.
5. **Email OTP (SPF / DKIM / DMARC):**
   - Configure OCI Email Delivery (or Resend/Brevo) for your domain and set `SMTP_*` env vars.
6. **Nightly Encrypted Backups:**
   - Create Always Free OCI Object Storage bucket `daily-diary-pg-backups` (Standard, Private).
   - Add cron (`02:00 UTC`): `0 2 * * * BACKUP_ENC_PASSPHRASE=... /opt/daily-diary-ai/infra/oci/scripts/backup-pg-to-oci.sh`.
