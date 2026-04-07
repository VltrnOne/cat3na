from fastapi import APIRouter, HTTPException
from typing import List, Optional
from app.models.simulation import RegulatoryFramework, Jurisdiction
from app.services.framework_service import FrameworkService
from app.utils.logger import logger, log_api_request
import time

router = APIRouter()

# Initialize service
framework_service = FrameworkService()

@router.get("/frameworks", response_model=List[RegulatoryFramework])
async def get_all_frameworks():
    """
    Get all available regulatory frameworks
    
    Returns a list of all regulatory frameworks available for simulations.
    """
    start_time = time.time()
    
    try:
        frameworks = await framework_service.get_all_frameworks()
        processing_time = time.time() - start_time
        log_api_request("GET", "/frameworks", 200, processing_time)
        return frameworks
    except Exception as e:
        logger.error(f"Failed to get frameworks: {str(e)}")
        processing_time = time.time() - start_time
        log_api_request("GET", "/frameworks", 500, processing_time)
        raise HTTPException(
            status_code=500,
            detail="Failed to retrieve frameworks"
        )

@router.get("/frameworks/{framework_id}", response_model=RegulatoryFramework)
async def get_framework_by_id(framework_id: str):
    """
    Get a specific regulatory framework by ID
    
    Returns the detailed framework information including all rules.
    """
    start_time = time.time()
    
    try:
        framework = await framework_service.get_framework(framework_id)
        if not framework:
            raise HTTPException(
                status_code=404,
                detail=f"Framework '{framework_id}' not found"
            )
        
        processing_time = time.time() - start_time
        log_api_request("GET", f"/frameworks/{framework_id}", 200, processing_time)
        return framework
    except HTTPException:
        raise
    except Exception as e:
        logger.error(f"Failed to get framework {framework_id}: {str(e)}")
        processing_time = time.time() - start_time
        log_api_request("GET", f"/frameworks/{framework_id}", 500, processing_time)
        raise HTTPException(
            status_code=500,
            detail="Failed to retrieve framework"
        )

@router.get("/frameworks/{framework_id}/summary")
async def get_framework_summary(framework_id: str):
    """
    Get a summary of a regulatory framework
    
    Returns a concise summary of the framework without detailed rules.
    """
    start_time = time.time()
    
    try:
        summary = await framework_service.get_framework_summary(framework_id)
        if not summary:
            raise HTTPException(
                status_code=404,
                detail=f"Framework '{framework_id}' not found"
            )
        
        processing_time = time.time() - start_time
        log_api_request("GET", f"/frameworks/{framework_id}/summary", 200, processing_time)
        return summary
    except HTTPException:
        raise
    except Exception as e:
        logger.error(f"Failed to get framework summary {framework_id}: {str(e)}")
        processing_time = time.time() - start_time
        log_api_request("GET", f"/frameworks/{framework_id}/summary", 500, processing_time)
        raise HTTPException(
            status_code=500,
            detail="Failed to retrieve framework summary"
        )

@router.get("/frameworks/jurisdiction/{jurisdiction}")
async def get_frameworks_by_jurisdiction(jurisdiction: str):
    """
    Get frameworks by jurisdiction
    
    Returns all frameworks applicable to a specific jurisdiction.
    """
    start_time = time.time()
    
    try:
        # Convert string to Jurisdiction enum
        try:
            jurisdiction_enum = Jurisdiction(jurisdiction.upper())
        except ValueError:
            raise HTTPException(
                status_code=400,
                detail=f"Invalid jurisdiction: {jurisdiction}. Valid options: {[j.value for j in Jurisdiction]}"
            )
        
        frameworks = await framework_service.get_frameworks_by_jurisdiction(jurisdiction_enum)
        
        processing_time = time.time() - start_time
        log_api_request("GET", f"/frameworks/jurisdiction/{jurisdiction}", 200, processing_time)
        return {
            "jurisdiction": jurisdiction,
            "frameworks": frameworks,
            "count": len(frameworks)
        }
    except HTTPException:
        raise
    except Exception as e:
        logger.error(f"Failed to get frameworks for jurisdiction {jurisdiction}: {str(e)}")
        processing_time = time.time() - start_time
        log_api_request("GET", f"/frameworks/jurisdiction/{jurisdiction}", 500, processing_time)
        raise HTTPException(
            status_code=500,
            detail="Failed to retrieve frameworks by jurisdiction"
        )

