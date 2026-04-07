from pydantic_settings import BaseSettings
from typing import Optional
import os

class Settings(BaseSettings):
    # Application settings
    app_name: str = "Cat3na Intelligence Core"
    app_version: str = "1.0.0"
    debug: bool = False
    
    # Database settings
    database_url: Optional[str] = os.getenv("DATABASE_URL", "postgresql://localhost/intelligence_core")
    mongodb_url: Optional[str] = os.getenv("MONGODB_URL", "mongodb://localhost:27017/intelligence_core")
    
    # External API settings
    node_api_url: str = os.getenv("NODE_API_URL", "http://localhost:3000")
    
    # Security settings
    secret_key: str = os.getenv("SECRET_KEY", "your-secret-key-here")
    algorithm: str = "HS256"
    access_token_expire_minutes: int = 30
    
    # Logging settings
    log_level: str = os.getenv("LOG_LEVEL", "INFO")
    
    # Simulation settings
    max_simulation_time: int = 300  # 5 minutes
    max_concurrent_simulations: int = 10
    
    class Config:
        env_file = ".env"

# Create settings instance
settings = Settings() 