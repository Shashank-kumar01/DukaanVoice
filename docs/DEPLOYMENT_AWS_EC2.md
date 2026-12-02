# DukaanVoice – AWS EC2 Direct Linux Deployment Guide (Without Docker)

This guide documents the complete, step-by-step procedure for deploying **DukaanVoice** directly on an **AWS EC2 Linux instance** (Ubuntu 22.04 LTS or Ubuntu 24.04 LTS) as a native system service, **without using Docker or containerization tools**.

---

## 1. Architecture Overview

```
                      Internet
                         │
                 HTTPS (Port 443)
                         ▼
        ┌──────────────────────────────────┐
        │ AWS EC2 Linux Instance           │
        │                                  │
        │   ┌──────────────────────────┐   │
        │   │ Nginx Reverse Proxy      │   │
        │   │ (Let's Encrypt SSL Cert) │   │
        │   └────────────┬─────────────┘   │
        │                │ HTTP (127.0.0.1:8080)
        │                ▼                 │
        │   ┌──────────────────────────┐   │
        │   │ DukaanVoice Spring Boot  │   │
        │   │ (Java 21 Fat JAR)        │   │
        │   │ - Static Assets (HTML/JS)│   │
        │   │ - REST API (/api/*)      │   │
        │   │ - Gemini AI Client       │   │
        │   │ - Flyway Migrations      │   │
        │   └────────────┬─────────────┘   │
        │                │ JDBC (127.0.0.1:3306)
        │                ▼                 │
        │   ┌──────────────────────────┐   │
        │   │ MySQL 8.0 Server         │   │
        │   │ (InnoDB, utf8mb4)        │   │
        │   └──────────────────────────┘   │
        └──────────────────────────────────┘
                         │
              HTTPS TLS 1.3 (Outgoing)
                         ▼
             Google AI Studio (Gemini)
```

### Why HTTPS is Strictly Required
The **Web Speech API** (`webkitSpeechRecognition` / `SpeechRecognition`) used for Hindi/English voice input is strictly gated by the browser's **Secure Context** standard. Browsers completely block microphone access on plain HTTP (`http://`). An SSL-terminating reverse proxy (Nginx with Let's Encrypt) is mandatory for voice commands to function.

---

## 2. AWS EC2 Provisioning & Security Group

### Recommended Instance Types
- **Recommended:** `t4g.small` (AWS Graviton2, 2 vCPU, 2 GB RAM) — Cost: ~$12/month (highest cost-performance).
- **Alternative:** `t3.small` (x86_64, 2 vCPU, 2 GB RAM) — Cost: ~$15/month.
- **Budget / Minimal:** `t3.micro` (2 vCPU, 1 GB RAM) — Requires adding a 2 GB swap file for Java 21 + MySQL 8.
- **Storage:** 20 GB – 30 GB gp3 SSD.

### AWS EC2 Security Group Inbound Rules

| Type | Port Range | Source | Description |
|---|---|---|---|
| **SSH** | `22` | `Your-Office-or-Home-IP/32` | Administrative SSH access only (never open 0.0.0.0/0) |
| **HTTP** | `80` | `0.0.0.0/0` | Let's Encrypt challenge & automatic HTTP → HTTPS redirect |
| **HTTPS** | `443` | `0.0.0.0/0` | Secure public traffic for shopkeepers |

> [!WARNING]
> **Never open Port 8080 or Port 3306 in your AWS Security Group.**  
> Spring Boot and MySQL must only listen on the local loopback interface (`127.0.0.1`).

---

## 3. Step-by-Step Server Setup

Connect to your EC2 instance via SSH:
```bash
ssh -i your-key.pem ubuntu@your-ec2-public-ip
```

### Step 3.1: System Update & Dependencies

```bash
sudo apt update && sudo apt upgrade -y
sudo apt install -y openjdk-21-jre-headless mysql-server nginx certbot python3-certbot-nginx curl ufw
```

Verify Java 21 is installed:
```bash
java -version
# Expected output: openjdk version "21.x.x" ...
```

---

### Step 3.2: Configure Swap Space (Crucial for 1GB - 2GB RAM Instances)

If your EC2 instance has 1 GB or 2 GB RAM, enable a 2 GB swap file to prevent the Linux kernel OOM-killer from terminating the JVM during memory spikes:

