#!/bin/bash

echo "🔐 Cat3na Backend - MySQL Password Update"
echo "=========================================="
echo ""
echo "Please enter your MySQL password from SiteGround:"
read -s mysql_password

# Update the .env file with the new password
sed -i '' "s/DB_PASSWORD=.*/DB_PASSWORD=$mysql_password/" .env

echo ""
echo "✅ Password updated in .env file"
echo ""
echo "Testing database connection..."
echo ""

# Test the connection
npm run build
node dist/database/test-connection.js 