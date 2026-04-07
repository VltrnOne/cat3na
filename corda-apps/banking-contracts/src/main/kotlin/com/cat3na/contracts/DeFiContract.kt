package com.cat3na.contracts

import net.corda.core.contracts.*
import net.corda.core.transactions.LedgerTransaction
import net.corda.core.identity.AbstractParty
import net.corda.core.identity.Party
import java.math.BigDecimal
import java.time.Instant
import java.util.*

/**
 * Cat3na DeFi Contract - Core DeFi Business Rules
 * 
 * This contract enforces the rules governing all DeFi operations:
 * - Lending pool creation and management
 * - Loan origination and repayment
 * - Atomic swaps and exchanges
 * - Liquidation processes
 * 
 * These rules ensure secure and compliant DeFi operations.
 */
class DeFiContract : Contract {
    companion object {
        const val ID = "com.cat3na.contracts.DeFiContract"
    }

    interface Commands : CommandData {
        // Lending Pool Commands
        class CreatePool : Commands
        class UpdatePool : Commands
        class PausePool : Commands
        class ClosePool : Commands
        
        // Deposit/Withdrawal Commands
        class Deposit : Commands
        class Withdraw : Commands
        
        // Loan Commands
        class TakeLoan : Commands
        class RepayLoan : Commands
        class LiquidateLoan : Commands
        
        // Swap Commands
        class CreateSwap : Commands
        class AcceptSwap : Commands
        class CancelSwap : Commands
        
        // Interest Accrual Commands
        class AccrueInterest : Commands
        class UpdateInterestRate : Commands
    }

    override fun verify(tx: LedgerTransaction) {
        val commands = tx.commands.requireNoDuplicates()
        
        commands.forEach { command ->
            when (command.value) {
                is Commands.CreatePool -> verifyCreatePool(tx, command)
                is Commands.UpdatePool -> verifyUpdatePool(tx, command)
                is Commands.PausePool -> verifyPausePool(tx, command)
                is Commands.ClosePool -> verifyClosePool(tx, command)
                is Commands.Deposit -> verifyDeposit(tx, command)
                is Commands.Withdraw -> verifyWithdraw(tx, command)
                is Commands.TakeLoan -> verifyTakeLoan(tx, command)
                is Commands.RepayLoan -> verifyRepayLoan(tx, command)
                is Commands.LiquidateLoan -> verifyLiquidateLoan(tx, command)
                is Commands.CreateSwap -> verifyCreateSwap(tx, command)
                is Commands.AcceptSwap -> verifyAcceptSwap(tx, command)
                is Commands.CancelSwap -> verifyCancelSwap(tx, command)
                is Commands.AccrueInterest -> verifyAccrueInterest(tx, command)
                is Commands.UpdateInterestRate -> verifyUpdateInterestRate(tx, command)
                else -> throw IllegalArgumentException("Unknown command: ${command.value}")
            }
        }
    }

    private fun verifyCreatePool(tx: LedgerTransaction, command: CommandWithParties<Commands.CreatePool>) {
        requireThat {
            "Pool creation must have exactly one output" using (tx.outputs.size == 1)
            "Pool creation must have no inputs" using (tx.inputs.isEmpty())
            
            val poolState = tx.outputsOfType<LendingPoolState>().single()
            "Pool ID must be unique" using (poolState.poolId != null)
            "Bank ID must be non-empty" using (poolState.bankId.isNotEmpty())
            "Token symbol must be non-empty" using (poolState.tokenSymbol.isNotEmpty())
            "Token address must be non-empty" using (poolState.tokenAddress.isNotEmpty())
            "Initial liquidity must be positive" using (poolState.totalLiquidity > BigDecimal.ZERO)
            "Interest rate must be non-negative" using (poolState.interestRate >= BigDecimal.ZERO)
            "Pool owner must be a valid party" using (poolState.poolOwner is Party)
            "Pool must be created in ACTIVE status" using (poolState.status == LendingPoolState.PoolStatus.ACTIVE)
            "Pool creation time must be valid" using (poolState.createdAt <= Instant.now())
            "Pool update time must equal creation time" using (poolState.updatedAt == poolState.createdAt)
            
            "Pool owner must be a required signer" using (command.signers.contains(poolState.poolOwner.owningKey))
        }
    }

