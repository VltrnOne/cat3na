package com.cat3na.workflows

import com.cat3na.contracts.*
import net.corda.core.contracts.*
import net.corda.core.flows.*
import net.corda.core.identity.Party
import net.corda.core.transactions.SignedTransaction
import net.corda.core.transactions.TransactionBuilder
import net.corda.core.utilities.ProgressTracker
import java.math.BigDecimal
import java.time.Instant
import java.time.Duration
import java.util.*

/**
 * Cat3na Launchpad Flows - ICO/STO Business Logic
 * 
 * This file contains the flows for ICO/STO functionality:
 * - Token sale creation and management
 * - Investor participation and compliance
 * - Token distribution and refunds
 * - Compliance verification and KYC
 * 
 * These flows implement the business logic for the Launchpad banking engine.
 */

// ============================================================================
// SALE MANAGEMENT FLOWS
// ============================================================================

@InitiatingFlow
@StartableByRPC
class CreateSaleFlow(
    private val bankId: String,
    private val tokenToSellSymbol: String,
    private val tokenToSellAddress: String,
    private val tokenToAcceptSymbol: String,
    private val tokenToAcceptAddress: String,
    private val totalTokensForSale: BigDecimal,
    private val pricePerToken: BigDecimal,
    private val fundingGoal: BigDecimal,
    private val startDate: Instant,
    private val endDate: Instant,
    private val saleType: LaunchpadState.SaleType = LaunchpadState.SaleType.ICO,
    private val complianceRules: LaunchpadState.SaleComplianceRules = LaunchpadState.SaleComplianceRules()
) : FlowLogic<SignedTransaction>() {

    override val progressTracker = ProgressTracker()

    @Suspendable
    override fun call(): SignedTransaction {
        val notary = serviceHub.networkMapCache.notaryIdentities.first()
        val issuer = ourIdentity

        // Verify the bank exists and is active
        val bankStateRef = serviceHub.vaultService.queryBy<BankState>()
            .states.find { it.state.data.bankId == bankId && it.state.data.status == BankState.BankStatus.ACTIVE }
            ?: throw IllegalArgumentException("Active bank not found")

        // Create the sale state
        val saleId = UniqueIdentifier()
        val now = Instant.now()
        
        val saleState = LaunchpadState(
            saleId = saleId,
            issuer = issuer,
            bankId = bankId,
            tokenToSellSymbol = tokenToSellSymbol,
            tokenToSellAddress = tokenToSellAddress,
            tokenToAcceptSymbol = tokenToAcceptSymbol,
            tokenToAcceptAddress = tokenToAcceptAddress,
            totalTokensForSale = totalTokensForSale,
            pricePerToken = pricePerToken,
            fundingGoal = fundingGoal,
            amountRaised = BigDecimal.ZERO,
            tokensSold = BigDecimal.ZERO,
            startDate = startDate,
            endDate = endDate,
            status = LaunchpadState.SaleStatus.SCHEDULED,
            saleType = saleType,
            complianceRules = complianceRules,
            investors = emptyMap(),
            createdAt = now,
            updatedAt = now,
            participants = listOf(issuer)
        )

        // Build the transaction
        val command = Command(LaunchpadContract.Commands.CreateSale(), issuer.owningKey)
        val txBuilder = TransactionBuilder(notary)
            .addOutputState(saleState, LaunchpadContract.ID)
            .addCommand(command)

        // Verify and sign the transaction
        txBuilder.verify(serviceHub)
        val signedTx = serviceHub.signInitialTransaction(txBuilder)

        // Return the signed transaction
        return subFlow(FinalityFlow(signedTx))
    }
}