@router.post("/frameworks", response_model=RegulatoryFramework)
async def create_framework(framework: RegulatoryFramework):
    """
    Create a new regulatory framework
    
    Creates a new regulatory framework with the provided rules and configuration.
    """
    start_time = time.time()
    
    try:
        created_framework = await framework_service.create_framework(framework)
        processing_time = time.time() - start_time
        log_api_request("POST", "/frameworks", 201, processing_time)
        return created_framework
    except ValueError as e:
        raise HTTPException(
            status_code=400,
            detail=str(e)
        )
    except Exception as e:
        logger.error(f"Failed to create framework: {str(e)}")
        processing_time = time.time() - start_time
        log_api_request("POST", "/frameworks", 500, processing_time)
        raise HTTPException(
            status_code=500,
            detail="Failed to create framework"
        )

@router.put("/frameworks/{framework_id}", response_model=RegulatoryFramework)
async def update_framework(framework_id: str, framework: RegulatoryFramework):
    """
    Update an existing regulatory framework
    
    Updates an existing framework with new rules and configuration.
    """
    start_time = time.time()
    
    try:
        # Ensure the framework ID matches the URL parameter
        framework.framework_id = framework_id
        
        updated_framework = await framework_service.update_framework(framework_id, framework)
        if not updated_framework:
            raise HTTPException(
                status_code=404,
                detail=f"Framework '{framework_id}' not found"
            )
        
        processing_time = time.time() - start_time
        log_api_request("PUT", f"/frameworks/{framework_id}", 200, processing_time)
        return updated_framework
    except HTTPException:
        raise
    except Exception as e:
        logger.error(f"Failed to update framework {framework_id}: {str(e)}")
        processing_time = time.time() - start_time
        log_api_request("PUT", f"/frameworks/{framework_id}", 500, processing_time)
        raise HTTPException(
            status_code=500,
            detail="Failed to update framework"
        )

@router.delete("/frameworks/{framework_id}")
async def delete_framework(framework_id: str):
    """
    Delete a regulatory framework
    
    Removes a regulatory framework from the system.
    """
    start_time = time.time()
    
    try:
        success = await framework_service.delete_framework(framework_id)
        if not success:
            raise HTTPException(
                status_code=404,
                detail=f"Framework '{framework_id}' not found"
            )
        
        processing_time = time.time() - start_time
        log_api_request("DELETE", f"/frameworks/{framework_id}", 200, processing_time)
        return {"message": f"Framework '{framework_id}' deleted successfully"}
    except HTTPException:
        raise
    except Exception as e:
        logger.error(f"Failed to delete framework {framework_id}: {str(e)}")
        processing_time = time.time() - start_time
        log_api_request("DELETE", f"/frameworks/{framework_id}", 500, processing_time)
        raise HTTPException(
            status_code=500,
            detail="Failed to delete framework"
        )

@router.get("/frameworks/jurisdictions/available")
async def get_available_jurisdictions():
    """
    Get available jurisdictions
    
    Returns a list of all available jurisdictions for regulatory frameworks.
    """
    start_time = time.time()
    
    try:
        jurisdictions = [jurisdiction.value for jurisdiction in Jurisdiction]
        processing_time = time.time() - start_time
        log_api_request("GET", "/frameworks/jurisdictions/available", 200, processing_time)
        return {
            "jurisdictions": jurisdictions,
            "count": len(jurisdictions)
        }
    except Exception as e:
        logger.error(f"Failed to get available jurisdictions: {str(e)}")
        processing_time = time.time() - start_time
        log_api_request("GET", "/frameworks/jurisdictions/available", 500, processing_time)
        raise HTTPException(
            status_code=500,
            detail="Failed to retrieve available jurisdictions"
        ) 