    private fun verifyUpdatePool(tx: LedgerTransaction, command: CommandWithParties<Commands.UpdatePool>) {
        requireThat {
            "Pool update must have exactly one input and one output" using (tx.inputs.size == 1 && tx.outputs.size == 1)
            
            val inputPool = tx.inputsOfType<LendingPoolState>().single()
            val outputPool = tx.outputsOfType<LendingPoolState>().single()
            
            "Pool ID must remain the same" using (inputPool.poolId == outputPool.poolId)
            "Bank ID must remain the same" using (inputPool.bankId == outputPool.bankId)
            "Token symbol must remain the same" using (inputPool.tokenSymbol == outputPool.tokenSymbol)
            "Token address must remain the same" using (inputPool.tokenAddress == outputPool.tokenAddress)
            "Pool owner must remain the same" using (inputPool.poolOwner == outputPool.poolOwner)
            "Pool update time must be after creation time" using (outputPool.updatedAt > outputPool.createdAt)
            "Pool update time must be current" using (outputPool.updatedAt <= Instant.now())
            
            "Pool owner must be a required signer" using (command.signers.contains(outputPool.poolOwner.owningKey))
        }
    }

    private fun verifyPausePool(tx: LedgerTransaction, command: CommandWithParties<Commands.PausePool>) {
        requireThat {
            "Pool pause must have exactly one input and one output" using (tx.inputs.size == 1 && tx.outputs.size == 1)
            
            val inputPool = tx.inputsOfType<LendingPoolState>().single()
            val outputPool = tx.outputsOfType<LendingPoolState>().single()
            
            "Pool must be in ACTIVE status to pause" using (inputPool.status == LendingPoolState.PoolStatus.ACTIVE)
            "Pool must transition to PAUSED status" using (outputPool.status == LendingPoolState.PoolStatus.PAUSED)
            "Pool owner must be a required signer" using (command.signers.contains(outputPool.poolOwner.owningKey))
        }
    }

    private fun verifyClosePool(tx: LedgerTransaction, command: CommandWithParties<Commands.ClosePool>) {
        requireThat {
            "Pool closure must have exactly one input and one output" using (tx.inputs.size == 1 && tx.outputs.size == 1)
            
            val inputPool = tx.inputsOfType<LendingPoolState>().single()
            val outputPool = tx.outputsOfType<LendingPoolState>().single()
            
            "Pool must be in ACTIVE or PAUSED status to close" using (
                inputPool.status == LendingPoolState.PoolStatus.ACTIVE || 
                inputPool.status == LendingPoolState.PoolStatus.PAUSED
            )
            "Pool must transition to CLOSED status" using (outputPool.status == LendingPoolState.PoolStatus.CLOSED)
            "Pool owner must be a required signer" using (command.signers.contains(outputPool.poolOwner.owningKey))
        }
    }

    private fun verifyDeposit(tx: LedgerTransaction, command: CommandWithParties<Commands.Deposit>) {
        requireThat {
            "Deposit must have exactly one input and one output" using (tx.inputs.size == 1 && tx.outputs.size == 1)
            
            val inputPool = tx.inputsOfType<LendingPoolState>().single()
            val outputPool = tx.outputsOfType<LendingPoolState>().single()
            
            "Pool must be in ACTIVE status" using (inputPool.status == LendingPoolState.PoolStatus.ACTIVE)
            "Pool must be able to accept deposits" using (inputPool.canAcceptDeposits())
            "Deposit must increase total liquidity" using (outputPool.totalLiquidity > inputPool.totalLiquidity)
            "Pool ID must remain the same" using (inputPool.poolId == outputPool.poolId)
            "Bank ID must remain the same" using (inputPool.bankId == outputPool.bankId)
            "Token symbol must remain the same" using (inputPool.tokenSymbol == outputPool.tokenSymbol)
            "Token address must remain the same" using (inputPool.tokenAddress == outputPool.tokenAddress)
            "Pool owner must remain the same" using (inputPool.poolOwner == outputPool.poolOwner)
            
            "Pool owner must be a required signer" using (command.signers.contains(outputPool.poolOwner.owningKey))
        }
    }

