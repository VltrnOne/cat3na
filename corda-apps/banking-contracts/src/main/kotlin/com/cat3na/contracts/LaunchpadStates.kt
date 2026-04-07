package com.cat3na.contracts

import net.corda.core.contracts.*
import net.corda.core.identity.AbstractParty
import net.corda.core.identity.Party
import java.math.BigDecimal
import java.time.Instant
import java.util.*

/**
 * Cat3na Launchpad States - ICO/STO Token Sale Management
 * 
 * This file defines the foundational states for ICO/STO functionality:
 * - LaunchpadState: Represents a token sale event
 * - InvestorState: Tracks investor participation and compliance
 * - TokenDistributionState: Manages token distribution after successful sales
 * - RefundState: Handles refunds for failed sales
 * 
 * These states form the core primitives for the Launchpad banking engine.
 */

@BelongsToContract(LaunchpadContract::class)
data class LaunchpadState(
    val saleId: UniqueIdentifier,
    val issuer: AbstractParty, // The bank/entity conducting the sale
    val bankId: String, // Associated bank ID
    val tokenToSellSymbol: String, // The symbol of the token being sold
    val tokenToSellAddress: String, // Contract address of the token being sold
    val tokenToAcceptSymbol: String, // The symbol of the token used for payment (e.g., "CUSD")
    val tokenToAcceptAddress: String, // Contract address of the payment token
    val totalTokensForSale: BigDecimal, // Total tokens available for sale
    val pricePerToken: BigDecimal, // Price per token in payment currency
    val fundingGoal: BigDecimal, // Minimum funding goal
    val amountRaised: BigDecimal = BigDecimal.ZERO, // Current amount raised
    val tokensSold: BigDecimal = BigDecimal.ZERO, // Number of tokens sold
    val startDate: Instant, // Sale start date
    val endDate: Instant, // Sale end date
    val status: SaleStatus = SaleStatus.SCHEDULED,
    val saleType: SaleType = SaleType.ICO, // ICO or STO
    val complianceRules: SaleComplianceRules = SaleComplianceRules(),
    val investors: Map<AbstractParty, InvestorParticipation> = emptyMap(), // Investor participation details
    val createdAt: Instant,
    val updatedAt: Instant,
    override val participants: List<AbstractParty>
) : LinearState {
    override val linearId = saleId
    
    enum class SaleStatus {
        SCHEDULED, ACTIVE, SUCCESSFUL, FAILED, CLOSED, CANCELLED, PAUSED
    }
    
    enum class SaleType {
        ICO, STO, PRIVATE_SALE, PUBLIC_SALE, WHITELIST_SALE
    }
    
    data class SaleComplianceRules(
        val isKYCRequired: Boolean = true, // KYC verification required
        val isWhitelistRequired: Boolean = false, // Whitelist participation
        val minInvestmentAmount: BigDecimal = BigDecimal.ZERO, // Minimum investment
        val maxInvestmentAmount: BigDecimal? = null, // Maximum investment per investor
        val isAccreditedInvestorRequired: Boolean = false, // Accredited investor only
        val geographicRestrictions: List<String> = emptyList(), // Restricted countries
        val lockupPeriod: Duration? = null, // Token lockup period
        val vestingSchedule: VestingSchedule? = null // Token vesting schedule
    )
    
    data class VestingSchedule(
        val cliffPeriod: Duration, // Initial lockup period
        val vestingPeriod: Duration, // Total vesting period
        val vestingFrequency: Duration, // Frequency of vesting releases
        val initialReleasePercentage: BigDecimal = BigDecimal("0.1") // 10% initial release
    )
    
    data class InvestorParticipation(
        val investmentAmount: BigDecimal, // Amount invested
        val tokensPurchased: BigDecimal, // Tokens purchased
        val investmentDate: Instant, // Date of investment
        val isKYCVerified: Boolean = false, // KYC verification status
        val isWhitelisted: Boolean = false, // Whitelist status
        val isAccreditedInvestor: Boolean = false, // Accredited investor status
        val lockupEndDate: Instant? = null, // Token lockup end date
        val vestingSchedule: IndividualVestingSchedule? = null // Individual vesting schedule
    )
    
    data class IndividualVestingSchedule(
        val totalTokens: BigDecimal, // Total tokens for this investor
        val vestedTokens: BigDecimal = BigDecimal.ZERO, // Tokens already vested
        val lastVestingDate: Instant? = null, // Last vesting date
        val nextVestingDate: Instant? = null, // Next vesting date
        val cliffEndDate: Instant, // Cliff period end date
        val vestingEndDate: Instant // Full vesting end date
    )
    
    // Calculate funding progress percentage
    fun getFundingProgress(): BigDecimal {
        return if (fundingGoal > BigDecimal.ZERO) {
            amountRaised.divide(fundingGoal, 4, BigDecimal.ROUND_HALF_UP).multiply(BigDecimal("100"))
        } else {
            BigDecimal.ZERO
        }
    }
    
    // Check if sale is active
    fun isActive(): Boolean {
        val now = Instant.now()
        return status == SaleStatus.ACTIVE && now.isAfter(startDate) && now.isBefore(endDate)
    }
    
    // Check if sale has ended
    fun hasEnded(): Boolean {
        return Instant.now().isAfter(endDate)
    }
    
    // Check if funding goal was met
    fun isSuccessful(): Boolean {
        return amountRaised >= fundingGoal
    }
    
    // Calculate remaining tokens
    fun getRemainingTokens(): BigDecimal {
        return totalTokensForSale - tokensSold
    }
    
    // Check if sale can accept investments
    fun canAcceptInvestments(): Boolean {
        return isActive() && getRemainingTokens() > BigDecimal.ZERO
    }
    
    // Calculate tokens for investment amount
    fun calculateTokensForInvestment(investmentAmount: BigDecimal): BigDecimal {
        return investmentAmount.divide(pricePerToken, 8, BigDecimal.ROUND_HALF_UP)
    }
}

