package com.cat3na.contracts

import net.corda.core.contracts.*
import net.corda.core.identity.AbstractParty
import net.corda.core.identity.Party
import java.math.BigDecimal
import java.time.Instant
import java.util.*

/**
 * Cat3na DeFi States - Core DeFi Components
 * 
 * This file defines the foundational states for DeFi functionality:
 * - LendingPoolState: Represents a liquidity pool for lending/borrowing
 * - LoanState: Represents individual loans with collateral
 * - SwapState: Represents atomic token swaps
 * 
 * These states form the core primitives for the DeFi banking engine.
 */

@BelongsToContract(DeFiContract::class)
data class LendingPoolState(
    val poolId: UniqueIdentifier,
    val bankId: String,
    val tokenSymbol: String, // The symbol of the token in this pool (e.g., "CUSD")
    val tokenAddress: String, // The contract address of the token
    val totalLiquidity: BigDecimal, // Total amount of tokens currently in the pool
    val totalBorrowed: BigDecimal, // Total amount currently borrowed
    val availableLiquidity: BigDecimal, // Available liquidity for borrowing
    val interestRate: BigDecimal, // The current interest rate for borrowers (APY)
    val utilizationRate: BigDecimal, // Current utilization rate of the pool
    val maxUtilizationRate: BigDecimal = BigDecimal("0.85"), // Maximum utilization rate (85%)
    val minCollateralRatio: BigDecimal = BigDecimal("1.5"), // Minimum collateral ratio (150%)
    val liquidationThreshold: BigDecimal = BigDecimal("1.1"), // Liquidation threshold (110%)
    val poolOwner: AbstractParty, // The bank that owns the pool
    val status: PoolStatus = PoolStatus.ACTIVE,
    val createdAt: Instant,
    val updatedAt: Instant,
    override val participants: List<AbstractParty>
) : LinearState {
    override val linearId = poolId
    
    enum class PoolStatus {
        ACTIVE, PAUSED, CLOSED, LIQUIDATED
    }
    
    // Calculate available liquidity
    fun getAvailableLiquidity(): BigDecimal {
        return totalLiquidity - totalBorrowed
    }
    
    // Calculate utilization rate
    fun getUtilizationRate(): BigDecimal {
        return if (totalLiquidity > BigDecimal.ZERO) {
            totalBorrowed.divide(totalLiquidity, 4, BigDecimal.ROUND_HALF_UP)
        } else {
            BigDecimal.ZERO
        }
    }
    
    // Check if pool can accept more deposits
    fun canAcceptDeposits(): Boolean {
        return status == PoolStatus.ACTIVE && utilizationRate < maxUtilizationRate
    }
    
    // Check if pool can provide loans
    fun canProvideLoans(): Boolean {
        return status == PoolStatus.ACTIVE && availableLiquidity > BigDecimal.ZERO
    }
}

@BelongsToContract(DeFiContract::class)
data class LoanState(
    val loanId: UniqueIdentifier,
    val poolId: UniqueIdentifier, // The pool the loan was taken from
    val borrower: AbstractParty,
    val principal: BigDecimal, // The original loan amount
    val collateral: Map<String, CollateralItem>, // Collateral tokens and amounts
    val interestAccrued: BigDecimal = BigDecimal.ZERO,
    val totalOwed: BigDecimal, // Principal + accrued interest
    val dueDate: Instant,
    val status: LoanStatus = LoanStatus.ACTIVE,
    val collateralRatio: BigDecimal, // Current collateral ratio
    val liquidationPrice: BigDecimal? = null, // Price at which loan gets liquidated
    val createdAt: Instant,
    val updatedAt: Instant,
    override val participants: List<AbstractParty>
) : LinearState {
    override val linearId = loanId
    
    enum class LoanStatus {
        ACTIVE, REPAID, DEFAULTED, LIQUIDATED, PARTIALLY_REPAID
    }
    
    data class CollateralItem(
        val tokenSymbol: String,
        val amount: BigDecimal,
        val tokenAddress: String,
        val currentValue: BigDecimal // Current market value of this collateral
    )
    
    // Calculate total collateral value
    fun getTotalCollateralValue(): BigDecimal {
        return collateral.values.sumOf { it.currentValue }
    }
    
    // Calculate current collateral ratio
    fun getCurrentCollateralRatio(): BigDecimal {
        return if (totalOwed > BigDecimal.ZERO) {
            getTotalCollateralValue().divide(totalOwed, 4, BigDecimal.ROUND_HALF_UP)
        } else {
            BigDecimal.ZERO
        }
    }
    
    // Check if loan is healthy (above liquidation threshold)
    fun isHealthy(): Boolean {
        return getCurrentCollateralRatio() >= BigDecimal("1.1") // 110% collateral ratio
    }
    
    // Check if loan should be liquidated
    fun shouldBeLiquidated(): Boolean {
        return getCurrentCollateralRatio() < BigDecimal("1.05") // 105% collateral ratio
    }
}