@InitiatingFlow
@StartableByRPC
class ActivateSaleFlow(
    private val saleId: UniqueIdentifier
) : FlowLogic<SignedTransaction>() {

    override val progressTracker = ProgressTracker()

    @Suspendable
    override fun call(): SignedTransaction {
        val notary = serviceHub.networkMapCache.notaryIdentities.first()
        val issuer = ourIdentity

        // Query for the existing sale state
        val saleStateRef = serviceHub.vaultService.queryBy<LaunchpadState>()
            .states.find { it.state.data.saleId == saleId && it.state.data.issuer == issuer }
            ?: throw IllegalArgumentException("Sale not found or not owned by this party")

        val currentSaleState = saleStateRef.state.data

        // Verify the sale can be activated
        if (currentSaleState.status != LaunchpadState.SaleStatus.SCHEDULED) {
            throw IllegalStateException("Sale is not in SCHEDULED status")
        }

        if (Instant.now().isBefore(currentSaleState.startDate)) {
            throw IllegalStateException("Sale start date has not been reached")
        }

        // Create the updated sale state
        val updatedSaleState = currentSaleState.copy(
            status = LaunchpadState.SaleStatus.ACTIVE,
            updatedAt = Instant.now()
        )

        // Build the transaction
        val command = Command(LaunchpadContract.Commands.ActivateSale(), issuer.owningKey)
        val txBuilder = TransactionBuilder(notary)
            .addInputState(saleStateRef)
            .addOutputState(updatedSaleState, LaunchpadContract.ID)
            .addCommand(command)

        // Verify and sign the transaction
        txBuilder.verify(serviceHub)
        val signedTx = serviceHub.signInitialTransaction(txBuilder)

        // Return the signed transaction
        return subFlow(FinalityFlow(signedTx))
    }
}

@InitiatingFlow
@StartableByRPC
class PauseSaleFlow(
    private val saleId: UniqueIdentifier
) : FlowLogic<SignedTransaction>() {

    override val progressTracker = ProgressTracker()

    @Suspendable
    override fun call(): SignedTransaction {
        val notary = serviceHub.networkMapCache.notaryIdentities.first()
        val issuer = ourIdentity

        // Query for the existing sale state
        val saleStateRef = serviceHub.vaultService.queryBy<LaunchpadState>()
            .states.find { it.state.data.saleId == saleId && it.state.data.issuer == issuer }
            ?: throw IllegalArgumentException("Sale not found or not owned by this party")

        val currentSaleState = saleStateRef.state.data

        // Verify the sale can be paused
        if (currentSaleState.status != LaunchpadState.SaleStatus.ACTIVE) {
            throw IllegalStateException("Sale is not in ACTIVE status")
        }

        // Create the updated sale state
        val updatedSaleState = currentSaleState.copy(
            status = LaunchpadState.SaleStatus.PAUSED,
            updatedAt = Instant.now()
        )

        // Build the transaction
        val command = Command(LaunchpadContract.Commands.PauseSale(), issuer.owningKey)
        val txBuilder = TransactionBuilder(notary)
            .addInputState(saleStateRef)
            .addOutputState(updatedSaleState, LaunchpadContract.ID)
            .addCommand(command)

        // Verify and sign the transaction
        txBuilder.verify(serviceHub)
        val signedTx = serviceHub.signInitialTransaction(txBuilder)

        // Return the signed transaction
        return subFlow(FinalityFlow(signedTx))
    }
}

@InitiatingFlow
@StartableByRPC
class CancelSaleFlow(
    private val saleId: UniqueIdentifier
) : FlowLogic<SignedTransaction>() {

    override val progressTracker = ProgressTracker()

    @Suspendable
    override fun call(): SignedTransaction {
        val notary = serviceHub.networkMapCache.notaryIdentities.first()
        val issuer = ourIdentity

        // Query for the existing sale state
        val saleStateRef = serviceHub.vaultService.queryBy<LaunchpadState>()
            .states.find { it.state.data.saleId == saleId && it.state.data.issuer == issuer }
            ?: throw IllegalArgumentException("Sale not found or not owned by this party")

        val currentSaleState = saleStateRef.state.data

        // Verify the sale can be cancelled
        if (currentSaleState.status !in listOf(
            LaunchpadState.SaleStatus.SCHEDULED,
            LaunchpadState.SaleStatus.ACTIVE,
            LaunchpadState.SaleStatus.PAUSED
        )) {
            throw IllegalStateException("Sale cannot be cancelled in current status")
        }

        // Create the updated sale state
        val updatedSaleState = currentSaleState.copy(
            status = LaunchpadState.SaleStatus.CANCELLED,
            updatedAt = Instant.now()
        )

        // Build the transaction
        val command = Command(LaunchpadContract.Commands.CancelSale(), issuer.owningKey)
        val txBuilder = TransactionBuilder(notary)
            .addInputState(saleStateRef)
            .addOutputState(updatedSaleState, LaunchpadContract.ID)
            .addCommand(command)

        // Verify and sign the transaction
        txBuilder.verify(serviceHub)
        val signedTx = serviceHub.signInitialTransaction(txBuilder)

        // Return the signed transaction
        return subFlow(FinalityFlow(signedTx))
    }
}