    private fun verifyWithdraw(tx: LedgerTransaction, command: CommandWithParties<Commands.Withdraw>) {
        requireThat {
            "Withdrawal must have exactly one input and one output" using (tx.inputs.size == 1 && tx.outputs.size == 1)
            
            val inputPool = tx.inputsOfType<LendingPoolState>().single()
            val outputPool = tx.outputsOfType<LendingPoolState>().single()
            
            "Pool must be in ACTIVE status" using (inputPool.status == LendingPoolState.PoolStatus.ACTIVE)
            "Withdrawal must not exceed available liquidity" using (
                inputPool.totalLiquidity - outputPool.totalLiquidity <= inputPool.getAvailableLiquidity()
            )
            "Withdrawal must decrease total liquidity" using (outputPool.totalLiquidity < inputPool.totalLiquidity)
            "Pool ID must remain the same" using (inputPool.poolId == outputPool.poolId)
            "Bank ID must remain the same" using (inputPool.bankId == outputPool.bankId)
            "Token symbol must remain the same" using (inputPool.tokenSymbol == outputPool.tokenSymbol)
            "Token address must remain the same" using (inputPool.tokenAddress == outputPool.tokenAddress)
            "Pool owner must remain the same" using (inputPool.poolOwner == outputPool.poolOwner)
            
            "Pool owner must be a required signer" using (command.signers.contains(outputPool.poolOwner.owningKey))
        }
    }

    private fun verifyTakeLoan(tx: LedgerTransaction, command: CommandWithParties<Commands.TakeLoan>) {
        requireThat {
            "Loan creation must have exactly one input and two outputs" using (tx.inputs.size == 1 && tx.outputs.size == 2)
            
            val inputPool = tx.inputsOfType<LendingPoolState>().single()
            val outputPool = tx.outputsOfType<LendingPoolState>().single()
            val loanState = tx.outputsOfType<LoanState>().single()
            
            "Pool must be in ACTIVE status" using (inputPool.status == LendingPoolState.PoolStatus.ACTIVE)
            "Pool must be able to provide loans" using (inputPool.canProvideLoans())
            "Loan amount must not exceed available liquidity" using (loanState.principal <= inputPool.getAvailableLiquidity())
            "Loan principal must be positive" using (loanState.principal > BigDecimal.ZERO)
            "Loan collateral must be sufficient" using (isCollateralSufficient(loanState.collateral, loanState.principal))
            "Loan collateral ratio must meet minimum requirement" using (
                loanState.collateralRatio >= inputPool.minCollateralRatio
            )
            "Pool ID must remain the same" using (inputPool.poolId == outputPool.poolId)
            "Pool total borrowed must increase" using (outputPool.totalBorrowed > inputPool.totalBorrowed)
            "Loan must reference the correct pool" using (loanState.poolId == inputPool.poolId)
            "Loan due date must be in the future" using (loanState.dueDate > Instant.now())
            
            "Pool owner must be a required signer" using (command.signers.contains(outputPool.poolOwner.owningKey))
            "Borrower must be a required signer" using (command.signers.contains(loanState.borrower.owningKey))
        }
    }