```bash
sudo fallocate -l 2G /swapfile
sudo chmod 600 /swapfile
sudo mkswap /swapfile
sudo swapon /swapfile

# Persist swap on reboot
echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab
```

---

### Step 3.3: MySQL 8 Configuration & Database Creation

1. Secure your MySQL installation:
```bash
sudo mysql_secure_installation
```

2. Configure MySQL to enforce `utf8mb4` encoding (required for Devanagari Hindi text). Edit the MySQL configuration:
```bash
sudo tee /etc/mysql/conf.d/dukaanvoice.cnf << 'EOF'
[mysqld]
character-set-server = utf8mb4
collation-server = utf8mb4_unicode_ci
bind-address = 127.0.0.1
max_connections = 50
innodb_buffer_pool_size = 256M
EOF

sudo systemctl restart mysql
```

3. Log into MySQL and create the application database and user:
```bash
sudo mysql
```

Run the following SQL commands inside the MySQL prompt (replace `STRONG_DB_PASSWORD_HERE` with a secure random password):
```sql
CREATE DATABASE dukaanvoice_db 
  CHARACTER SET utf8mb4 
  COLLATE utf8mb4_unicode_ci;

CREATE USER 'dukaanvoice_user'@'127.0.0.1' IDENTIFIED BY 'STRONG_DB_PASSWORD_HERE';

GRANT ALL PRIVILEGES ON dukaanvoice_db.* TO 'dukaanvoice_user'@'127.0.0.1';
FLUSH PRIVILEGES;
EXIT;
```

Test your new database user:
```bash
mysql -u dukaanvoice_user -p -h 127.0.0.1 dukaanvoice_db
# Enter password and verify connection succeeds, then type 'EXIT;'
```

---

### Step 3.4: Dedicated System User & Directory Setup

Never run web applications as `root`. Create a dedicated, non-login system user for DukaanVoice:

```bash
# Create system user and group
sudo useradd -r -s /bin/false dukaanvoice

# Create application and logging directories
sudo mkdir -p /opt/dukaanvoice
sudo mkdir -p /etc/dukaanvoice
sudo mkdir -p /var/log/dukaanvoice

sudo chown -R dukaanvoice:dukaanvoice /opt/dukaanvoice
sudo chown -R dukaanvoice:dukaanvoice /var/log/dukaanvoice
sudo chmod 750 /opt/dukaanvoice /var/log/dukaanvoice
```

---

### Step 3.5: Transfer Production JAR to Server

On your local development machine, transfer the built JAR to the EC2 server:

```powershell
# Run from your local machine:
scp -i your-key.pem backend/target/dukaanvoice-backend-1.0.0-SNAPSHOT.jar ubuntu@your-ec2-public-ip:/tmp/dukaanvoice.jar
```

On the EC2 instance, move it to `/opt/dukaanvoice/app.jar` and fix ownership:
```bash
sudo mv /tmp/dukaanvoice.jar /opt/dukaanvoice/app.jar
sudo chown dukaanvoice:dukaanvoice /opt/dukaanvoice/app.jar
sudo chmod 500 /opt/dukaanvoice/app.jar
```

---

### Step 3.6: Configure Production Environment Variables

Generate a cryptographically secure 256-bit JWT secret:
```bash
openssl rand -hex 32
```

Create `/etc/dukaanvoice/dukaanvoice.env`:
```bash
sudo nano /etc/dukaanvoice/dukaanvoice.env
```

Paste the following configuration (replace placeholders with your real values):
```ini
# =============================================================================
# DukaanVoice Production Environment Variables
# =============================================================================
SPRING_PROFILES_ACTIVE=prod
PORT=8080

# Database Configuration (Local MySQL)
SPRING_DATASOURCE_URL=jdbc:mysql://127.0.0.1:3306/dukaanvoice_db?useSSL=false&serverTimezone=UTC&forceConnectionTimeZoneToSession=true&allowPublicKeyRetrieval=true
SPRING_DATASOURCE_USERNAME=dukaanvoice_user
SPRING_DATASOURCE_PASSWORD=STRONG_DB_PASSWORD_HERE

# Connection Pool Tuning (HikariCP)
DB_POOL_MAX_SIZE=10
DB_POOL_MIN_IDLE=3
DB_POOL_IDLE_TIMEOUT=300000
DB_POOL_CONN_TIMEOUT=20000

# Flyway Database Migration
FLYWAY_ENABLED=true

# Security & JWT Configuration (Must be >= 32 characters)
JWT_SECRET=PASTE_GENERATED_64_CHAR_HEX_HERE
JWT_EXPIRATION_MS=86400000

# Google Gemini API Configuration
GEMINI_API_KEY=AIzaSy_YOUR_ACTUAL_GEMINI_API_KEY_HERE
GEMINI_MODEL=gemini-3.8-flash

# Application Timezone
DUKAANVOICE_TIMEZONE=Asia/Kolkata
```