// ============================================================================
// INVESTMENT FLOWS
// ============================================================================

@InitiatingFlow
@StartableByRPC
class InvestInSaleFlow(
    private val saleId: UniqueIdentifier,
    private val investmentAmount: BigDecimal
) : FlowLogic<SignedTransaction>() {

    override val progressTracker = ProgressTracker()

    @Suspendable
    override fun call(): SignedTransaction {
        val notary = serviceHub.networkMapCache.notaryIdentities.first()
        val investor = ourIdentity

        // Query for the existing sale state
        val saleStateRef = serviceHub.vaultService.queryBy<LaunchpadState>()
            .states.find { it.state.data.saleId == saleId }
            ?: throw IllegalArgumentException("Sale not found")

        val currentSaleState = saleStateRef.state.data

        // Verify the sale can accept investments
        if (!currentSaleState.canAcceptInvestments()) {
            throw IllegalStateException("Sale cannot accept investments at this time")
        }

        // Verify investment amount meets minimum requirement
        if (investmentAmount < currentSaleState.complianceRules.minInvestmentAmount) {
            throw IllegalArgumentException("Investment amount below minimum requirement")
        }

        // Check maximum investment limit
        currentSaleState.complianceRules.maxInvestmentAmount?.let { maxAmount ->
            if (investmentAmount > maxAmount) {
                throw IllegalArgumentException("Investment amount exceeds maximum limit")
            }
        }

        // Calculate tokens to be purchased
        val tokensToPurchase = currentSaleState.calculateTokensForInvestment(investmentAmount)
        
        // Verify sufficient tokens are available
        if (tokensToPurchase > currentSaleState.getRemainingTokens()) {
            throw IllegalArgumentException("Insufficient tokens available for purchase")
        }

        // Create investor participation
        val investorParticipation = LaunchpadState.InvestorParticipation(
            investmentAmount = investmentAmount,
            tokensPurchased = tokensToPurchase,
            investmentDate = Instant.now(),
            isKYCVerified = false, // Will be updated by compliance flow
            isWhitelisted = false, // Will be updated by compliance flow
            isAccreditedInvestor = false // Will be updated by compliance flow
        )

        // Update investors map
        val updatedInvestors = currentSaleState.investors.toMutableMap()
        updatedInvestors[investor] = investorParticipation

        // Create the updated sale state
        val updatedSaleState = currentSaleState.copy(
            amountRaised = currentSaleState.amountRaised + investmentAmount,
            tokensSold = currentSaleState.tokensSold + tokensToPurchase,
            investors = updatedInvestors,
            updatedAt = Instant.now()
        )

        // Build the transaction
        val command = Command(LaunchpadContract.Commands.Invest(), investor.owningKey, currentSaleState.issuer.owningKey)
        val txBuilder = TransactionBuilder(notary)
            .addInputState(saleStateRef)
            .addOutputState(updatedSaleState, LaunchpadContract.ID)
            .addCommand(command)

        // Verify and sign the transaction
        txBuilder.verify(serviceHub)
        val signedTx = serviceHub.signInitialTransaction(txBuilder)

        // Return the signed transaction
        return subFlow(FinalityFlow(signedTx))
    }
}

@InitiatingFlow
@StartableByRPC
class CancelInvestmentFlow(
    private val saleId: UniqueIdentifier
) : FlowLogic<SignedTransaction>() {

    override val progressTracker = ProgressTracker()

    @Suspendable
    override fun call(): SignedTransaction {
        val notary = serviceHub.networkMapCache.notaryIdentities.first()
        val investor = ourIdentity

        // Query for the existing sale state
        val saleStateRef = serviceHub.vaultService.queryBy<LaunchpadState>()
            .states.find { it.state.data.saleId == saleId }
            ?: throw IllegalArgumentException("Sale not found")

        val currentSaleState = saleStateRef.state.data

        // Verify the sale is active
        if (currentSaleState.status != LaunchpadState.SaleStatus.ACTIVE) {
            throw IllegalStateException("Sale is not active")
        }

        // Get investor participation
        val investorParticipation = currentSaleState.investors[investor]
            ?: throw IllegalArgumentException("No investment found for this investor")

        // Update investors map (remove investor)
        val updatedInvestors = currentSaleState.investors.toMutableMap()
        updatedInvestors.remove(investor)

        // Create the updated sale state
        val updatedSaleState = currentSaleState.copy(
            amountRaised = currentSaleState.amountRaised - investorParticipation.investmentAmount,
            tokensSold = currentSaleState.tokensSold - investorParticipation.tokensPurchased,
            investors = updatedInvestors,
            updatedAt = Instant.now()
        )

        // Build the transaction
        val command = Command(LaunchpadContract.Commands.CancelInvestment(), investor.owningKey, currentSaleState.issuer.owningKey)
        val txBuilder = TransactionBuilder(notary)
            .addInputState(saleStateRef)
            .addOutputState(updatedSaleState, LaunchpadContract.ID)
            .addCommand(command)

        // Verify and sign the transaction
        txBuilder.verify(serviceHub)
        val signedTx = serviceHub.signInitialTransaction(txBuilder)

        // Return the signed transaction
        return subFlow(FinalityFlow(signedTx))
    }
}

