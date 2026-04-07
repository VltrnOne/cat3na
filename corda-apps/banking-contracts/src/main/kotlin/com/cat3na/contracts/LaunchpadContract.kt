package com.cat3na.contracts

import net.corda.core.contracts.*
import net.corda.core.transactions.LedgerTransaction
import net.corda.core.identity.AbstractParty
import net.corda.core.identity.Party
import java.math.BigDecimal
import java.time.Instant
import java.time.Duration
import java.util.*

/**
 * Cat3na Launchpad Contract - ICO/STO Business Rules
 * 
 * This contract enforces the rules governing all ICO/STO operations:
 * - Token sale creation and management
 * - Investor participation and compliance
 * - Token distribution and refunds
 * - Compliance verification and KYC
 * 
 * These rules ensure secure and compliant token sales.
 */
class LaunchpadContract : Contract {
    companion object {
        const val ID = "com.cat3na.contracts.LaunchpadContract"
    }

    interface Commands : CommandData {
        // Sale Management Commands
        class CreateSale : Commands
        class UpdateSale : Commands
        class ActivateSale : Commands
        class PauseSale : Commands
        class CancelSale : Commands
        
        // Investment Commands
        class Invest : Commands
        class UpdateInvestment : Commands
        class CancelInvestment : Commands
        
        // Sale Finalization Commands
        class FinalizeSale : Commands
        class DistributeTokens : Commands
        class ProcessRefund : Commands
        
        // Compliance Commands
        class VerifyKYC : Commands
        class ApproveWhitelist : Commands
        class VerifyAccreditedInvestor : Commands
        class UpdateCompliance : Commands
        
        // Metrics Commands
        class UpdateMetrics : Commands
    }

    override fun verify(tx: LedgerTransaction) {
        val commands = tx.commands.requireNoDuplicates()
        
        commands.forEach { command ->
            when (command.value) {
                is Commands.CreateSale -> verifyCreateSale(tx, command)
                is Commands.UpdateSale -> verifyUpdateSale(tx, command)
                is Commands.ActivateSale -> verifyActivateSale(tx, command)
                is Commands.PauseSale -> verifyPauseSale(tx, command)
                is Commands.CancelSale -> verifyCancelSale(tx, command)
                is Commands.Invest -> verifyInvest(tx, command)
                is Commands.UpdateInvestment -> verifyUpdateInvestment(tx, command)
                is Commands.CancelInvestment -> verifyCancelInvestment(tx, command)
                is Commands.FinalizeSale -> verifyFinalizeSale(tx, command)
                is Commands.DistributeTokens -> verifyDistributeTokens(tx, command)
                is Commands.ProcessRefund -> verifyProcessRefund(tx, command)
                is Commands.VerifyKYC -> verifyVerifyKYC(tx, command)
                is Commands.ApproveWhitelist -> verifyApproveWhitelist(tx, command)
                is Commands.VerifyAccreditedInvestor -> verifyVerifyAccreditedInvestor(tx, command)
                is Commands.UpdateCompliance -> verifyUpdateCompliance(tx, command)
                is Commands.UpdateMetrics -> verifyUpdateMetrics(tx, command)
                else -> throw IllegalArgumentException("Unknown command: ${command.value}")
            }
        }
    }

    private fun verifyCreateSale(tx: LedgerTransaction, command: CommandWithParties<Commands.CreateSale>) {
        requireThat {
            "Sale creation must have exactly one output" using (tx.outputs.size == 1)
            "Sale creation must have no inputs" using (tx.inputs.isEmpty())
            
            val saleState = tx.outputsOfType<LaunchpadState>().single()
            "Sale ID must be unique" using (saleState.saleId != null)
            "Bank ID must be non-empty" using (saleState.bankId.isNotEmpty())
            "Token symbols must be non-empty" using (
                saleState.tokenToSellSymbol.isNotEmpty() && saleState.tokenToAcceptSymbol.isNotEmpty()
            )
            "Token addresses must be non-empty" using (
                saleState.tokenToSellAddress.isNotEmpty() && saleState.tokenToAcceptAddress.isNotEmpty()
            )
            "Total tokens for sale must be positive" using (saleState.totalTokensForSale > BigDecimal.ZERO)
            "Price per token must be positive" using (saleState.pricePerToken > BigDecimal.ZERO)
            "Funding goal must be positive" using (saleState.fundingGoal > BigDecimal.ZERO)
            "End date must be after start date" using (saleState.endDate > saleState.startDate)
            "Start date must be in the future" using (saleState.startDate > Instant.now())
            "Sale must be created in SCHEDULED status" using (saleState.status == LaunchpadState.SaleStatus.SCHEDULED)
            "Issuer must be a valid party" using (saleState.issuer is Party)
            "Sale creation time must be valid" using (saleState.createdAt <= Instant.now())
            "Sale update time must equal creation time" using (saleState.updatedAt == saleState.createdAt)
            
            "Issuer must be a required signer" using (command.signers.contains(saleState.issuer.owningKey))
        }
    }

