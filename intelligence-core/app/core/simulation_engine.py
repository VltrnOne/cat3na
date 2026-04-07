import uuid
import time
from typing import List, Dict, Any, Optional
from datetime import datetime

from app.models.simulation import (
    FinancialProduct, RegulatoryFramework, ComplianceReport,
    ComplianceCheck, ComplianceStatus, RiskLevel
)
from app.utils.logger import logger, log_simulation_start, log_simulation_complete, log_compliance_check

class SimulationEngine:
    """Core simulation engine for regulatory compliance analysis"""
    
    def __init__(self):
        self.simulation_history: Dict[str, ComplianceReport] = {}
    
    async def run_simulation(
        self, 
        product: FinancialProduct, 
        framework: RegulatoryFramework,
        simulation_id: Optional[str] = None
    ) -> ComplianceReport:
        """
        Run regulatory compliance simulation
        
        Args:
            product: Financial product to analyze
            framework: Regulatory framework to apply
            simulation_id: Optional simulation ID
            
        Returns:
            ComplianceReport with simulation results
        """
        if not simulation_id:
            simulation_id = str(uuid.uuid4())
        
        start_time = time.time()
        log_simulation_start(simulation_id, product.token_type.value, framework.framework_name)
        
        try:
            # Run all compliance checks
            checks = await self._run_compliance_checks(product, framework)
            
            # Calculate overall risk score
            overall_risk_score = self._calculate_risk_score(checks)
            
            # Determine overall status
            overall_status = self._determine_overall_status(checks)
            
            # Generate recommendations
            recommendations = self._generate_recommendations(checks, product, framework)
            
            # Create summary
            summary = self._create_summary(checks, overall_risk_score)
            
            # Create compliance report
            report = ComplianceReport(
                simulation_id=simulation_id,
                product_id=product.product_id,
                framework_id=framework.framework_id,
                timestamp=datetime.utcnow(),
                overall_status=overall_status,
                overall_risk_score=overall_risk_score,
                checks=checks,
                summary=summary,
                recommendations=recommendations,
                metadata={
                    "product_type": product.token_type.value,
                    "framework_version": framework.framework_version,
                    "processing_time": time.time() - start_time
                }
            )
            
            # Store in history
            self.simulation_history[simulation_id] = report
            
            processing_time = time.time() - start_time
            log_simulation_complete(simulation_id, processing_time, overall_risk_score)
            
            return report
            
        except Exception as e:
            logger.error(f"Simulation failed: {str(e)}")
            raise
    
    async def _run_compliance_checks(
        self, 
        product: FinancialProduct, 
        framework: RegulatoryFramework
    ) -> List[ComplianceCheck]:
        """Run all compliance checks for the product"""
        checks = []
        
        for rule in framework.rules:
            # Check if rule applies to this product's jurisdictions
            if not self._rule_applies_to_product(rule, product):
                continue
            
            check = await self._run_single_check(product, rule)
            checks.append(check)
        
        return checks
    
    def _rule_applies_to_product(self, rule, product: FinancialProduct) -> bool:
        """Check if a rule applies to the product's jurisdictions"""
        return rule.jurisdiction in product.jurisdictions or rule.jurisdiction.value == "GLOBAL"
    
    async def _run_single_check(self, product: FinancialProduct, rule) -> ComplianceCheck:
        """Run a single compliance check"""
        check_id = f"{rule.rule_id}_{product.product_id}"
        
        # Apply rule-based logic
        status, risk_level, details, recommendations = await self._apply_rule_logic(product, rule)
        
        log_compliance_check(rule.rule_name, status == ComplianceStatus.PASS, details)
        
        return ComplianceCheck(
            check_id=check_id,
            rule_id=rule.rule_id,
            check_name=rule.rule_name,
            status=status,
            risk_level=risk_level,
            details=details,
            recommendations=recommendations,
            evidence={
                "rule_applied": rule.rule_id,
                "product_characteristics": {
                    "token_type": product.token_type.value,
                    "jurisdictions": [j.value for j in product.jurisdictions],
                    "investor_types": [i.value for i in product.investor_types]
                }
            }
        )
    
    async def _apply_rule_logic(self, product: FinancialProduct, rule) -> tuple:
        """Apply rule logic to determine compliance"""
        # This is a simplified rule engine - in production, this would be more sophisticated
        
        if rule.rule_type == "KYC":
            return self._check_kyc_compliance(product, rule)
        elif rule.rule_type == "AML":
            return self._check_aml_compliance(product, rule)
        elif rule.rule_type == "INVESTOR_ELIGIBILITY":
            return self._check_investor_eligibility(product, rule)
        elif rule.rule_type == "TOKEN_CLASSIFICATION":
            return self._check_token_classification(product, rule)
        else:
            return self._check_generic_rule(product, rule)
    
    def _check_kyc_compliance(self, product: FinancialProduct, rule) -> tuple:
        """Check KYC compliance"""
        if not product.kyc_required:
            return (
                ComplianceStatus.FAIL,
                RiskLevel.HIGH,
                "KYC is required but not enabled for this product",
                ["Enable KYC verification for all investors"]
            )
        
        return (
            ComplianceStatus.PASS,
            RiskLevel.LOW,
            "KYC requirements are properly configured",
            []
        )
    
    def _check_aml_compliance(self, product: FinancialProduct, rule) -> tuple:
        """Check AML compliance"""
        if not product.aml_required:
            return (
                ComplianceStatus.FAIL,
                RiskLevel.HIGH,
                "AML is required but not enabled for this product",
                ["Enable AML screening for all transactions"]
            )
        
        return (
            ComplianceStatus.PASS,
            RiskLevel.LOW,
            "AML requirements are properly configured",
            []
        )
    
    def _check_investor_eligibility(self, product: FinancialProduct, rule) -> tuple:
        """Check investor eligibility rules"""
        # Check if product allows the required investor types
        required_investor_types = rule.requirements.get("allowed_investor_types", [])
        
        if required_investor_types and not any(
            investor_type.value in required_investor_types 
            for investor_type in product.investor_types
        ):
            return (
                ComplianceStatus.FAIL,
                RiskLevel.MEDIUM,
                f"Product does not allow required investor types: {required_investor_types}",
                [f"Add support for investor types: {required_investor_types}"]
            )
        
        return (
            ComplianceStatus.PASS,
            RiskLevel.LOW,
            "Investor eligibility requirements are met",
            []
        )
    
    def _check_token_classification(self, product: FinancialProduct, rule) -> tuple:
        """Check token classification rules"""
        required_token_types = rule.requirements.get("allowed_token_types", [])
        
        if required_token_types and product.token_type.value not in required_token_types:
            return (
                ComplianceStatus.FAIL,
                RiskLevel.MEDIUM,
                f"Token type {product.token_type.value} not allowed in this jurisdiction",
                [f"Consider changing token type to one of: {required_token_types}"]
            )
        
        return (
            ComplianceStatus.PASS,
            RiskLevel.LOW,
            f"Token type {product.token_type.value} is compliant",
            []
        )
    
    def _check_generic_rule(self, product: FinancialProduct, rule) -> tuple:
        """Check generic rule compliance"""
        # Default to pass for unknown rule types
        return (
            ComplianceStatus.PASS,
            RiskLevel.LOW,
            f"Generic rule '{rule.rule_name}' passed",
            []
        )
    
    def _calculate_risk_score(self, checks: List[ComplianceCheck]) -> float:
        """Calculate overall risk score based on checks"""
        if not checks:
            return 0.0
        
        total_weight = 0
        weighted_score = 0
        
        for check in checks:
            # Convert risk level to numeric score
            risk_score = self._risk_level_to_score(check.risk_level)
            weight = 1.0  # In production, this would come from rule configuration
            
            if check.status == ComplianceStatus.FAIL:
                weighted_score += risk_score * weight * 2  # Double weight for failures
            elif check.status == ComplianceStatus.WARNING:
                weighted_score += risk_score * weight * 1.5  # 1.5x weight for warnings
            else:
                weighted_score += risk_score * weight
            
            total_weight += weight
        
        if total_weight == 0:
            return 0.0
        
        return min(100.0, (weighted_score / total_weight) * 100)
    
    def _risk_level_to_score(self, risk_level: RiskLevel) -> float:
        """Convert risk level to numeric score"""
        risk_scores = {
            RiskLevel.LOW: 0.1,
            RiskLevel.MEDIUM: 0.5,
            RiskLevel.HIGH: 0.8,
            RiskLevel.CRITICAL: 1.0
        }
        return risk_scores.get(risk_level, 0.5)
    
    def _determine_overall_status(self, checks: List[ComplianceCheck]) -> ComplianceStatus:
        """Determine overall compliance status"""
        if not checks:
            return ComplianceStatus.PASS
        
        # If any check failed, overall status is FAIL
        if any(check.status == ComplianceStatus.FAIL for check in checks):
            return ComplianceStatus.FAIL
        
        # If any check is warning, overall status is WARNING
        if any(check.status == ComplianceStatus.WARNING for check in checks):
            return ComplianceStatus.WARNING
        
        return ComplianceStatus.PASS
    
    def _generate_recommendations(
        self, 
        checks: List[ComplianceCheck], 
        product: FinancialProduct, 
        framework: RegulatoryFramework
    ) -> List[str]:
        """Generate overall recommendations"""
        recommendations = []
        
        # Collect recommendations from failed checks
        for check in checks:
            if check.status == ComplianceStatus.FAIL:
                recommendations.extend(check.recommendations)
        
        # Add general recommendations based on risk score
        failed_checks = [c for c in checks if c.status == ComplianceStatus.FAIL]
        warning_checks = [c for c in checks if c.status == ComplianceStatus.WARNING]
        
        if failed_checks:
            recommendations.append(f"Address {len(failed_checks)} failed compliance checks")
        
        if warning_checks:
            recommendations.append(f"Review {len(warning_checks)} compliance warnings")
        
        # Add jurisdiction-specific recommendations
        for jurisdiction in product.jurisdictions:
            if jurisdiction.value == "USA" and product.token_type.value == "SECURITY":
                recommendations.append("Ensure SEC registration or exemption compliance")
            elif jurisdiction.value == "EU":
                recommendations.append("Verify MiFID II compliance requirements")
        
        return list(set(recommendations))  # Remove duplicates
    
    def _create_summary(self, checks: List[ComplianceCheck], risk_score: float) -> Dict[str, Any]:
        """Create summary statistics"""
        total_checks = len(checks)
        passed_checks = len([c for c in checks if c.status == ComplianceStatus.PASS])
        failed_checks = len([c for c in checks if c.status == ComplianceStatus.FAIL])
        warning_checks = len([c for c in checks if c.status == ComplianceStatus.WARNING])
        
        return {
            "total_checks": total_checks,
            "passed_checks": passed_checks,
            "failed_checks": failed_checks,
            "warning_checks": warning_checks,
            "pass_rate": (passed_checks / total_checks * 100) if total_checks > 0 else 0,
            "risk_score": risk_score,
            "risk_level": self._score_to_risk_level(risk_score)
        }
    
    def _score_to_risk_level(self, score: float) -> str:
        """Convert numeric score to risk level"""
        if score < 25:
            return "LOW"
        elif score < 50:
            return "MEDIUM"
        elif score < 75:
            return "HIGH"
        else:
            return "CRITICAL"
    
    def get_simulation_history(self) -> Dict[str, ComplianceReport]:
        """Get simulation history"""
        return self.simulation_history.copy()
    
    def get_simulation_by_id(self, simulation_id: str) -> Optional[ComplianceReport]:
        """Get specific simulation by ID"""
        return self.simulation_history.get(simulation_id) 