// ============================================================================
// SALE FINALIZATION FLOWS
// ============================================================================

@InitiatingFlow
@StartableByRPC
class FinalizeSaleFlow(
    private val saleId: UniqueIdentifier
) : FlowLogic<SignedTransaction>() {

    override val progressTracker = ProgressTracker()

    @Suspendable
    override fun call(): SignedTransaction {
        val notary = serviceHub.networkMapCache.notaryIdentities.first()
        val issuer = ourIdentity

        // Query for the existing sale state
        val saleStateRef = serviceHub.vaultService.queryBy<LaunchpadState>()
            .states.find { it.state.data.saleId == saleId && it.state.data.issuer == issuer }
            ?: throw IllegalArgumentException("Sale not found or not owned by this party")

        val currentSaleState = saleStateRef.state.data

        // Verify the sale can be finalized
        if (!currentSaleState.hasEnded()) {
            throw IllegalStateException("Sale has not ended yet")
        }

        if (currentSaleState.status != LaunchpadState.SaleStatus.ACTIVE) {
            throw IllegalStateException("Sale is not in ACTIVE status")
        }

        // Determine final status based on funding goal
        val finalStatus = if (currentSaleState.isSuccessful()) {
            LaunchpadState.SaleStatus.SUCCESSFUL
        } else {
            LaunchpadState.SaleStatus.FAILED
        }

        // Create the updated sale state
        val updatedSaleState = currentSaleState.copy(
            status = finalStatus,
            updatedAt = Instant.now()
        )

        // Build the transaction
        val command = Command(LaunchpadContract.Commands.FinalizeSale(), issuer.owningKey)
        val txBuilder = TransactionBuilder(notary)
            .addInputState(saleStateRef)
            .addOutputState(updatedSaleState, LaunchpadContract.ID)
            .addCommand(command)

        // Verify and sign the transaction
        txBuilder.verify(serviceHub)
        val signedTx = serviceHub.signInitialTransaction(txBuilder)

        // Return the signed transaction
        return subFlow(FinalityFlow(signedTx))
    }
}

@InitiatingFlow
@StartableByRPC
class DistributeTokensFlow(
    private val saleId: UniqueIdentifier,
    private val investor: Party
) : FlowLogic<SignedTransaction>() {

    override val progressTracker = ProgressTracker()

    @Suspendable
    override fun call(): SignedTransaction {
        val notary = serviceHub.networkMapCache.notaryIdentities.first()
        val issuer = ourIdentity

        // Query for the existing sale state
        val saleStateRef = serviceHub.vaultService.queryBy<LaunchpadState>()
            .states.find { it.state.data.saleId == saleId && it.state.data.issuer == issuer }
            ?: throw IllegalArgumentException("Sale not found or not owned by this party")

        val currentSaleState = saleStateRef.state.data

        // Verify the sale was successful
        if (currentSaleState.status != LaunchpadState.SaleStatus.SUCCESSFUL) {
            throw IllegalStateException("Sale was not successful")
        }

        // Get investor participation
        val investorParticipation = currentSaleState.investors[investor]
            ?: throw IllegalArgumentException("No investment found for this investor")

        // Create token distribution state
        val distributionId = UniqueIdentifier()
        val now = Instant.now()
        
        val distributionState = TokenDistributionState(
            distributionId = distributionId,
            saleId = saleId,
            issuer = issuer,
            investor = investor,
            tokensToDistribute = investorParticipation.tokensPurchased,
            distributionDate = now,
            status = TokenDistributionState.DistributionStatus.PENDING,
            lockupEndDate = investorParticipation.lockupEndDate,
            vestingSchedule = investorParticipation.vestingSchedule?.let { schedule ->
                TokenDistributionState.VestingSchedule(
                    cliffEndDate = schedule.cliffEndDate,
                    vestingEndDate = schedule.vestingEndDate,
                    vestingFrequency = Duration.ofDays(30) // Monthly vesting
                )
            },
            createdAt = now,
            updatedAt = now,
            participants = listOf(issuer, investor)
        )

        // Build the transaction
        val command = Command(LaunchpadContract.Commands.DistributeTokens(), issuer.owningKey)
        val txBuilder = TransactionBuilder(notary)
            .addOutputState(distributionState, LaunchpadContract.ID)
            .addCommand(command)

        // Verify and sign the transaction
        txBuilder.verify(serviceHub)
        val signedTx = serviceHub.signInitialTransaction(txBuilder)

        // Return the signed transaction
        return subFlow(FinalityFlow(signedTx))
    }
}

