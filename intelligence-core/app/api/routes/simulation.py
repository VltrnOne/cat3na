from fastapi import APIRouter, HTTPException, Depends
from typing import List, Optional
import time

from app.models.simulation import (
    SimulationRequest, SimulationResponse, ComplianceReport,
    FinancialProduct, RegulatoryFramework
)
from app.core.simulation_engine import SimulationEngine
from app.services.framework_service import FrameworkService
from app.utils.logger import logger, log_api_request

router = APIRouter()

# Initialize services
simulation_engine = SimulationEngine()
framework_service = FrameworkService()

@router.post("/simulate/regulatory", response_model=SimulationResponse)
async def run_regulatory_simulation(request: SimulationRequest):
    """
    Run regulatory compliance simulation
    
    This endpoint analyzes a financial product against a regulatory framework
    and returns a detailed compliance report.
    """
    start_time = time.time()
    
    try:
        # Get the regulatory framework
        framework = await framework_service.get_framework(request.framework_id)
        if not framework:
            raise HTTPException(
                status_code=404, 
                detail=f"Regulatory framework '{request.framework_id}' not found"
            )
        
        # Run simulation
        report = await simulation_engine.run_simulation(
            product=request.product,
            framework=framework
        )
        
        processing_time = time.time() - start_time
        log_api_request("POST", "/simulate/regulatory", 200, processing_time)
        
        return SimulationResponse(
            success=True,
            simulation_id=report.simulation_id,
            report=report,
            processing_time=processing_time
        )
        
    except HTTPException:
        raise
    except Exception as e:
        logger.error(f"Simulation failed: {str(e)}")
        processing_time = time.time() - start_time
        log_api_request("POST", "/simulate/regulatory", 500, processing_time)
        
        raise HTTPException(
            status_code=500,
            detail=f"Simulation failed: {str(e)}"
        )

@router.get("/simulate/history", response_model=List[ComplianceReport])
async def get_simulation_history():
    """
    Get simulation history
    
    Returns a list of all previous simulations.
    """
    try:
        history = simulation_engine.get_simulation_history()
        return list(history.values())
    except Exception as e:
        logger.error(f"Failed to get simulation history: {str(e)}")
        raise HTTPException(
            status_code=500,
            detail="Failed to retrieve simulation history"
        )

@router.get("/simulate/{simulation_id}", response_model=ComplianceReport)
async def get_simulation_by_id(simulation_id: str):
    """
    Get specific simulation by ID
    
    Returns the compliance report for a specific simulation.
    """
    try:
        report = simulation_engine.get_simulation_by_id(simulation_id)
        if not report:
            raise HTTPException(
                status_code=404,
                detail=f"Simulation '{simulation_id}' not found"
            )
        return report
    except HTTPException:
        raise
    except Exception as e:
        logger.error(f"Failed to get simulation {simulation_id}: {str(e)}")
        raise HTTPException(
            status_code=500,
            detail="Failed to retrieve simulation"
        )

@router.post("/simulate/batch", response_model=List[SimulationResponse])
async def run_batch_simulation(requests: List[SimulationRequest]):
    """
    Run batch regulatory simulations
    
    Runs multiple simulations in parallel and returns results for all.
    """
    start_time = time.time()
    results = []
    
    try:
        for request in requests:
            try:
                # Get the regulatory framework
                framework = await framework_service.get_framework(request.framework_id)
                if not framework:
                    results.append(SimulationResponse(
                        success=False,
                        simulation_id="",
                        error=f"Framework '{request.framework_id}' not found",
                        processing_time=0
                    ))
                    continue
                
                # Run simulation
                report = await simulation_engine.run_simulation(
                    product=request.product,
                    framework=framework
                )
                
                results.append(SimulationResponse(
                    success=True,
                    simulation_id=report.simulation_id,
                    report=report,
                    processing_time=time.time() - start_time
                ))
                
            except Exception as e:
                results.append(SimulationResponse(
                    success=False,
                    simulation_id="",
                    error=str(e),
                    processing_time=time.time() - start_time
                ))
        
        processing_time = time.time() - start_time
        log_api_request("POST", "/simulate/batch", 200, processing_time)
        
        return results
        
    except Exception as e:
        logger.error(f"Batch simulation failed: {str(e)}")
        processing_time = time.time() - start_time
        log_api_request("POST", "/simulate/batch", 500, processing_time)
        
        raise HTTPException(
            status_code=500,
            detail=f"Batch simulation failed: {str(e)}"
        ) 