@BelongsToContract(DeFiContract::class)
data class SwapState(
    val swapId: UniqueIdentifier,
    val initiator: AbstractParty, // Party initiating the swap
    val counterparty: AbstractParty, // Counterparty in the swap
    val tokenInSymbol: String, // Token being offered
    val tokenInAmount: BigDecimal, // Amount of token being offered
    val tokenInAddress: String, // Contract address of token being offered
    val tokenOutSymbol: String, // Token being requested
    val tokenOutAmount: BigDecimal, // Amount of token being requested
    val tokenOutAddress: String, // Contract address of token being requested
    val exchangeRate: BigDecimal, // Exchange rate for the swap
    val slippageTolerance: BigDecimal = BigDecimal("0.01"), // 1% slippage tolerance
    val status: SwapStatus = SwapStatus.PENDING,
    val expiresAt: Instant, // Swap expiration time
    val createdAt: Instant,
    val updatedAt: Instant,
    override val participants: List<AbstractParty>
) : LinearState {
    override val linearId = swapId
    
    enum class SwapStatus {
        PENDING, COMPLETED, CANCELLED, EXPIRED, FAILED
    }
    
    // Check if swap is still valid
    fun isValid(): Boolean {
        return status == SwapStatus.PENDING && Instant.now().isBefore(expiresAt)
    }
    
    // Check if swap has expired
    fun hasExpired(): Boolean {
        return Instant.now().isAfter(expiresAt)
    }
    
    // Calculate price impact
    fun getPriceImpact(): BigDecimal {
        // This would be calculated based on market conditions
        // For now, return a default value
        return BigDecimal("0.005") // 0.5% price impact
    }
}

@BelongsToContract(DeFiContract::class)
data class LiquidationState(
    val liquidationId: UniqueIdentifier,
    val loanId: UniqueIdentifier, // The loan being liquidated
    val liquidator: AbstractParty, // Party performing the liquidation
    val borrower: AbstractParty, // Original borrower
    val collateralSeized: Map<String, BigDecimal>, // Collateral tokens seized
    val debtRepaid: BigDecimal, // Amount of debt repaid
    val liquidationBonus: BigDecimal, // Bonus given to liquidator (typically 5-10%)
    val status: LiquidationStatus = LiquidationStatus.IN_PROGRESS,
    val createdAt: Instant,
    val updatedAt: Instant,
    override val participants: List<AbstractParty>
) : LinearState {
    override val linearId = liquidationId
    
    enum class LiquidationStatus {
        IN_PROGRESS, COMPLETED, FAILED, CANCELLED
    }
}

@BelongsToContract(DeFiContract::class)
data class InterestAccrualState(
    val accrualId: UniqueIdentifier,
    val poolId: UniqueIdentifier, // The pool for which interest is being accrued
    val loanId: UniqueIdentifier, // The loan for which interest is being accrued
    val borrower: AbstractParty,
    val interestRate: BigDecimal, // Annual interest rate
    val principal: BigDecimal, // Principal amount
    val interestAccrued: BigDecimal, // Interest accrued since last update
    val lastAccrualTime: Instant, // Last time interest was accrued
    val nextAccrualTime: Instant, // Next scheduled accrual time
    val status: AccrualStatus = AccrualStatus.ACTIVE,
    override val participants: List<AbstractParty>
) : LinearState {
    override val linearId = accrualId
    
    enum class AccrualStatus {
        ACTIVE, PAUSED, COMPLETED
    }
    
    // Calculate daily interest rate
    fun getDailyInterestRate(): BigDecimal {
        return interestRate.divide(BigDecimal("365"), 8, BigDecimal.ROUND_HALF_UP)
    }
    
    // Calculate interest for a given time period
    fun calculateInterestForPeriod(startTime: Instant, endTime: Instant): BigDecimal {
        val days = java.time.Duration.between(startTime, endTime).toDays()
        val dailyRate = getDailyInterestRate()
        return principal.multiply(dailyRate).multiply(BigDecimal(days))
    }
} 