@BelongsToContract(LaunchpadContract::class)
data class InvestorState(
    val investorId: UniqueIdentifier,
    val investor: AbstractParty,
    val saleId: UniqueIdentifier, // Associated sale
    val totalInvested: BigDecimal, // Total amount invested across all sales
    val totalTokensPurchased: BigDecimal, // Total tokens purchased
    val kycStatus: KYCStatus = KYCStatus.PENDING,
    val whitelistStatus: WhitelistStatus = WhitelistStatus.PENDING,
    val accreditedInvestorStatus: Boolean = false,
    val complianceDocuments: Map<String, String> = emptyMap(), // Document references
    val createdAt: Instant,
    val updatedAt: Instant,
    override val participants: List<AbstractParty>
) : LinearState {
    override val linearId = investorId
    
    enum class KYCStatus {
        PENDING, VERIFIED, REJECTED, EXPIRED
    }
    
    enum class WhitelistStatus {
        PENDING, APPROVED, REJECTED, EXPIRED
    }
    
    // Check if investor is eligible for investment
    fun isEligibleForInvestment(): Boolean {
        return kycStatus == KYCStatus.VERIFIED && 
               whitelistStatus == WhitelistStatus.APPROVED
    }
    
    // Check if investor meets accredited requirements
    fun meetsAccreditedRequirements(): Boolean {
        return accreditedInvestorStatus
    }
}

@BelongsToContract(LaunchpadContract::class)
data class TokenDistributionState(
    val distributionId: UniqueIdentifier,
    val saleId: UniqueIdentifier, // Associated sale
    val issuer: AbstractParty, // Token issuer
    val investor: AbstractParty, // Token recipient
    val tokensToDistribute: BigDecimal, // Tokens to distribute
    val distributionDate: Instant, // When tokens should be distributed
    val status: DistributionStatus = DistributionStatus.PENDING,
    val lockupEndDate: Instant? = null, // Token lockup end date
    val vestingSchedule: VestingSchedule? = null, // Vesting schedule if applicable
    val createdAt: Instant,
    val updatedAt: Instant,
    override val participants: List<AbstractParty>
) : LinearState {
    override val linearId = distributionId
    
    enum class DistributionStatus {
        PENDING, IN_PROGRESS, COMPLETED, FAILED, CANCELLED
    }
    
    // Check if distribution can proceed
    fun canDistribute(): Boolean {
        val now = Instant.now()
        return status == DistributionStatus.PENDING && 
               now.isAfter(distributionDate) &&
               (lockupEndDate == null || now.isAfter(lockupEndDate))
    }
    
    // Calculate vested tokens
    fun calculateVestedTokens(): BigDecimal {
        return vestingSchedule?.let { schedule ->
            val now = Instant.now()
            if (now.isBefore(schedule.cliffEndDate)) {
                BigDecimal.ZERO
            } else if (now.isAfter(schedule.vestingEndDate)) {
                tokensToDistribute
            } else {
                val totalVestingPeriod = java.time.Duration.between(schedule.cliffEndDate, schedule.vestingEndDate)
                val elapsedVestingPeriod = java.time.Duration.between(schedule.cliffEndDate, now)
                val vestingProgress = elapsedVestingPeriod.toDays().toBigDecimal().divide(totalVestingPeriod.toDays().toBigDecimal(), 8, BigDecimal.ROUND_HALF_UP)
                tokensToDistribute.multiply(vestingProgress)
            }
        } ?: tokensToDistribute
    }
}