Secure the environment file so only `root` and `dukaanvoice` can read it:
```bash
sudo chown root:dukaanvoice /etc/dukaanvoice/dukaanvoice.env
sudo chmod 640 /etc/dukaanvoice/dukaanvoice.env
```

---

### Step 3.7: Create Systemd Service Unit

Create `/etc/systemd/system/dukaanvoice.service`:
```bash
sudo nano /etc/systemd/system/dukaanvoice.service
```

Paste the following systemd service configuration:
```ini
[Unit]
Description=DukaanVoice Multilingual AI Business Management Application
After=syslog.target network.target mysql.service
Wants=mysql.service

[Service]
Type=simple
User=dukaanvoice
Group=dukaanvoice

WorkingDirectory=/opt/dukaanvoice
EnvironmentFile=/etc/dukaanvoice/dukaanvoice.env

# JVM Memory Tuning: allocate 512MB heap on 2GB instances
ExecStart=/usr/bin/java \
    -Xms256m \
    -Xmx768m \
    -XX:+UseG1GC \
    -XX:+ExitOnOutOfMemoryError \
    -Djava.security.egd=file:/dev/./urandom \
    -jar /opt/dukaanvoice/app.jar

# Restart on failure with backoff
Restart=always
RestartSec=10s

# Process security hardening
NoNewPrivileges=true
ProtectSystem=full
ProtectHome=true
PrivateTmp=true

# Logging
StandardOutput=append:/var/log/dukaanvoice/app.log
StandardError=append:/var/log/dukaanvoice/app-error.log

[Install]
WantedBy=multi-user.target
```

Reload systemd and start DukaanVoice:
```bash
sudo systemctl daemon-reload
sudo systemctl enable dukaanvoice.service
sudo systemctl start dukaanvoice.service
```

Check the service status:
```bash
sudo systemctl status dukaanvoice.service
```

Monitor application startup logs:
```bash
sudo journalctl -u dukaanvoice.service -f
# Or view application log:
tail -f /var/log/dukaanvoice/app.log
```

Verify that Flyway ran migrations and the health endpoint responds:
```bash
curl http://127.0.0.1:8080/api/health
# Expected: {"app":"DukaanVoice Backend","version":"1.0.0","tagline":"Your business. Your language. Just speak.","status":"UP","database":"UP"}
```

---

### Step 3.8: Configure Nginx Reverse Proxy & Let's Encrypt SSL

1. Ensure your domain's DNS `A` record points to your EC2 Public IP address (e.g. `dukaan.yourdomain.com` → `EC2_PUBLIC_IP`).

2. Remove default Nginx configuration and create a new site config:
```bash
sudo nano /etc/nginx/sites-available/dukaanvoice
```

Paste the following Nginx configuration (replace `dukaan.yourdomain.com` with your real domain):
```nginx
server {
    listen 80;
    listen [::]:80;
    server_name dukaan.yourdomain.com;

    # Client body limit for standard payload transfers
    client_max_body_size 10M;

    location / {
        proxy_pass http://127.0.0.1:8080;
        
        # Forward standard proxy headers for Spring Boot
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_set_header X-Forwarded-Port $server_port;

        # WebSocket support (for speech / real-time streaming)
        proxy_http_version 1.1;
        proxy_set_header Upgrade $http_upgrade;
        proxy_set_header Connection "upgrade";

        # Timeouts
        proxy_connect_timeout 60s;
        proxy_send_timeout 60s;
        proxy_read_timeout 60s;
    }
}
```

3. Enable the site and test Nginx configuration:
```bash
sudo ln -sf /etc/nginx/sites-available/dukaanvoice /etc/nginx/sites-enabled/
sudo rm -f /etc/nginx/sites-enabled/default
sudo nginx -t
sudo systemctl restart nginx
```