@InitiatingFlow
@StartableByRPC
class ProcessRefundFlow(
    private val saleId: UniqueIdentifier,
    private val investor: Party
) : FlowLogic<SignedTransaction>() {

    override val progressTracker = ProgressTracker()

    @Suspendable
    override fun call(): SignedTransaction {
        val notary = serviceHub.networkMapCache.notaryIdentities.first()
        val issuer = ourIdentity

        // Query for the existing sale state
        val saleStateRef = serviceHub.vaultService.queryBy<LaunchpadState>()
            .states.find { it.state.data.saleId == saleId && it.state.data.issuer == issuer }
            ?: throw IllegalArgumentException("Sale not found or not owned by this party")

        val currentSaleState = saleStateRef.state.data

        // Verify the sale failed
        if (currentSaleState.status != LaunchpadState.SaleStatus.FAILED) {
            throw IllegalStateException("Sale did not fail")
        }

        // Get investor participation
        val investorParticipation = currentSaleState.investors[investor]
            ?: throw IllegalArgumentException("No investment found for this investor")

        // Create refund state
        val refundId = UniqueIdentifier()
        val now = Instant.now()
        
        val refundState = RefundState(
            refundId = refundId,
            saleId = saleId,
            investor = investor,
            refundAmount = investorParticipation.investmentAmount,
            originalInvestmentDate = investorParticipation.investmentDate,
            refundDate = now,
            status = RefundState.RefundStatus.PENDING,
            refundReason = RefundState.RefundReason.SALE_FAILED,
            createdAt = now,
            updatedAt = now,
            participants = listOf(issuer, investor)
        )

        // Build the transaction
        val command = Command(LaunchpadContract.Commands.ProcessRefund(), issuer.owningKey)
        val txBuilder = TransactionBuilder(notary)
            .addOutputState(refundState, LaunchpadContract.ID)
            .addCommand(command)

        // Verify and sign the transaction
        txBuilder.verify(serviceHub)
        val signedTx = serviceHub.signInitialTransaction(txBuilder)

        // Return the signed transaction
        return subFlow(FinalityFlow(signedTx))
    }
}

// ============================================================================
// COMPLIANCE FLOWS
// ============================================================================

@InitiatingFlow
@StartableByRPC
class VerifyKYCFlow(
    private val saleId: UniqueIdentifier,
    private val investor: Party,
    private val isApproved: Boolean,
    private val notes: String? = null
) : FlowLogic<SignedTransaction>() {

    override val progressTracker = ProgressTracker()

    @Suspendable
    override fun call(): SignedTransaction {
        val notary = serviceHub.networkMapCache.notaryIdentities.first()
        val verifier = ourIdentity

        // Query for the existing compliance state
        val complianceStateRef = serviceHub.vaultService.queryBy<ComplianceState>()
            .states.find { it.state.data.saleId == saleId && it.state.data.investor == investor }
            ?: throw IllegalArgumentException("Compliance record not found")

        val currentComplianceState = complianceStateRef.state.data

        // Verify compliance can be updated
        if (currentComplianceState.verificationStatus !in listOf(
            ComplianceState.VerificationStatus.PENDING,
            ComplianceState.VerificationStatus.IN_PROGRESS
        )) {
            throw IllegalStateException("Compliance verification cannot be updated in current status")
        }

        // Create the updated compliance state
        val updatedComplianceState = currentComplianceState.copy(
            verificationStatus = if (isApproved) {
                ComplianceState.VerificationStatus.APPROVED
            } else {
                ComplianceState.VerificationStatus.REJECTED
            },
            verificationDate = Instant.now(),
            verifiedBy = verifier,
            notes = notes,
            updatedAt = Instant.now()
        )

        // Build the transaction
        val command = Command(LaunchpadContract.Commands.VerifyKYC(), verifier.owningKey)
        val txBuilder = TransactionBuilder(notary)
            .addInputState(complianceStateRef)
            .addOutputState(updatedComplianceState, LaunchpadContract.ID)
            .addCommand(command)

        // Verify and sign the transaction
        txBuilder.verify(serviceHub)
        val signedTx = serviceHub.signInitialTransaction(txBuilder)

        // Return the signed transaction
        return subFlow(FinalityFlow(signedTx))
    }
}