@BelongsToContract(LaunchpadContract::class)
data class RefundState(
    val refundId: UniqueIdentifier,
    val saleId: UniqueIdentifier, // Associated failed sale
    val investor: AbstractParty, // Investor to refund
    val refundAmount: BigDecimal, // Amount to refund
    val originalInvestmentDate: Instant, // Original investment date
    val refundDate: Instant, // When refund should be processed
    val status: RefundStatus = RefundStatus.PENDING,
    val refundReason: RefundReason = RefundReason.SALE_FAILED,
    val createdAt: Instant,
    val updatedAt: Instant,
    override val participants: List<AbstractParty>
) : LinearState {
    override val linearId = refundId
    
    enum class RefundStatus {
        PENDING, PROCESSING, COMPLETED, FAILED, CANCELLED
    }
    
    enum class RefundReason {
        SALE_FAILED, SALE_CANCELLED, INVESTOR_REQUESTED, COMPLIANCE_VIOLATION
    }
    
    // Check if refund can be processed
    fun canProcessRefund(): Boolean {
        val now = Instant.now()
        return status == RefundStatus.PENDING && now.isAfter(refundDate)
    }
}

@BelongsToContract(LaunchpadContract::class)
data class ComplianceState(
    val complianceId: UniqueIdentifier,
    val saleId: UniqueIdentifier, // Associated sale
    val investor: AbstractParty, // Investor being verified
    val kycDocuments: Map<String, String> = emptyMap(), // KYC document references
    val whitelistDocuments: Map<String, String> = emptyMap(), // Whitelist documents
    val accreditedInvestorDocuments: Map<String, String> = emptyMap(), // Accredited investor docs
    val verificationStatus: VerificationStatus = VerificationStatus.PENDING,
    val verificationDate: Instant? = null, // When verification was completed
    val verifiedBy: AbstractParty? = null, // Who performed the verification
    val notes: String? = null, // Verification notes
    val createdAt: Instant,
    val updatedAt: Instant,
    override val participants: List<AbstractParty>
) : LinearState {
    override val linearId = complianceId
    
    enum class VerificationStatus {
        PENDING, IN_PROGRESS, APPROVED, REJECTED, EXPIRED
    }
    
    // Check if all required documents are provided
    fun hasRequiredDocuments(): Boolean {
        return kycDocuments.isNotEmpty() && 
               whitelistDocuments.isNotEmpty() &&
               accreditedInvestorDocuments.isNotEmpty()
    }
    
    // Check if verification is complete
    fun isVerificationComplete(): Boolean {
        return verificationStatus == VerificationStatus.APPROVED
    }
}

@BelongsToContract(LaunchpadContract::class)
data class SaleMetricsState(
    val metricsId: UniqueIdentifier,
    val saleId: UniqueIdentifier, // Associated sale
    val totalInvestors: Int = 0, // Total number of investors
    val averageInvestment: BigDecimal = BigDecimal.ZERO, // Average investment amount
    val largestInvestment: BigDecimal = BigDecimal.ZERO, // Largest single investment
    val smallestInvestment: BigDecimal = BigDecimal.ZERO, // Smallest single investment
    val fundingProgress: BigDecimal = BigDecimal.ZERO, // Funding progress percentage
    val daysRemaining: Long = 0, // Days remaining in sale
    val tokensSoldPercentage: BigDecimal = BigDecimal.ZERO, // Percentage of tokens sold
    val lastUpdated: Instant,
    override val participants: List<AbstractParty>
) : LinearState {
    override val linearId = metricsId
    
    // Calculate sale performance score
    fun calculatePerformanceScore(): BigDecimal {
        val fundingScore = fundingProgress
        val timeScore = if (daysRemaining > 0) {
            BigDecimal("100").subtract(BigDecimal(daysRemaining).multiply(BigDecimal("2")))
        } else {
            BigDecimal.ZERO
        }
        val investorScore = BigDecimal(totalInvestors).multiply(BigDecimal("5"))
        
        return fundingScore.add(timeScore).add(investorScore).divide(BigDecimal("3"), 2, BigDecimal.ROUND_HALF_UP)
    }
    
    // Check if sale is performing well
    fun isPerformingWell(): Boolean {
        return fundingProgress > BigDecimal("50") && daysRemaining > 0
    }
} 