# Cat3na Backend Deployment Guide

This guide covers deployment options for the Cat3na backend across different environments and platforms.

## 🚀 Quick Start

### Local Development

1. **Clone and setup:**
   ```bash
   git clone <repository-url>
   cd cat3na-backend
   npm install
   cp env.example .env
   ```

2. **Configure environment:**
   ```bash
   # Edit .env with your settings
   nano .env
   ```

3. **Setup database:**
   ```bash
   # Create database
   mysql -u root -p
   CREATE DATABASE cat3na_db;
   
   # Run migrations
   npm run db:migrate
   
   # Seed data (optional)
   npm run db:seed
   ```

4. **Start development server:**
   ```bash
   npm run dev
   ```

### Docker Development

1. **Start with Docker Compose:**
   ```bash
   docker-compose up -d
   ```

2. **Access services:**
   - API: http://localhost:3000
   - phpMyAdmin: http://localhost:8080

## 🏗️ Production Deployment

### Option 1: Traditional Server (Ubuntu/CentOS)

#### Prerequisites
- Ubuntu 20.04+ or CentOS 8+
- Node.js 18+
- MySQL 8.0+
- Nginx
- PM2 (for process management)

#### Installation Steps

1. **Server setup:**
   ```bash
   # Update system
   sudo apt update && sudo apt upgrade -y
   
   # Install Node.js
   curl -fsSL https://deb.nodesource.com/setup_18.x | sudo -E bash -
   sudo apt-get install -y nodejs
   
   # Install MySQL
   sudo apt install mysql-server -y
   sudo mysql_secure_installation
   
   # Install Nginx
   sudo apt install nginx -y
   ```

2. **Application deployment:**
   ```bash
   # Clone repository
   git clone <repository-url> /var/www/cat3na-backend
   cd /var/www/cat3na-backend
   
   # Install dependencies
   npm ci --only=production
   
   # Build application
   npm run build
   
   # Setup environment
   cp env.example .env
   nano .env
   ```

3. **Database setup:**
   ```bash
   # Create database and user
   sudo mysql -u root -p
   CREATE DATABASE cat3na_db;
   CREATE USER 'cat3na_user'@'localhost' IDENTIFIED BY 'secure_password';
   GRANT ALL PRIVILEGES ON cat3na_db.* TO 'cat3na_user'@'localhost';
   FLUSH PRIVILEGES;
   EXIT;
   
   # Run migrations
   npm run db:migrate
   ```

4. **PM2 setup:**
   ```bash
   # Install PM2
   sudo npm install -g pm2
   
   # Start application
   pm2 start dist/index.js --name "cat3na-backend"
   
   # Save PM2 configuration
   pm2 save
   pm2 startup
   ```

5. **Nginx configuration:**
   ```bash
   # Create Nginx config
   sudo nano /etc/nginx/sites-available/cat3na-backend
   ```

   ```nginx
   server {
       listen 80;
       server_name api.cat3na.com;
       
       location / {
           proxy_pass http://localhost:3000;
           proxy_http_version 1.1;
           proxy_set_header Upgrade $http_upgrade;
           proxy_set_header Connection 'upgrade';
           proxy_set_header Host $host;
           proxy_set_header X-Real-IP $remote_addr;
           proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
           proxy_set_header X-Forwarded-Proto $scheme;
           proxy_cache_bypass $http_upgrade;
       }
   }
   ```

   ```bash
   # Enable site
   sudo ln -s /etc/nginx/sites-available/cat3na-backend /etc/nginx/sites-enabled/
   sudo nginx -t
   sudo systemctl restart nginx
   ```