@InitiatingFlow
@StartableByRPC
class ApproveWhitelistFlow(
    private val saleId: UniqueIdentifier,
    private val investor: Party,
    private val isApproved: Boolean
) : FlowLogic<SignedTransaction>() {

    override val progressTracker = ProgressTracker()

    @Suspendable
    override fun call(): SignedTransaction {
        val notary = serviceHub.networkMapCache.notaryIdentities.first()
        val issuer = ourIdentity

        // Query for the existing investor state
        val investorStateRef = serviceHub.vaultService.queryBy<InvestorState>()
            .states.find { it.state.data.saleId == saleId && it.state.data.investor == investor }
            ?: throw IllegalArgumentException("Investor record not found")

        val currentInvestorState = investorStateRef.state.data

        // Verify whitelist status can be updated
        if (currentInvestorState.whitelistStatus != InvestorState.WhitelistStatus.PENDING) {
            throw IllegalStateException("Whitelist status cannot be updated in current status")
        }

        // Create the updated investor state
        val updatedInvestorState = currentInvestorState.copy(
            whitelistStatus = if (isApproved) {
                InvestorState.WhitelistStatus.APPROVED
            } else {
                InvestorState.WhitelistStatus.REJECTED
            },
            updatedAt = Instant.now()
        )

        // Build the transaction
        val command = Command(LaunchpadContract.Commands.ApproveWhitelist(), issuer.owningKey)
        val txBuilder = TransactionBuilder(notary)
            .addInputState(investorStateRef)
            .addOutputState(updatedInvestorState, LaunchpadContract.ID)
            .addCommand(command)

        // Verify and sign the transaction
        txBuilder.verify(serviceHub)
        val signedTx = serviceHub.signInitialTransaction(txBuilder)

        // Return the signed transaction
        return subFlow(FinalityFlow(signedTx))
    }
}

// ============================================================================
// QUERY FLOWS
// ============================================================================

@InitiatingFlow
@StartableByRPC
class QuerySalesFlow : FlowLogic<List<LaunchpadState>>() {

    @Suspendable
    override fun call(): List<LaunchpadState> {
        return serviceHub.vaultService.queryBy<LaunchpadState>().states.map { it.state.data }
    }
}

@InitiatingFlow
@StartableByRPC
class QueryInvestorsFlow : FlowLogic<List<InvestorState>>() {

    @Suspendable
    override fun call(): List<InvestorState> {
        return serviceHub.vaultService.queryBy<InvestorState>().states.map { it.state.data }
    }
}

@InitiatingFlow
@StartableByRPC
class QueryDistributionsFlow : FlowLogic<List<TokenDistributionState>>() {

    @Suspendable
    override fun call(): List<TokenDistributionState> {
        return serviceHub.vaultService.queryBy<TokenDistributionState>().states.map { it.state.data }
    }
}

@InitiatingFlow
@StartableByRPC
class QueryRefundsFlow : FlowLogic<List<RefundState>>() {

    @Suspendable
    override fun call(): List<RefundState> {
        return serviceHub.vaultService.queryBy<RefundState>().states.map { it.state.data }
    }
}

@InitiatingFlow
@StartableByRPC
class QueryComplianceFlow : FlowLogic<List<ComplianceState>>() {

    @Suspendable
    override fun call(): List<ComplianceState> {
        return serviceHub.vaultService.queryBy<ComplianceState>().states.map { it.state.data }
    }
}

@InitiatingFlow
@StartableByRPC
class QueryMetricsFlow : FlowLogic<List<SaleMetricsState>>() {

    @Suspendable
    override fun call(): List<SaleMetricsState> {
        return serviceHub.vaultService.queryBy<SaleMetricsState>().states.map { it.state.data }
    }
} 