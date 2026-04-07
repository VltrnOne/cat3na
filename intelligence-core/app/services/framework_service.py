from typing import List, Optional, Dict, Any
from app.models.simulation import RegulatoryFramework, RegulatoryRule, Jurisdiction
from app.utils.logger import logger

class FrameworkService:
    """Service for managing regulatory frameworks"""
    
    def __init__(self):
        # Initialize with some default frameworks
        self.frameworks: Dict[str, RegulatoryFramework] = {}
        self._initialize_default_frameworks()
    
    def _initialize_default_frameworks(self):
        """Initialize with default regulatory frameworks"""
        
        # USA SEC Framework
        usa_sec_rules = [
            RegulatoryRule(
                rule_id="sec_kyc_001",
                rule_name="SEC KYC Requirements",
                rule_description="KYC verification required for all investors",
                jurisdiction=Jurisdiction.USA,
                rule_type="KYC",
                conditions={"kyc_required": True},
                requirements={"kyc_level": "standard"},
                risk_weight=1.0
            ),
            RegulatoryRule(
                rule_id="sec_aml_001",
                rule_name="SEC AML Requirements",
                rule_description="AML screening required for all transactions",
                jurisdiction=Jurisdiction.USA,
                rule_type="AML",
                conditions={"aml_required": True},
                requirements={"aml_level": "standard"},
                risk_weight=1.0
            ),
            RegulatoryRule(
                rule_id="sec_security_001",
                rule_name="SEC Security Token Classification",
                rule_description="Security tokens must comply with SEC regulations",
                jurisdiction=Jurisdiction.USA,
                rule_type="TOKEN_CLASSIFICATION",
                conditions={"token_type": "SECURITY"},
                requirements={"allowed_token_types": ["SECURITY"]},
                risk_weight=1.5
            ),
            RegulatoryRule(
                rule_id="sec_investor_001",
                rule_name="SEC Accredited Investor Requirements",
                rule_description="Security tokens limited to accredited investors",
                jurisdiction=Jurisdiction.USA,
                rule_type="INVESTOR_ELIGIBILITY",
                conditions={"token_type": "SECURITY"},
                requirements={"allowed_investor_types": ["ACCREDITED", "INSTITUTIONAL"]},
                risk_weight=1.2
            )
        ]
        
        usa_sec_framework = RegulatoryFramework(
            framework_id="usa_sec_v1",
            framework_name="USA SEC Regulatory Framework",
            framework_version="1.0.0",
            jurisdictions=[Jurisdiction.USA],
            rules=usa_sec_rules,
            description="Comprehensive SEC compliance framework for security tokens",
            effective_date=None
        )
        
        # EU MiFID II Framework
        eu_mifid_rules = [
            RegulatoryRule(
                rule_id="mifid_kyc_001",
                rule_name="MiFID II KYC Requirements",
                rule_description="Enhanced KYC requirements under MiFID II",
                jurisdiction=Jurisdiction.EU,
                rule_type="KYC",
                conditions={"kyc_required": True},
                requirements={"kyc_level": "enhanced"},
                risk_weight=1.0
            ),
            RegulatoryRule(
                rule_id="mifid_aml_001",
                rule_name="MiFID II AML Requirements",
                rule_description="Enhanced AML requirements under MiFID II",
                jurisdiction=Jurisdiction.EU,
                rule_type="AML",
                conditions={"aml_required": True},
                requirements={"aml_level": "enhanced"},
                risk_weight=1.0
            ),
            RegulatoryRule(
                rule_id="mifid_investor_001",
                rule_name="MiFID II Investor Protection",
                rule_description="Investor protection requirements",
                jurisdiction=Jurisdiction.EU,
                rule_type="INVESTOR_ELIGIBILITY",
                conditions={},
                requirements={"allowed_investor_types": ["RETAIL", "ACCREDITED", "INSTITUTIONAL"]},
                risk_weight=1.0
            )
        ]
        
        eu_mifid_framework = RegulatoryFramework(
            framework_id="eu_mifid_v1",
            framework_name="EU MiFID II Regulatory Framework",
            framework_version="1.0.0",
            jurisdictions=[Jurisdiction.EU],
            rules=eu_mifid_rules,
            description="MiFID II compliance framework for EU markets",
            effective_date=None
        )
        
        # Global Basic Framework
        global_basic_rules = [
            RegulatoryRule(
                rule_id="global_kyc_001",
                rule_name="Global KYC Requirements",
                rule_description="Basic KYC requirements for global compliance",
                jurisdiction=Jurisdiction.GLOBAL,
                rule_type="KYC",
                conditions={"kyc_required": True},
                requirements={"kyc_level": "basic"},
                risk_weight=0.8
            ),
            RegulatoryRule(
                rule_id="global_aml_001",
                rule_name="Global AML Requirements",
                rule_description="Basic AML requirements for global compliance",
                jurisdiction=Jurisdiction.GLOBAL,
                rule_type="AML",
                conditions={"aml_required": True},
                requirements={"aml_level": "basic"},
                risk_weight=0.8
            )
        ]
        
        global_basic_framework = RegulatoryFramework(
            framework_id="global_basic_v1",
            framework_name="Global Basic Regulatory Framework",
            framework_version="1.0.0",
            jurisdictions=[Jurisdiction.GLOBAL],
            rules=global_basic_rules,
            description="Basic compliance framework for global markets",
            effective_date=None
        )
        
        # Store frameworks
        self.frameworks[usa_sec_framework.framework_id] = usa_sec_framework
        self.frameworks[eu_mifid_framework.framework_id] = eu_mifid_framework
        self.frameworks[global_basic_framework.framework_id] = global_basic_framework
    
    async def get_framework(self, framework_id: str) -> Optional[RegulatoryFramework]:
        """Get a regulatory framework by ID"""
        return self.frameworks.get(framework_id)
    
    async def get_all_frameworks(self) -> List[RegulatoryFramework]:
        """Get all available regulatory frameworks"""
        return list(self.frameworks.values())
    
    async def create_framework(self, framework: RegulatoryFramework) -> RegulatoryFramework:
        """Create a new regulatory framework"""
        if framework.framework_id in self.frameworks:
            raise ValueError(f"Framework with ID '{framework.framework_id}' already exists")
        
        self.frameworks[framework.framework_id] = framework
        logger.info(f"Created new framework: {framework.framework_name}")
        return framework
    
    async def update_framework(self, framework_id: str, framework: RegulatoryFramework) -> Optional[RegulatoryFramework]:
        """Update an existing regulatory framework"""
        if framework_id not in self.frameworks:
            return None
        
        self.frameworks[framework_id] = framework
        logger.info(f"Updated framework: {framework.framework_name}")
        return framework
    
    async def delete_framework(self, framework_id: str) -> bool:
        """Delete a regulatory framework"""
        if framework_id in self.frameworks:
            del self.frameworks[framework_id]
            logger.info(f"Deleted framework: {framework_id}")
            return True
        return False
    
    async def get_frameworks_by_jurisdiction(self, jurisdiction: Jurisdiction) -> List[RegulatoryFramework]:
        """Get frameworks by jurisdiction"""
        return [
            framework for framework in self.frameworks.values()
            if jurisdiction in framework.jurisdictions
        ]
    
    async def get_framework_summary(self, framework_id: str) -> Optional[Dict[str, Any]]:
        """Get a summary of a framework"""
        framework = await self.get_framework(framework_id)
        if not framework:
            return None
        
        return {
            "framework_id": framework.framework_id,
            "framework_name": framework.framework_name,
            "framework_version": framework.framework_version,
            "jurisdictions": [j.value for j in framework.jurisdictions],
            "rule_count": len(framework.rules),
            "description": framework.description
        } 