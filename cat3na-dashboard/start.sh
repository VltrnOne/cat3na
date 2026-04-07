#!/bin/bash

# Cat3na Enterprise Dashboard Startup Script

echo "🚀 Starting Cat3na Enterprise Dashboard..."

# Check if Node.js is installed
if ! command -v node &> /dev/null; then
    echo "❌ Node.js is not installed. Please install Node.js 16+ first."
    exit 1
fi

# Check if npm is installed
if ! command -v npm &> /dev/null; then
    echo "❌ npm is not installed. Please install npm first."
    exit 1
fi

# Check if we're in the right directory
if [ ! -f "package.json" ]; then
    echo "❌ package.json not found. Please run this script from the cat3na-dashboard directory."
    exit 1
fi

# Install dependencies if node_modules doesn't exist
if [ ! -d "node_modules" ]; then
    echo "📦 Installing dependencies..."
    npm install
fi

# Create .env file if it doesn't exist
if [ ! -f ".env" ]; then
    echo "🔧 Creating .env file..."
    cat > .env << EOF
REACT_APP_API_URL=http://localhost:3000/api/v1
REACT_APP_ENVIRONMENT=development
EOF
    echo "✅ Created .env file with default settings"
fi

# Start the development server
echo "🌐 Starting development server..."
echo "📱 Dashboard will be available at: http://localhost:3000"
echo "🔑 Demo credentials: john@cat3na.com / password123"
echo ""
echo "Press Ctrl+C to stop the server"
echo ""

npm start 