    private fun verifyUpdateSale(tx: LedgerTransaction, command: CommandWithParties<Commands.UpdateSale>) {
        requireThat {
            "Sale update must have exactly one input and one output" using (tx.inputs.size == 1 && tx.outputs.size == 1)
            
            val inputSale = tx.inputsOfType<LaunchpadState>().single()
            val outputSale = tx.outputsOfType<LaunchpadState>().single()
            
            "Sale ID must remain the same" using (inputSale.saleId == outputSale.saleId)
            "Bank ID must remain the same" using (inputSale.bankId == outputSale.bankId)
            "Issuer must remain the same" using (inputSale.issuer == outputSale.issuer)
            "Token symbols must remain the same" using (
                inputSale.tokenToSellSymbol == outputSale.tokenToSellSymbol &&
                inputSale.tokenToAcceptSymbol == outputSale.tokenToAcceptSymbol
            )
            "Token addresses must remain the same" using (
                inputSale.tokenToSellAddress == outputSale.tokenToSellAddress &&
                inputSale.tokenToAcceptAddress == outputSale.tokenToAcceptAddress
            )
            "Total tokens for sale must remain the same" using (inputSale.totalTokensForSale == outputSale.totalTokensForSale)
            "Price per token must remain the same" using (inputSale.pricePerToken == outputSale.pricePerToken)
            "Funding goal must remain the same" using (inputSale.fundingGoal == outputSale.fundingGoal)
            "Start date must remain the same" using (inputSale.startDate == outputSale.startDate)
            "End date must remain the same" using (inputSale.endDate == outputSale.endDate)
            "Sale update time must be after creation time" using (outputSale.updatedAt > outputSale.createdAt)
            "Sale update time must be current" using (outputSale.updatedAt <= Instant.now())
            
            "Issuer must be a required signer" using (command.signers.contains(outputSale.issuer.owningKey))
        }
    }

    private fun verifyActivateSale(tx: LedgerTransaction, command: CommandWithParties<Commands.ActivateSale>) {
        requireThat {
            "Sale activation must have exactly one input and one output" using (tx.inputs.size == 1 && tx.outputs.size == 1)
            
            val inputSale = tx.inputsOfType<LaunchpadState>().single()
            val outputSale = tx.outputsOfType<LaunchpadState>().single()
            
            "Sale must be in SCHEDULED status to activate" using (inputSale.status == LaunchpadState.SaleStatus.SCHEDULED)
            "Sale must transition to ACTIVE status" using (outputSale.status == LaunchpadState.SaleStatus.ACTIVE)
            "Sale start date must be reached" using (Instant.now().isAfter(inputSale.startDate))
            
            "Issuer must be a required signer" using (command.signers.contains(outputSale.issuer.owningKey))
        }
    }

    private fun verifyPauseSale(tx: LedgerTransaction, command: CommandWithParties<Commands.PauseSale>) {
        requireThat {
            "Sale pause must have exactly one input and one output" using (tx.inputs.size == 1 && tx.outputs.size == 1)
            
            val inputSale = tx.inputsOfType<LaunchpadState>().single()
            val outputSale = tx.outputsOfType<LaunchpadState>().single()
            
            "Sale must be in ACTIVE status to pause" using (inputSale.status == LaunchpadState.SaleStatus.ACTIVE)
            "Sale must transition to PAUSED status" using (outputSale.status == LaunchpadState.SaleStatus.PAUSED)
            
            "Issuer must be a required signer" using (command.signers.contains(outputSale.issuer.owningKey))
        }
    }