4. Obtain and install free SSL certificate via Let's Encrypt Certbot:
```bash
sudo certbot --nginx -d dukaan.yourdomain.com
```
Follow the interactive prompts:
- Provide your email for renewal notices.
- Agree to terms of service.
- Certbot will automatically install the certificate, configure HTTPS, and set up automatic HTTP → HTTPS redirection.

5. Test automatic certificate renewal:
```bash
sudo certbot renew --dry-run
```

---

### Step 3.9: Configure Server Firewall (UFW)

Protect the EC2 host using Ubuntu's Uncomplicated Firewall:
```bash
sudo ufw default deny incoming
sudo ufw default allow outgoing
sudo ufw allow 22/tcp    # SSH
sudo ufw allow 80/tcp    # HTTP
sudo ufw allow 443/tcp   # HTTPS
sudo ufw enable
```

Verify firewall status:
```bash
sudo ufw status verbose
```

---

## 4. Post-Deployment Verification Checklist

After completing the steps above, run these verification commands on the server and from your browser:

1. **Check Local Health API:**
   ```bash
   curl -s http://127.0.0.1:8080/api/health
   ```
   *Expected:* `{"status":"UP","database":"UP"}`

2. **Check Public HTTPS Endpoint:**
   ```bash
   curl -I https://dukaan.yourdomain.com/
   ```
   *Expected:* `HTTP/2 200` with headers `strict-transport-security`, `x-frame-options: DENY`, `content-security-policy`, and `permissions-policy: microphone=(self)`.

3. **Check Live Speech Recognition in Mobile Browser:**
   - Open `https://dukaan.yourdomain.com/login.html` on Chrome for Android or Safari for iOS.
   - Log in or register.
   - Click the floating microphone button (FAB).
   - Verify the browser displays the permission prompt: *"Allow dukaan.yourdomain.com to use your microphone?"*.
   - Speak a command: *"रमेश को 500 का सामान दिया"* or *"Received 1000 from Priya"*.
   - Verify speech recognition captures text and opens the confirmation card.

4. **Verify Database Flyway Status:**
   ```bash
   mysql -u dukaanvoice_user -p -h 127.0.0.1 -e "SELECT version, description, success FROM dukaanvoice_db.flyway_schema_history;"
   ```
   *Expected:* All 4 migrations (`V1`, `V2`, `V3`, `V4`) marked with `success = 1`.

---

## 5. Maintenance, Updates & Backups

### Updating the Application (New JAR Deployment)
When you build a new version of `dukaanvoice-backend-1.0.0-SNAPSHOT.jar`:
```bash
# 1. Transfer new JAR to /tmp
scp -i your-key.pem backend/target/dukaanvoice-backend-1.0.0-SNAPSHOT.jar ubuntu@ec2-ip:/tmp/dukaanvoice.jar

# 2. On the server: replace and restart
sudo systemctl stop dukaanvoice
sudo mv /tmp/dukaanvoice.jar /opt/dukaanvoice/app.jar
sudo chown dukaanvoice:dukaanvoice /opt/dukaanvoice/app.jar
sudo chmod 500 /opt/dukaanvoice/app.jar
sudo systemctl start dukaanvoice
sudo journalctl -u dukaanvoice -f
```

### Automated Daily Database Backups
Create a backup script `/opt/dukaanvoice/backup.sh`:
```bash
sudo tee /opt/dukaanvoice/backup.sh << 'EOF'
#!/bin/bash
BACKUP_DIR="/var/backups/dukaanvoice"
DATE=$(date +"%Y%m%d_%H%M%S")
mkdir -p "$BACKUP_DIR"

mysqldump -u dukaanvoice_user -p'STRONG_DB_PASSWORD_HERE' -h 127.0.0.1 dukaanvoice_db | gzip > "$BACKUP_DIR/db_$DATE.sql.gz"

# Keep last 14 days of backups
find "$BACKUP_DIR" -type f -name "*.sql.gz" -mtime +14 -delete
EOF

sudo chmod 700 /opt/dukaanvoice/backup.sh
```

Add a daily cron job (runs every day at 2:00 AM IST / 20:30 UTC):
```bash
(crontab -l 2>/dev/null; echo "30 20 * * * /opt/dukaanvoice/backup.sh") | crontab -
```
