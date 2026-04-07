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
 * Cat3na DeFi Flows - Core DeFi Business Logic
 * 
 * This file contains the flows for DeFi functionality:
 * - Lending pool management (create, deposit, withdraw)
 * - Loan operations (take loan, repay loan)
 * - Atomic swaps and exchanges
 * - Liquidation processes
 * 
 * These flows implement the business logic for the DeFi banking engine.
 */

// ============================================================================
// LENDING POOL MANAGEMENT FLOWS
// ============================================================================

@InitiatingFlow
@StartableByRPC
class CreateLendingPoolFlow(
    private val bankId: String,
    private val tokenSymbol: String,
    private val tokenAddress: String,
    private val initialLiquidity: BigDecimal,
    private val interestRate: BigDecimal
) : FlowLogic<SignedTransaction>() {

    override val progressTracker = ProgressTracker()

    @Suspendable
    override fun call(): SignedTransaction {
        val notary = serviceHub.networkMapCache.notaryIdentities.first()
        val poolOwner = ourIdentity

        // Verify the bank exists and is active
        val bankStateRef = serviceHub.vaultService.queryBy<BankState>()
            .states.find { it.state.data.bankId == bankId && it.state.data.status == BankState.BankStatus.ACTIVE }
            ?: throw IllegalArgumentException("Active bank not found")

        // Create the lending pool state
        val poolId = UniqueIdentifier()
        val now = Instant.now()
        
        val poolState = LendingPoolState(
            poolId = poolId,
            bankId = bankId,
            tokenSymbol = tokenSymbol,
            tokenAddress = tokenAddress,
            totalLiquidity = initialLiquidity,
            totalBorrowed = BigDecimal.ZERO,
            availableLiquidity = initialLiquidity,
            interestRate = interestRate,
            utilizationRate = BigDecimal.ZERO,
            poolOwner = poolOwner,
            status = LendingPoolState.PoolStatus.ACTIVE,
            createdAt = now,
            updatedAt = now,
            participants = listOf(poolOwner)
        )

        // Build the transaction
        val command = Command(DeFiContract.Commands.CreatePool(), poolOwner.owningKey)
        val txBuilder = TransactionBuilder(notary)
            .addOutputState(poolState, DeFiContract.ID)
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
class DepositToPoolFlow(
    private val poolId: UniqueIdentifier,
    private val amount: BigDecimal
) : FlowLogic<SignedTransaction>() {

    override val progressTracker = ProgressTracker()

    @Suspendable
    override fun call(): SignedTransaction {
        val notary = serviceHub.networkMapCache.notaryIdentities.first()
        val depositor = ourIdentity

        // Query for the existing pool state
        val poolStateRef = serviceHub.vaultService.queryBy<LendingPoolState>()
            .states.find { it.state.data.poolId == poolId }
            ?: throw IllegalArgumentException("Pool not found")

        val currentPoolState = poolStateRef.state.data

        // Verify the pool can accept deposits
        if (!currentPoolState.canAcceptDeposits()) {
            throw IllegalStateException("Pool cannot accept deposits at this time")
        }

        // Create the updated pool state
        val updatedPoolState = currentPoolState.copy(
            totalLiquidity = currentPoolState.totalLiquidity + amount,
            availableLiquidity = currentPoolState.availableLiquidity + amount,
            utilizationRate = currentPoolState.getUtilizationRate(),
            updatedAt = Instant.now()
        )

        // Build the transaction
        val command = Command(DeFiContract.Commands.Deposit(), currentPoolState.poolOwner.owningKey)
        val txBuilder = TransactionBuilder(notary)
            .addInputState(poolStateRef)
            .addOutputState(updatedPoolState, DeFiContract.ID)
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
class WithdrawFromPoolFlow(
    private val poolId: UniqueIdentifier,
    private val amount: BigDecimal
) : FlowLogic<SignedTransaction>() {

    override val progressTracker = ProgressTracker()

    @Suspendable
    override fun call(): SignedTransaction {
        val notary = serviceHub.networkMapCache.notaryIdentities.first()
        val withdrawer = ourIdentity

        // Query for the existing pool state
        val poolStateRef = serviceHub.vaultService.queryBy<LendingPoolState>()
            .states.find { it.state.data.poolId == poolId }
            ?: throw IllegalArgumentException("Pool not found")

        val currentPoolState = poolStateRef.state.data

        // Verify the pool can handle withdrawals
        if (currentPoolState.status != LendingPoolState.PoolStatus.ACTIVE) {
            throw IllegalStateException("Pool is not active")
        }

        if (amount > currentPoolState.getAvailableLiquidity()) {
            throw IllegalArgumentException("Withdrawal amount exceeds available liquidity")
        }

        // Create the updated pool state
        val updatedPoolState = currentPoolState.copy(
            totalLiquidity = currentPoolState.totalLiquidity - amount,
            availableLiquidity = currentPoolState.availableLiquidity - amount,
            utilizationRate = currentPoolState.getUtilizationRate(),
            updatedAt = Instant.now()
        )

        // Build the transaction
        val command = Command(DeFiContract.Commands.Withdraw(), currentPoolState.poolOwner.owningKey)
        val txBuilder = TransactionBuilder(notary)
            .addInputState(poolStateRef)
            .addOutputState(updatedPoolState, DeFiContract.ID)
            .addCommand(command)

        // Verify and sign the transaction
        txBuilder.verify(serviceHub)
        val signedTx = serviceHub.signInitialTransaction(txBuilder)

        // Return the signed transaction
        return subFlow(FinalityFlow(signedTx))
    }
}

// ============================================================================
// LOAN MANAGEMENT FLOWS
// ============================================================================

@InitiatingFlow
@StartableByRPC
class TakeLoanFlow(
    private val poolId: UniqueIdentifier,
    private val principal: BigDecimal,
    private val collateral: Map<String, LoanState.CollateralItem>,
    private val dueDate: Instant
) : FlowLogic<SignedTransaction>() {

    override val progressTracker = ProgressTracker()

    @Suspendable
    override fun call(): SignedTransaction {
        val notary = serviceHub.networkMapCache.notaryIdentities.first()
        val borrower = ourIdentity

        // Query for the existing pool state
        val poolStateRef = serviceHub.vaultService.queryBy<LendingPoolState>()
            .states.find { it.state.data.poolId == poolId }
            ?: throw IllegalArgumentException("Pool not found")

        val currentPoolState = poolStateRef.state.data

        // Verify the pool can provide loans
        if (!currentPoolState.canProvideLoans()) {
            throw IllegalStateException("Pool cannot provide loans at this time")
        }

        if (principal > currentPoolState.getAvailableLiquidity()) {
            throw IllegalArgumentException("Loan amount exceeds available liquidity")
        }

        // Calculate collateral ratio
        val totalCollateralValue = collateral.values.sumOf { it.currentValue }
        val collateralRatio = if (principal > BigDecimal.ZERO) {
            totalCollateralValue.divide(principal, 4, BigDecimal.ROUND_HALF_UP)
        } else {
            BigDecimal.ZERO
        }

        // Verify collateral ratio meets minimum requirement
        if (collateralRatio < currentPoolState.minCollateralRatio) {
            throw IllegalArgumentException("Insufficient collateral ratio")
        }

        // Create the loan state
        val loanId = UniqueIdentifier()
        val now = Instant.now()
        
        val loanState = LoanState(
            loanId = loanId,
            poolId = poolId,
            borrower = borrower,
            principal = principal,
            collateral = collateral,
            interestAccrued = BigDecimal.ZERO,
            totalOwed = principal, // Initially, total owed equals principal
            dueDate = dueDate,
            status = LoanState.LoanStatus.ACTIVE,
            collateralRatio = collateralRatio,
            createdAt = now,
            updatedAt = now,
            participants = listOf(borrower, currentPoolState.poolOwner)
        )

        // Create the updated pool state
        val updatedPoolState = currentPoolState.copy(
            totalBorrowed = currentPoolState.totalBorrowed + principal,
            availableLiquidity = currentPoolState.availableLiquidity - principal,
            utilizationRate = currentPoolState.getUtilizationRate(),
            updatedAt = now
        )

        // Build the transaction
        val command = Command(DeFiContract.Commands.TakeLoan(), borrower.owningKey, currentPoolState.poolOwner.owningKey)
        val txBuilder = TransactionBuilder(notary)
            .addInputState(poolStateRef)
            .addOutputState(updatedPoolState, DeFiContract.ID)
            .addOutputState(loanState, DeFiContract.ID)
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
class RepayLoanFlow(
    private val loanId: UniqueIdentifier,
    private val repaymentAmount: BigDecimal
) : FlowLogic<SignedTransaction>() {

    override val progressTracker = ProgressTracker()

    @Suspendable
    override fun call(): SignedTransaction {
        val notary = serviceHub.networkMapCache.notaryIdentities.first()
        val borrower = ourIdentity

        // Query for the existing loan state
        val loanStateRef = serviceHub.vaultService.queryBy<LoanState>()
            .states.find { it.state.data.loanId == loanId && it.state.data.borrower == borrower }
            ?: throw IllegalArgumentException("Loan not found or not owned by this party")

        val currentLoanState = loanStateRef.state.data

        // Verify the loan is active
        if (currentLoanState.status != LoanState.LoanStatus.ACTIVE) {
            throw IllegalStateException("Loan is not active")
        }

        // Calculate new total owed
        val newTotalOwed = currentLoanState.totalOwed - repaymentAmount
        if (newTotalOwed < BigDecimal.ZERO) {
            throw IllegalArgumentException("Repayment amount exceeds total owed")
        }

        // Determine new loan status
        val newStatus = if (newTotalOwed <= BigDecimal.ZERO) {
            LoanState.LoanStatus.REPAID
        } else {
            LoanState.LoanStatus.PARTIALLY_REPAID
        }

        // Create the updated loan state
        val updatedLoanState = currentLoanState.copy(
            totalOwed = newTotalOwed,
            status = newStatus,
            updatedAt = Instant.now()
        )

        // Build the transaction
        val command = Command(DeFiContract.Commands.RepayLoan(), borrower.owningKey)
        val txBuilder = TransactionBuilder(notary)
            .addInputState(loanStateRef)
            .addOutputState(updatedLoanState, DeFiContract.ID)
            .addCommand(command)

        // Verify and sign the transaction
        txBuilder.verify(serviceHub)
        val signedTx = serviceHub.signInitialTransaction(txBuilder)

        // Return the signed transaction
        return subFlow(FinalityFlow(signedTx))
    }
}

// ============================================================================
// ATOMIC SWAP FLOWS
// ============================================================================

@InitiatingFlow
@StartableByRPC
class CreateSwapFlow(
    private val counterparty: Party,
    private val tokenInSymbol: String,
    private val tokenInAmount: BigDecimal,
    private val tokenInAddress: String,
    private val tokenOutSymbol: String,
    private val tokenOutAmount: BigDecimal,
    private val tokenOutAddress: String,
    private val exchangeRate: BigDecimal,
    private val expiresInMinutes: Long = 30
) : FlowLogic<SignedTransaction>() {

    override val progressTracker = ProgressTracker()

    @Suspendable
    override fun call(): SignedTransaction {
        val notary = serviceHub.networkMapCache.notaryIdentities.first()
        val initiator = ourIdentity

        // Create the swap state
        val swapId = UniqueIdentifier()
        val now = Instant.now()
        val expiresAt = now.plus(Duration.ofMinutes(expiresInMinutes))
        
        val swapState = SwapState(
            swapId = swapId,
            initiator = initiator,
            counterparty = counterparty,
            tokenInSymbol = tokenInSymbol,
            tokenInAmount = tokenInAmount,
            tokenInAddress = tokenInAddress,
            tokenOutSymbol = tokenOutSymbol,
            tokenOutAmount = tokenOutAmount,
            tokenOutAddress = tokenOutAddress,
            exchangeRate = exchangeRate,
            status = SwapState.SwapStatus.PENDING,
            expiresAt = expiresAt,
            createdAt = now,
            updatedAt = now,
            participants = listOf(initiator, counterparty)
        )

        // Build the transaction
        val command = Command(DeFiContract.Commands.CreateSwap(), initiator.owningKey)
        val txBuilder = TransactionBuilder(notary)
            .addOutputState(swapState, DeFiContract.ID)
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
class AcceptSwapFlow(
    private val swapId: UniqueIdentifier
) : FlowLogic<SignedTransaction>() {

    override val progressTracker = ProgressTracker()

    @Suspendable
    override fun call(): SignedTransaction {
        val notary = serviceHub.networkMapCache.notaryIdentities.first()
        val counterparty = ourIdentity

        // Query for the existing swap state
        val swapStateRef = serviceHub.vaultService.queryBy<SwapState>()
            .states.find { it.state.data.swapId == swapId && it.state.data.counterparty == counterparty }
            ?: throw IllegalArgumentException("Swap not found or not available for this party")

        val currentSwapState = swapStateRef.state.data

        // Verify the swap is valid
        if (!currentSwapState.isValid()) {
            throw IllegalStateException("Swap is not valid or has expired")
        }

        // Create the updated swap state
        val updatedSwapState = currentSwapState.copy(
            status = SwapState.SwapStatus.COMPLETED,
            updatedAt = Instant.now()
        )

        // Build the transaction
        val command = Command(DeFiContract.Commands.AcceptSwap(), counterparty.owningKey)
        val txBuilder = TransactionBuilder(notary)
            .addInputState(swapStateRef)
            .addOutputState(updatedSwapState, DeFiContract.ID)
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
class CancelSwapFlow(
    private val swapId: UniqueIdentifier
) : FlowLogic<SignedTransaction>() {

    override val progressTracker = ProgressTracker()

    @Suspendable
    override fun call(): SignedTransaction {
        val notary = serviceHub.networkMapCache.notaryIdentities.first()
        val initiator = ourIdentity

        // Query for the existing swap state
        val swapStateRef = serviceHub.vaultService.queryBy<SwapState>()
            .states.find { it.state.data.swapId == swapId && it.state.data.initiator == initiator }
            ?: throw IllegalArgumentException("Swap not found or not owned by this party")

        val currentSwapState = swapStateRef.state.data

        // Verify the swap is pending
        if (currentSwapState.status != SwapState.SwapStatus.PENDING) {
            throw IllegalStateException("Swap is not in pending status")
        }

        // Create the updated swap state
        val updatedSwapState = currentSwapState.copy(
            status = SwapState.SwapStatus.CANCELLED,
            updatedAt = Instant.now()
        )

        // Build the transaction
        val command = Command(DeFiContract.Commands.CancelSwap(), initiator.owningKey)
        val txBuilder = TransactionBuilder(notary)
            .addInputState(swapStateRef)
            .addOutputState(updatedSwapState, DeFiContract.ID)
            .addCommand(command)

        // Verify and sign the transaction
        txBuilder.verify(serviceHub)
        val signedTx = serviceHub.signInitialTransaction(txBuilder)

        // Return the signed transaction
        return subFlow(FinalityFlow(signedTx))
    }
}

// ============================================================================
// LIQUIDATION FLOWS
// ============================================================================

@InitiatingFlow
@StartableByRPC
class LiquidateLoanFlow(
    private val loanId: UniqueIdentifier
) : FlowLogic<SignedTransaction>() {

    override val progressTracker = ProgressTracker()

    @Suspendable
    override fun call(): SignedTransaction {
        val notary = serviceHub.networkMapCache.notaryIdentities.first()
        val liquidator = ourIdentity

        // Query for the existing loan state
        val loanStateRef = serviceHub.vaultService.queryBy<LoanState>()
            .states.find { it.state.data.loanId == loanId }
            ?: throw IllegalArgumentException("Loan not found")

        val currentLoanState = loanStateRef.state.data

        // Verify the loan should be liquidated
        if (!currentLoanState.shouldBeLiquidated()) {
            throw IllegalStateException("Loan does not meet liquidation criteria")
        }

        // Calculate liquidation bonus (5% of debt)
        val liquidationBonus = currentLoanState.totalOwed.multiply(BigDecimal("0.05"))

        // Create liquidation state
        val liquidationId = UniqueIdentifier()
        val now = Instant.now()
        
        val liquidationState = LiquidationState(
            liquidationId = liquidationId,
            loanId = loanId,
            liquidator = liquidator,
            borrower = currentLoanState.borrower,
            collateralSeized = currentLoanState.collateral.mapValues { it.value.amount },
            debtRepaid = currentLoanState.totalOwed,
            liquidationBonus = liquidationBonus,
            status = LiquidationState.LiquidationStatus.IN_PROGRESS,
            createdAt = now,
            updatedAt = now,
            participants = listOf(liquidator, currentLoanState.borrower)
        )

        // Create the updated loan state
        val updatedLoanState = currentLoanState.copy(
            status = LoanState.LoanStatus.LIQUIDATED,
            updatedAt = now
        )

        // Build the transaction
        val command = Command(DeFiContract.Commands.LiquidateLoan(), liquidator.owningKey)
        val txBuilder = TransactionBuilder(notary)
            .addInputState(loanStateRef)
            .addOutputState(updatedLoanState, DeFiContract.ID)
            .addOutputState(liquidationState, DeFiContract.ID)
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
class QueryLendingPoolsFlow : FlowLogic<List<LendingPoolState>>() {

    @Suspendable
    override fun call(): List<LendingPoolState> {
        return serviceHub.vaultService.queryBy<LendingPoolState>().states.map { it.state.data }
    }
}

@InitiatingFlow
@StartableByRPC
class QueryLoansFlow : FlowLogic<List<LoanState>>() {

    @Suspendable
    override fun call(): List<LoanState> {
        return serviceHub.vaultService.queryBy<LoanState>().states.map { it.state.data }
    }
}

@InitiatingFlow
@StartableByRPC
class QuerySwapsFlow : FlowLogic<List<SwapState>>() {

    @Suspendable
    override fun call(): List<SwapState> {
        return serviceHub.vaultService.queryBy<SwapState>().states.map { it.state.data }
    }
}

@InitiatingFlow
@StartableByRPC
class QueryLiquidationsFlow : FlowLogic<List<LiquidationState>>() {

    @Suspendable
    override fun call(): List<LiquidationState> {
        return serviceHub.vaultService.queryBy<LiquidationState>().states.map { it.state.data }
    }
} 