    private fun verifyRepayLoan(tx: LedgerTransaction, command: CommandWithParties<Commands.RepayLoan>) {
        requireThat {
            "Loan repayment must have exactly one input and one output" using (tx.inputs.size == 1 && tx.outputs.size == 1)
            
            val inputLoan = tx.inputsOfType<LoanState>().single()
            val outputLoan = tx.outputsOfType<LoanState>().single()
            
            "Loan must be in ACTIVE status" using (inputLoan.status == LoanState.LoanStatus.ACTIVE)
            "Repayment must reduce total owed" using (outputLoan.totalOwed < inputLoan.totalOwed)
            "Loan ID must remain the same" using (inputLoan.loanId == outputLoan.loanId)
            "Pool ID must remain the same" using (inputLoan.poolId == outputLoan.poolId)
            "Borrower must remain the same" using (inputLoan.borrower == outputLoan.borrower)
            "Principal must remain the same" using (inputLoan.principal == outputLoan.principal)
            
            "Borrower must be a required signer" using (command.signers.contains(outputLoan.borrower.owningKey))
        }
    }

    private fun verifyLiquidateLoan(tx: LedgerTransaction, command: CommandWithParties<Commands.LiquidateLoan>) {
        requireThat {
            "Liquidation must have exactly one input and two outputs" using (tx.inputs.size == 1 && tx.outputs.size == 2)
            
            val inputLoan = tx.inputsOfType<LoanState>().single()
            val outputLoan = tx.outputsOfType<LoanState>().single()
            val liquidationState = tx.outputsOfType<LiquidationState>().single()
            
            "Loan must be in ACTIVE status" using (inputLoan.status == LoanState.LoanStatus.ACTIVE)
            "Loan should be liquidated (collateral ratio too low)" using (inputLoan.shouldBeLiquidated())
            "Liquidation must reference the correct loan" using (liquidationState.loanId == inputLoan.loanId)
            "Liquidation must seize collateral" using (liquidationState.collateralSeized.isNotEmpty())
            "Liquidation must repay debt" using (liquidationState.debtRepaid > BigDecimal.ZERO)
            "Loan status must change to LIQUIDATED" using (outputLoan.status == LoanState.LoanStatus.LIQUIDATED)
            
            "Liquidator must be a required signer" using (command.signers.contains(liquidationState.liquidator.owningKey))
        }
    }

    private fun verifyCreateSwap(tx: LedgerTransaction, command: CommandWithParties<Commands.CreateSwap>) {
        requireThat {
            "Swap creation must have exactly one output" using (tx.outputs.size == 1)
            "Swap creation must have no inputs" using (tx.inputs.isEmpty())
            
            val swapState = tx.outputsOfType<SwapState>().single()
            "Swap ID must be unique" using (swapState.swapId != null)
            "Token amounts must be positive" using (
                swapState.tokenInAmount > BigDecimal.ZERO && swapState.tokenOutAmount > BigDecimal.ZERO
            )
            "Exchange rate must be positive" using (swapState.exchangeRate > BigDecimal.ZERO)
            "Swap must expire in the future" using (swapState.expiresAt > Instant.now())
            "Swap status must be PENDING" using (swapState.status == SwapState.SwapStatus.PENDING)
            "Initiator and counterparty must be different" using (swapState.initiator != swapState.counterparty)
            
            "Initiator must be a required signer" using (command.signers.contains(swapState.initiator.owningKey))
        }
    }

    private fun verifyAcceptSwap(tx: LedgerTransaction, command: CommandWithParties<Commands.AcceptSwap>) {
        requireThat {
            "Swap acceptance must have exactly one input and one output" using (tx.inputs.size == 1 && tx.outputs.size == 1)
            
            val inputSwap = tx.inputsOfType<SwapState>().single()
            val outputSwap = tx.outputsOfType<SwapState>().single()
            
            "Swap must be in PENDING status" using (inputSwap.status == SwapState.SwapStatus.PENDING)
            "Swap must not have expired" using (!inputSwap.hasExpired())
            "Swap status must change to COMPLETED" using (outputSwap.status == SwapState.SwapStatus.COMPLETED)
            "Swap ID must remain the same" using (inputSwap.swapId == outputSwap.swapId)
            
            "Counterparty must be a required signer" using (command.signers.contains(outputSwap.counterparty.owningKey))
        }
    }