    private fun verifyCancelSale(tx: LedgerTransaction, command: CommandWithParties<Commands.CancelSale>) {
        requireThat {
            "Sale cancellation must have exactly one input and one output" using (tx.inputs.size == 1 && tx.outputs.size == 1)
            
            val inputSale = tx.inputsOfType<LaunchpadState>().single()
            val outputSale = tx.outputsOfType<LaunchpadState>().single()
            
            "Sale must be in SCHEDULED, ACTIVE, or PAUSED status to cancel" using (
                inputSale.status == LaunchpadState.SaleStatus.SCHEDULED ||
                inputSale.status == LaunchpadState.SaleStatus.ACTIVE ||
                inputSale.status == LaunchpadState.SaleStatus.PAUSED
            )
            "Sale must transition to CANCELLED status" using (outputSale.status == LaunchpadState.SaleStatus.CANCELLED)
            
            "Issuer must be a required signer" using (command.signers.contains(outputSale.issuer.owningKey))
        }
    }

    private fun verifyInvest(tx: LedgerTransaction, command: CommandWithParties<Commands.Invest>) {
        requireThat {
            "Investment must have exactly one input and one output" using (tx.inputs.size == 1 && tx.outputs.size == 1)
            
            val inputSale = tx.inputsOfType<LaunchpadState>().single()
            val outputSale = tx.outputsOfType<LaunchpadState>().single()
            
            "Sale must be in ACTIVE status" using (inputSale.status == LaunchpadState.SaleStatus.ACTIVE)
            "Sale must be able to accept investments" using (inputSale.canAcceptInvestments())
            "Investment must increase amount raised" using (outputSale.amountRaised > inputSale.amountRaised)
            "Investment must increase tokens sold" using (outputSale.tokensSold > inputSale.tokensSold)
            "Sale ID must remain the same" using (inputSale.saleId == outputSale.saleId)
            "Bank ID must remain the same" using (inputSale.bankId == outputSale.bankId)
            "Issuer must remain the same" using (inputSale.issuer == outputSale.issuer)
            "Token symbols must remain the same" using (
                inputSale.tokenToSellSymbol == outputSale.tokenToSellSymbol &&
                inputSale.tokenToAcceptSymbol == outputSale.tokenToAcceptSymbol
            )
            "Token addresses must remain the same" using (
                inputSale.tokenToSellAddress == outputSale.tokenToSellAddress &&
                inputSale.tokenToAcceptAddress == outputSale.tokenToAcceptAddress
            )
            "Total tokens for sale must remain the same" using (inputSale.totalTokensForSale == outputSale.totalTokensForSale)
            "Price per token must remain the same" using (inputSale.pricePerToken == outputSale.pricePerToken)
            "Funding goal must remain the same" using (inputSale.fundingGoal == outputSale.fundingGoal)
            "Start date must remain the same" using (inputSale.startDate == outputSale.startDate)
            "End date must remain the same" using (inputSale.endDate == outputSale.endDate)
            
            "Issuer must be a required signer" using (command.signers.contains(outputSale.issuer.owningKey))
        }
    }

    private fun verifyUpdateInvestment(tx: LedgerTransaction, command: CommandWithParties<Commands.UpdateInvestment>) {
        requireThat {
            "Investment update must have exactly one input and one output" using (tx.inputs.size == 1 && tx.outputs.size == 1)
            
            val inputSale = tx.inputsOfType<LaunchpadState>().single()
            val outputSale = tx.outputsOfType<LaunchpadState>().single()
            
            "Sale must be in ACTIVE status" using (inputSale.status == LaunchpadState.SaleStatus.ACTIVE)
            "Sale ID must remain the same" using (inputSale.saleId == outputSale.saleId)
            "Bank ID must remain the same" using (inputSale.bankId == outputSale.bankId)
            "Issuer must remain the same" using (inputSale.issuer == outputSale.issuer)
            
            "Issuer must be a required signer" using (command.signers.contains(outputSale.issuer.owningKey))
        }
    }

