#!/bin/bash

# Cat3na Intelligence Core Startup Script

echo "🚀 Starting Cat3na Intelligence Core..."

# Check if Python is installed
if ! command -v python3 &> /dev/null; then
    echo "❌ Python 3 is not installed. Please install Python 3.10+"
    exit 1
fi

# Check if pip is installed
if ! command -v pip3 &> /dev/null; then
    echo "❌ pip3 is not installed. Please install pip"
    exit 1
fi

# Check if virtual environment exists, create if not
if [ ! -d "venv" ]; then
    echo "📦 Creating virtual environment..."
    python3 -m venv venv
fi

# Activate virtual environment
echo "🔧 Activating virtual environment..."
source venv/bin/activate

# Install dependencies
echo "📥 Installing dependencies..."
pip install -r requirements.txt

# Set environment variables
export DATABASE_URL=${DATABASE_URL:-"postgresql://intelligence_user:intelligence_pass@localhost:5432/intelligence_core"}
export MONGODB_URL=${MONGODB_URL:-"mongodb://localhost:27017/intelligence_core"}
export NODE_API_URL=${NODE_API_URL:-"http://localhost:3000"}
export LOG_LEVEL=${LOG_LEVEL:-"INFO"}

echo "⚙️  Environment variables:"
echo "   DATABASE_URL: $DATABASE_URL"
echo "   MONGODB_URL: $MONGODB_URL"
echo "   NODE_API_URL: $NODE_API_URL"
echo "   LOG_LEVEL: $LOG_LEVEL"

# Start the service
echo "🚀 Starting Intelligence Core service on http://localhost:8000"
echo "📚 API Documentation: http://localhost:8000/api/v1/docs"
echo "🔍 Health Check: http://localhost:8000/health"

python -m uvicorn app.main:app --host 0.0.0.0 --port 8000 --reload 