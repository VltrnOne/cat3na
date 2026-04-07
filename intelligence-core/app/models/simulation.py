from pydantic import BaseModel, Field
from typing import List, Dict, Any, Optional
from enum import Enum
from datetime import datetime

class TokenType(str, Enum):
    UTILITY = "UTILITY"
    SECURITY = "SECURITY"
    ASSET_BACKED = "ASSET_BACKED"
    STABLECOIN = "STABLECOIN"

class InvestorType(str, Enum):
    RETAIL = "RETAIL"
    ACCREDITED = "ACCREDITED"
    INSTITUTIONAL = "INSTITUTIONAL"

class Jurisdiction(str, Enum):
    USA = "USA"
    EU = "EU"
    UK = "UK"
    SINGAPORE = "SINGAPORE"
    SWITZERLAND = "SWITZERLAND"
    GLOBAL = "GLOBAL"

class ComplianceStatus(str, Enum):
    PASS = "PASS"
    FAIL = "FAIL"
    WARNING = "WARNING"
    PENDING = "PENDING"

class RiskLevel(str, Enum):
    LOW = "LOW"
    MEDIUM = "MEDIUM"
    HIGH = "HIGH"
    CRITICAL = "CRITICAL"

class FinancialProduct(BaseModel):
    """Model for financial product data"""
    product_id: str = Field(..., description="Unique product identifier")
    product_name: str = Field(..., description="Product name")
    token_type: TokenType = Field(..., description="Type of token")
    total_supply: float = Field(..., description="Total token supply")
    price_per_token: float = Field(..., description="Price per token")
    min_investment: float = Field(..., description="Minimum investment amount")
    max_investment: Optional[float] = Field(None, description="Maximum investment amount")
    investor_types: List[InvestorType] = Field(..., description="Allowed investor types")
    jurisdictions: List[Jurisdiction] = Field(..., description="Target jurisdictions")
    lockup_period: Optional[int] = Field(None, description="Lockup period in days")
    kyc_required: bool = Field(True, description="KYC requirement")
    aml_required: bool = Field(True, description="AML requirement")
    compliance_rules: Dict[str, Any] = Field(default_factory=dict, description="Additional compliance rules")

class RegulatoryRule(BaseModel):
    """Model for individual regulatory rules"""
    rule_id: str = Field(..., description="Unique rule identifier")
    rule_name: str = Field(..., description="Rule name")
    rule_description: str = Field(..., description="Rule description")
    jurisdiction: Jurisdiction = Field(..., description="Applicable jurisdiction")
    rule_type: str = Field(..., description="Type of rule (KYC, AML, etc.)")
    conditions: Dict[str, Any] = Field(..., description="Rule conditions")
    requirements: Dict[str, Any] = Field(..., description="Rule requirements")
    risk_weight: float = Field(1.0, description="Risk weight for this rule")

class RegulatoryFramework(BaseModel):
    """Model for regulatory framework"""
    framework_id: str = Field(..., description="Unique framework identifier")
    framework_name: str = Field(..., description="Framework name")
    framework_version: str = Field(..., description="Framework version")
    jurisdictions: List[Jurisdiction] = Field(..., description="Applicable jurisdictions")
    rules: List[RegulatoryRule] = Field(..., description="List of regulatory rules")
    description: Optional[str] = Field(None, description="Framework description")
    effective_date: Optional[datetime] = Field(None, description="Effective date")

class ComplianceCheck(BaseModel):
    """Model for individual compliance check result"""
    check_id: str = Field(..., description="Unique check identifier")
    rule_id: str = Field(..., description="Related rule ID")
    check_name: str = Field(..., description="Check name")
    status: ComplianceStatus = Field(..., description="Check status")
    risk_level: RiskLevel = Field(..., description="Risk level")
    details: str = Field(..., description="Check details")
    recommendations: List[str] = Field(default_factory=list, description="Recommendations")
    evidence: Dict[str, Any] = Field(default_factory=dict, description="Supporting evidence")

class ComplianceReport(BaseModel):
    """Model for compliance simulation report"""
    simulation_id: str = Field(..., description="Unique simulation identifier")
    product_id: str = Field(..., description="Product ID")
    framework_id: str = Field(..., description="Framework ID")
    timestamp: datetime = Field(default_factory=datetime.utcnow, description="Simulation timestamp")
    overall_status: ComplianceStatus = Field(..., description="Overall compliance status")
    overall_risk_score: float = Field(..., description="Overall risk score (0-100)")
    checks: List[ComplianceCheck] = Field(..., description="Individual compliance checks")
    summary: Dict[str, Any] = Field(..., description="Summary statistics")
    recommendations: List[str] = Field(..., description="Overall recommendations")
    metadata: Dict[str, Any] = Field(default_factory=dict, description="Additional metadata")

class SimulationRequest(BaseModel):
    """Model for simulation request"""
    product: FinancialProduct = Field(..., description="Financial product to simulate")
    framework_id: str = Field(..., description="Regulatory framework ID")
    simulation_type: str = Field("regulatory", description="Type of simulation")
    options: Dict[str, Any] = Field(default_factory=dict, description="Simulation options")

class SimulationResponse(BaseModel):
    """Model for simulation response"""
    success: bool = Field(..., description="Simulation success status")
    simulation_id: str = Field(..., description="Simulation ID")
    report: Optional[ComplianceReport] = Field(None, description="Compliance report")
    error: Optional[str] = Field(None, description="Error message if failed")
    processing_time: float = Field(..., description="Processing time in seconds") 