    private fun verifyCancelInvestment(tx: LedgerTransaction, command: CommandWithParties<Commands.CancelInvestment>) {
        requireThat {
            "Investment cancellation must have exactly one input and one output" using (tx.inputs.size == 1 && tx.outputs.size == 1)
            
            val inputSale = tx.inputsOfType<LaunchpadState>().single()
            val outputSale = tx.outputsOfType<LaunchpadState>().single()
            
            "Sale must be in ACTIVE status" using (inputSale.status == LaunchpadState.SaleStatus.ACTIVE)
            "Investment cancellation must decrease amount raised" using (outputSale.amountRaised < inputSale.amountRaised)
            "Investment cancellation must decrease tokens sold" using (outputSale.tokensSold < inputSale.tokensSold)
            
            "Issuer must be a required signer" using (command.signers.contains(outputSale.issuer.owningKey))
        }
    }

    private fun verifyFinalizeSale(tx: LedgerTransaction, command: CommandWithParties<Commands.FinalizeSale>) {
        requireThat {
            "Sale finalization must have exactly one input and one output" using (tx.inputs.size == 1 && tx.outputs.size == 1)
            
            val inputSale = tx.inputsOfType<LaunchpadState>().single()
            val outputSale = tx.outputsOfType<LaunchpadState>().single()
            
            "Sale must have ended" using (inputSale.hasEnded())
            "Sale must be in ACTIVE status to finalize" using (inputSale.status == LaunchpadState.SaleStatus.ACTIVE)
            "Sale must transition to SUCCESSFUL or FAILED status" using (
                outputSale.status == LaunchpadState.SaleStatus.SUCCESSFUL ||
                outputSale.status == LaunchpadState.SaleStatus.FAILED
            )
            
            "Issuer must be a required signer" using (command.signers.contains(outputSale.issuer.owningKey))
        }
    }

    private fun verifyDistributeTokens(tx: LedgerTransaction, command: CommandWithParties<Commands.DistributeTokens>) {
        requireThat {
            "Token distribution must have exactly one input and one output" using (tx.inputs.size == 1 && tx.outputs.size == 1)
            
            val inputDistribution = tx.inputsOfType<TokenDistributionState>().single()
            val outputDistribution = tx.outputsOfType<TokenDistributionState>().single()
            
            "Distribution must be in PENDING status" using (inputDistribution.status == TokenDistributionState.DistributionStatus.PENDING)
            "Distribution must be able to proceed" using (inputDistribution.canDistribute())
            "Distribution status must change to IN_PROGRESS or COMPLETED" using (
                outputDistribution.status == TokenDistributionState.DistributionStatus.IN_PROGRESS ||
                outputDistribution.status == TokenDistributionState.DistributionStatus.COMPLETED
            )
            
            "Issuer must be a required signer" using (command.signers.contains(outputDistribution.issuer.owningKey))
        }
    }

    private fun verifyProcessRefund(tx: LedgerTransaction, command: CommandWithParties<Commands.ProcessRefund>) {
        requireThat {
            "Refund processing must have exactly one input and one output" using (tx.inputs.size == 1 && tx.outputs.size == 1)
            
            val inputRefund = tx.inputsOfType<RefundState>().single()
            val outputRefund = tx.outputsOfType<RefundState>().single()
            
            "Refund must be in PENDING status" using (inputRefund.status == RefundState.RefundStatus.PENDING)
            "Refund must be able to be processed" using (inputRefund.canProcessRefund())
            "Refund status must change to PROCESSING or COMPLETED" using (
                outputRefund.status == RefundState.RefundStatus.PROCESSING ||
                outputRefund.status == RefundState.RefundStatus.COMPLETED
            )
            
            "Issuer must be a required signer" using (command.signers.contains(outputRefund.participants.first().owningKey))
        }
    }