    private fun verifyCancelSwap(tx: LedgerTransaction, command: CommandWithParties<Commands.CancelSwap>) {
        requireThat {
            "Swap cancellation must have exactly one input and one output" using (tx.inputs.size == 1 && tx.outputs.size == 1)
            
            val inputSwap = tx.inputsOfType<SwapState>().single()
            val outputSwap = tx.outputsOfType<SwapState>().single()
            
            "Swap must be in PENDING status" using (inputSwap.status == SwapState.SwapStatus.PENDING)
            "Swap status must change to CANCELLED" using (outputSwap.status == SwapState.SwapStatus.CANCELLED)
            "Swap ID must remain the same" using (inputSwap.swapId == outputSwap.swapId)
            
            "Initiator must be a required signer" using (command.signers.contains(outputSwap.initiator.owningKey))
        }
    }

    private fun verifyAccrueInterest(tx: LedgerTransaction, command: CommandWithParties<Commands.AccrueInterest>) {
        requireThat {
            "Interest accrual must have exactly one input and one output" using (tx.inputs.size == 1 && tx.outputs.size == 1)
            
            val inputAccrual = tx.inputsOfType<InterestAccrualState>().single()
            val outputAccrual = tx.outputsOfType<InterestAccrualState>().single()
            
            "Accrual must be in ACTIVE status" using (inputAccrual.status == InterestAccrualState.AccrualStatus.ACTIVE)
            "Interest must be accrued" using (outputAccrual.interestAccrued > inputAccrual.interestAccrued)
            "Accrual ID must remain the same" using (inputAccrual.accrualId == outputAccrual.accrualId)
            "Pool ID must remain the same" using (inputAccrual.poolId == outputAccrual.poolId)
            "Loan ID must remain the same" using (inputAccrual.loanId == outputAccrual.loanId)
            "Borrower must remain the same" using (inputAccrual.borrower == outputAccrual.borrower)
            
            "Pool owner must be a required signer" using (command.signers.contains(outputAccrual.participants.first().owningKey))
        }
    }

    private fun verifyUpdateInterestRate(tx: LedgerTransaction, command: CommandWithParties<Commands.UpdateInterestRate>) {
        requireThat {
            "Interest rate update must have exactly one input and one output" using (tx.inputs.size == 1 && tx.outputs.size == 1)
            
            val inputPool = tx.inputsOfType<LendingPoolState>().single()
            val outputPool = tx.outputsOfType<LendingPoolState>().single()
            
            "Pool must be in ACTIVE status" using (inputPool.status == LendingPoolState.PoolStatus.ACTIVE)
            "New interest rate must be non-negative" using (outputPool.interestRate >= BigDecimal.ZERO)
            "Pool ID must remain the same" using (inputPool.poolId == outputPool.poolId)
            "Bank ID must remain the same" using (inputPool.bankId == outputPool.bankId)
            "Token symbol must remain the same" using (inputPool.tokenSymbol == outputPool.tokenSymbol)
            "Token address must remain the same" using (inputPool.tokenAddress == outputPool.tokenAddress)
            "Pool owner must remain the same" using (inputPool.poolOwner == outputPool.poolOwner)
            
            "Pool owner must be a required signer" using (command.signers.contains(outputPool.poolOwner.owningKey))
        }
    }

    // Helper function for collateral sufficiency check
    private fun isCollateralSufficient(collateral: Map<String, LoanState.CollateralItem>, principal: BigDecimal): Boolean {
        val totalCollateralValue = collateral.values.sumOf { it.currentValue }
        // Require at least 150% collateral ratio
        return totalCollateralValue >= principal.multiply(BigDecimal("1.5"))
    }
} 