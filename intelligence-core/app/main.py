from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import JSONResponse
import uvicorn
import os
from dotenv import load_dotenv

from app.api.routes import simulation, frameworks
from app.core.config import settings
from app.utils.logger import logger

# Load environment variables
load_dotenv()

# Create FastAPI app
app = FastAPI(
    title="Cat3na Intelligence Core",
    description="AI-powered regulatory simulation and compliance analysis service",
    version="1.0.0",
    docs_url="/api/v1/docs",
    redoc_url="/api/v1/redoc"
)

# CORS middleware
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],  # Configure appropriately for production
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

# Include API routes
app.include_router(simulation.router, prefix="/api/v1", tags=["simulation"])
app.include_router(frameworks.router, prefix="/api/v1", tags=["frameworks"])

@app.get("/")
async def root():
    """Health check endpoint"""
    return {
        "service": "Cat3na Intelligence Core",
        "version": "1.0.0",
        "status": "operational",
        "endpoints": {
            "docs": "/api/v1/docs",
            "simulation": "/api/v1/simulate/regulatory",
            "frameworks": "/api/v1/frameworks"
        }
    }

@app.get("/health")
async def health_check():
    """Detailed health check"""
    return {
        "status": "healthy",
        "service": "intelligence-core",
        "version": "1.0.0"
    }

@app.exception_handler(Exception)
async def global_exception_handler(request, exc):
    """Global exception handler"""
    logger.error(f"Unhandled exception: {exc}")
    return JSONResponse(
        status_code=500,
        content={"error": "Internal server error", "detail": str(exc)}
    )

if __name__ == "__main__":
    uvicorn.run(
        "app.main:app",
        host="0.0.0.0",
        port=8000,
        reload=True,
        log_level="info"
    ) 