    private fun verifyVerifyKYC(tx: LedgerTransaction, command: CommandWithParties<Commands.VerifyKYC>) {
        requireThat {
            "KYC verification must have exactly one input and one output" using (tx.inputs.size == 1 && tx.outputs.size == 1)
            
            val inputCompliance = tx.inputsOfType<ComplianceState>().single()
            val outputCompliance = tx.outputsOfType<ComplianceState>().single()
            
            "Compliance must be in PENDING or IN_PROGRESS status" using (
                inputCompliance.verificationStatus == ComplianceState.VerificationStatus.PENDING ||
                inputCompliance.verificationStatus == ComplianceState.VerificationStatus.IN_PROGRESS
            )
            "Verification status must change to APPROVED or REJECTED" using (
                outputCompliance.verificationStatus == ComplianceState.VerificationStatus.APPROVED ||
                outputCompliance.verificationStatus == ComplianceState.VerificationStatus.REJECTED
            )
            
            "Verifier must be a required signer" using (command.signers.contains(outputCompliance.participants.first().owningKey))
        }
    }

    private fun verifyApproveWhitelist(tx: LedgerTransaction, command: CommandWithParties<Commands.ApproveWhitelist>) {
        requireThat {
            "Whitelist approval must have exactly one input and one output" using (tx.inputs.size == 1 && tx.outputs.size == 1)
            
            val inputInvestor = tx.inputsOfType<InvestorState>().single()
            val outputInvestor = tx.outputsOfType<InvestorState>().single()
            
            "Investor whitelist status must be in PENDING" using (inputInvestor.whitelistStatus == InvestorState.WhitelistStatus.PENDING)
            "Whitelist status must change to APPROVED or REJECTED" using (
                outputInvestor.whitelistStatus == InvestorState.WhitelistStatus.APPROVED ||
                outputInvestor.whitelistStatus == InvestorState.WhitelistStatus.REJECTED
            )
            
            "Issuer must be a required signer" using (command.signers.contains(outputInvestor.participants.first().owningKey))
        }
    }

    private fun verifyVerifyAccreditedInvestor(tx: LedgerTransaction, command: CommandWithParties<Commands.VerifyAccreditedInvestor>) {
        requireThat {
            "Accredited investor verification must have exactly one input and one output" using (tx.inputs.size == 1 && tx.outputs.size == 1)
            
            val inputInvestor = tx.inputsOfType<InvestorState>().single()
            val outputInvestor = tx.outputsOfType<InvestorState>().single()
            
            "Investor must have required documents" using (inputInvestor.complianceDocuments.isNotEmpty())
            "Accredited investor status must be updated" using (inputInvestor.accreditedInvestorStatus != outputInvestor.accreditedInvestorStatus)
            
            "Verifier must be a required signer" using (command.signers.contains(outputInvestor.participants.first().owningKey))
        }
    }

    private fun verifyUpdateCompliance(tx: LedgerTransaction, command: CommandWithParties<Commands.UpdateCompliance>) {
        requireThat {
            "Compliance update must have exactly one input and one output" using (tx.inputs.size == 1 && tx.outputs.size == 1)
            
            val inputCompliance = tx.inputsOfType<ComplianceState>().single()
            val outputCompliance = tx.outputsOfType<ComplianceState>().single()
            
            "Compliance ID must remain the same" using (inputCompliance.complianceId == outputCompliance.complianceId)
            "Sale ID must remain the same" using (inputCompliance.saleId == outputCompliance.saleId)
            "Investor must remain the same" using (inputCompliance.investor == outputCompliance.investor)
            "Compliance update time must be after creation time" using (outputCompliance.updatedAt > outputCompliance.createdAt)
            
            "Verifier must be a required signer" using (command.signers.contains(outputCompliance.participants.first().owningKey))
        }
    }

    private fun verifyUpdateMetrics(tx: LedgerTransaction, command: CommandWithParties<Commands.UpdateMetrics>) {
        requireThat {
            "Metrics update must have exactly one input and one output" using (tx.inputs.size == 1 && tx.outputs.size == 1)
            
            val inputMetrics = tx.inputsOfType<SaleMetricsState>().single()
            val outputMetrics = tx.outputsOfType<SaleMetricsState>().single()
            
            "Metrics ID must remain the same" using (inputMetrics.metricsId == outputMetrics.metricsId)
            "Sale ID must remain the same" using (inputMetrics.saleId == outputMetrics.saleId)
            "Metrics update time must be current" using (outputMetrics.lastUpdated <= Instant.now())
            
            "Issuer must be a required signer" using (command.signers.contains(outputMetrics.participants.first().owningKey))
        }
    }
} 