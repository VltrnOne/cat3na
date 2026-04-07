import logging
import sys
from typing import Any, Optional
from app.core.config import settings

# Configure logging
logging.basicConfig(
    level=getattr(logging, settings.log_level.upper()),
    format="%(asctime)s - %(name)s - %(levelname)s - %(message)s",
    handlers=[
        logging.StreamHandler(sys.stdout),
        logging.FileHandler("intelligence_core.log")
    ]
)

# Create logger instance
logger = logging.getLogger("intelligence_core")

def log_simulation_start(simulation_id: str, product_type: str, framework: str):
    """Log simulation start"""
    logger.info(f"Starting simulation {simulation_id} for {product_type} with framework {framework}")

def log_simulation_complete(simulation_id: str, duration: float, risk_score: float):
    """Log simulation completion"""
    logger.info(f"Simulation {simulation_id} completed in {duration:.2f}s with risk score {risk_score:.2f}")

def log_compliance_check(check_name: str, result: bool, details: Optional[str] = None):
    """Log compliance check result"""
    status = "PASS" if result else "FAIL"
    message = f"Compliance check '{check_name}': {status}"
    if details:
        message += f" - {details}"
    
    if result:
        logger.info(message)
    else:
        logger.warning(message)

def log_error(error: str, context: Optional[dict] = None):
    """Log error with context"""
    message = f"Error: {error}"
    if context:
        message += f" | Context: {context}"
    logger.error(message)

def log_api_request(method: str, endpoint: str, status_code: int, duration: float):
    """Log API request details"""
    logger.info(f"API {method} {endpoint} - {status_code} ({duration:.3f}s)") 