6. **SSL setup (Let's Encrypt):**
   ```bash
   # Install Certbot
   sudo apt install certbot python3-certbot-nginx -y
   
   # Get SSL certificate
   sudo certbot --nginx -d api.cat3na.com
   ```

### Option 2: Docker Production

1. **Create production Dockerfile:**
   ```dockerfile
   FROM node:18-alpine
   WORKDIR /app
   COPY package*.json ./
   RUN npm ci --only=production
   COPY . .
   RUN npm run build
   EXPOSE 3000
   CMD ["npm", "start"]
   ```

2. **Docker Compose for production:**
   ```yaml
   version: '3.8'
   services:
     app:
       build: .
       ports:
         - "3000:3000"
       environment:
         - NODE_ENV=production
         - DB_HOST=mysql
         - DB_PORT=3306
         - DB_NAME=cat3na_db
         - DB_USER=cat3na_user
         - DB_PASSWORD=${DB_PASSWORD}
         - JWT_SECRET=${JWT_SECRET}
       depends_on:
         - mysql
       restart: unless-stopped
       networks:
         - cat3na-network
   
     mysql:
       image: mysql:8.0
       environment:
         - MYSQL_ROOT_PASSWORD=${MYSQL_ROOT_PASSWORD}
         - MYSQL_DATABASE=cat3na_db
         - MYSQL_USER=cat3na_user
         - MYSQL_PASSWORD=${DB_PASSWORD}
       volumes:
         - mysql_data:/var/lib/mysql
       restart: unless-stopped
       networks:
         - cat3na-network
   
   volumes:
     mysql_data:
   
   networks:
     cat3na-network:
       driver: bridge
   ```

3. **Deploy with Docker:**
   ```bash
   # Create .env file
   cp env.example .env
   nano .env
   
   # Deploy
   docker-compose -f docker-compose.prod.yml up -d
   ```

### Option 3: Cloud Platforms

#### AWS Deployment

1. **EC2 Setup:**
   ```bash
   # Launch EC2 instance (Ubuntu 20.04)
   # Connect via SSH
   ssh -i your-key.pem ubuntu@your-ec2-ip
   
   # Follow traditional server setup above
   ```

2. **RDS Database:**
   - Create RDS MySQL instance
   - Update environment variables
   - Configure security groups

3. **Load Balancer:**
   - Create Application Load Balancer
   - Configure target groups
   - Setup SSL certificates

#### Google Cloud Platform

1. **App Engine:**
   ```yaml
   # app.yaml
   runtime: nodejs18
   env: standard
   instance_class: F1
   
   env_variables:
     NODE_ENV: production
     DB_HOST: /cloudsql/project:region:instance
   
   beta_settings:
     cloud_sql_instances: project:region:instance
   ```

2. **Cloud SQL:**
   - Create MySQL instance
   - Configure connection
   - Run migrations

#### Azure

1. **App Service:**
   ```bash
   # Deploy to Azure App Service
   az webapp up --name cat3na-backend --resource-group myResourceGroup
   ```

2. **Azure Database for MySQL:**
   - Create MySQL server
   - Configure firewall rules
   - Update connection strings

### Option 4: Platform-as-a-Service

#### Heroku

1. **Create Heroku app:**
   ```bash
   # Install Heroku CLI
   curl https://cli-assets.heroku.com/install.sh | sh
   
   # Login and create app
   heroku login
   heroku create cat3na-backend
   ```

2. **Add MySQL addon:**
   ```bash
   heroku addons:create jawsdb:kitefin
   ```

3. **Deploy:**
   ```bash
   git push heroku main
   ```

4. **Run migrations:**
   ```bash
   heroku run npm run db:migrate
   ```

#### Railway

1. **Connect repository:**
   - Connect GitHub repository
   - Add environment variables
   - Deploy automatically

#### Render

1. **Create service:**
   - Connect GitHub repository
   - Configure build settings
   - Add environment variables

## 🔧 Environment Configuration

### Production Environment Variables

```env
# Server
NODE_ENV=production
PORT=3000
API_VERSION=v1

# Database
DB_HOST=your-db-host
DB_PORT=3306
DB_NAME=cat3na_db
DB_USER=cat3na_user
DB_PASSWORD=secure_password

# Security
JWT_SECRET=your-super-secret-jwt-key
JWT_EXPIRES_IN=24h
BCRYPT_ROUNDS=12

# Web3
WEB3_PROVIDER_URL=https://mainnet.infura.io/v3/YOUR_PROJECT_ID
WEB3_NETWORK_ID=1
CONTRACT_DEPLOYER_PRIVATE_KEY=your-private-key

# Rate Limiting
RATE_LIMIT_WINDOW_MS=900000
RATE_LIMIT_MAX_REQUESTS=100

# Logging
LOG_LEVEL=info
LOG_FILE_PATH=./logs/app.log

# CORS
ALLOWED_ORIGINS=https://cat3na.com,https://www.cat3na.com
```

## 🔒 Security Checklist

- [ ] Use strong JWT secrets
- [ ] Enable HTTPS/SSL
- [ ] Configure firewall rules
- [ ] Set up database backups
- [ ] Enable audit logging
- [ ] Configure rate limiting
- [ ] Set up monitoring
- [ ] Regular security updates
- [ ] Database encryption at rest
- [ ] Network security groups

## 📊 Monitoring & Logging

### Application Monitoring

1. **PM2 Monitoring:**
   ```bash
   pm2 monit
   pm2 logs
   ```

2. **Nginx Logs:**
   ```bash
   sudo tail -f /var/log/nginx/access.log
   sudo tail -f /var/log/nginx/error.log
   ```

3. **Application Logs:**
   ```bash
   tail -f logs/app.log
   tail -f logs/error.log
   ```

### Health Checks

1. **Application Health:**
   ```bash
   curl https://api.cat3na.com/health
   ```

2. **Database Health:**
   ```bash
   mysql -u cat3na_user -p -e "SELECT 1;"
   ```

## 🔄 CI/CD Pipeline

### GitHub Actions

The repository includes a CI/CD pipeline that:

1. **Runs tests** on every push
2. **Security audits** for vulnerabilities
3. **Builds application** for deployment
4. **Deploys** to production on main branch

### Manual Deployment

```bash
# Build application
npm run build

# Run tests
npm test

# Deploy
npm start
```

## 🚨 Troubleshooting

### Common Issues

1. **Database Connection:**
   ```bash
   # Test connection
   npm run db:migrate
   ```

2. **Port Conflicts:**
   ```bash
   # Check port usage
   sudo netstat -tulpn | grep :3000
   ```

3. **Memory Issues:**
   ```bash
   # Monitor memory usage
   pm2 monit
   ```

4. **SSL Issues:**
   ```bash
   # Test SSL configuration
   openssl s_client -connect api.cat3na.com:443
   ```

### Log Analysis

```bash
# Application errors
grep ERROR logs/app.log

# Database errors
grep "ER_" logs/app.log

# Performance issues
grep "slow" logs/app.log
```

## 📞 Support

For deployment support:

- **Email:** devops@cat3na.com
- **Documentation:** https://docs.cat3na.com/deployment
- **Status Page:** https://status.cat3na.com 