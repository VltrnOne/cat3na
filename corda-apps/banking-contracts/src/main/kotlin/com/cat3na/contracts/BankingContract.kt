package com.cat3na.contracts

import net.corda.core.contracts.*
import net.corda.core.transactions.LedgerTransaction
import net.corda.core.identity.AbstractParty
import net.corda.core.identity.Party
import java.time.Instant
import java.time.Duration
import java.util.*

/**
 * Cat3na Banking Contract - Core States and Flows
 * 
 * This contract defines the foundational states for the enterprise banking platform:
 * - BankState: Represents a bank on the ledger
 * - WalletState: Represents a wallet within a bank
 * - TokenState: Represents a token issued by a bank
 * 
 * These states form the core primitives for the Web3 banking engine.
 */
@BelongsToContract(BankingContract::class)
data class BankState(
    val bankId: String,
    val bankName: String,
    val owner: AbstractParty,
    val status: BankStatus,
    val iso20022Compliant: Boolean,
    val createdAt: Instant,
    val updatedAt: Instant,
    override val participants: List<AbstractParty>
) : ContractState {
    enum class BankStatus {
        PENDING, ACTIVE, INACTIVE, SUSPENDED
    }
}

@BelongsToContract(BankingContract::class)
data class WalletState(
    val walletId: String,
    val bankId: String,
    val walletAddress: String,
    val owner: AbstractParty,
    val walletType: WalletType,
    val status: WalletStatus,
    val createdAt: Instant,
    val updatedAt: Instant,
    override val participants: List<AbstractParty>
) : ContractState {
    enum class WalletType {
        CUSTODIAL, NON_CUSTODIAL, INSTITUTIONAL
    }
    
    enum class WalletStatus {
        ACTIVE, INACTIVE, FROZEN, CLOSED
    }
}

@BelongsToContract(BankingContract::class)
data class TokenState(
    val tokenId: String,
    val bankId: String,
    val name: String,
    val symbol: String,
    val totalSupply: Long,
    val decimals: Int,
    val contractAddress: String,
    val tokenType: TokenType = TokenType.UTILITY, // Enhanced: Default to UTILITY
    val assetReference: String? = null, // New: Link to off-chain asset documentation
    val complianceRules: TokenComplianceRules = TokenComplianceRules(), // New: Object to hold compliance rules
    val issuer: AbstractParty,
    val createdAt: Instant,
    val updatedAt: Instant,
    override val participants: List<AbstractParty>
) : ContractState {
    enum class TokenType {
        UTILITY, SECURITY, ASSET_BACKED, STABLECOIN
    }
    
    // Enhanced compliance rules data class
    data class TokenComplianceRules(
        val isWhitelistRequired: Boolean = false, // Rule: Only whitelisted addresses can hold this token
        val isVestingScheduleActive: Boolean = false, // Rule: Tokens are subject to a vesting schedule
        val transferLockupEndDate: Instant? = null, // Rule: Tokens cannot be transferred before this date
        val maxTransferAmount: Long? = null, // Rule: Maximum amount that can be transferred in a single transaction
        val minHoldingPeriod: Duration? = null, // Rule: Minimum time tokens must be held before transfer
        val geographicRestrictions: List<String> = emptyList(), // Rule: Geographic restrictions for token holders
        val kycRequired: Boolean = false, // Rule: KYC verification required for token holders
        val accreditedInvestorOnly: Boolean = false // Rule: Only accredited investors can hold this token
    )
    
    // Legacy compliance rules for backward compatibility
    val legacyComplianceRules: List<ComplianceRule> = emptyList()
    
    data class ComplianceRule(
        val ruleId: String,
        val ruleType: RuleType,
        val parameters: Map<String, Any>,
        val isActive: Boolean
    ) {
        enum class RuleType {
            TRANSFER_RESTRICTION, VESTING_SCHEDULE, WHITELIST, BLACKLIST,
            MAX_TRANSFER_AMOUNT, MIN_HOLDING_PERIOD, GEOGRAPHIC_RESTRICTION
        }
    }
}

class BankingContract : Contract {
    companion object {
        const val ID = "com.cat3na.contracts.BankingContract"
    }

    interface Commands : CommandData {
        // Bank Commands
        class CreateBank : Commands
        class UpdateBank : Commands
        class ActivateBank : Commands
        class DeactivateBank : Commands
        
        // Wallet Commands
        class CreateWallet : Commands
        class UpdateWallet : Commands
        class FreezeWallet : Commands
        class CloseWallet : Commands
        
        // Token Commands
        class IssueToken : Commands
        class UpdateToken : Commands
        class BurnToken : Commands
        class TransferToken : Commands
        class UpdateCompliance : Commands // New: Update compliance rules
    }

    override fun verify(tx: LedgerTransaction) {
        val commands = tx.commands.requireNoDuplicates()
        
        commands.forEach { command ->
            when (command.value) {
                is Commands.CreateBank -> verifyCreateBank(tx, command)
                is Commands.UpdateBank -> verifyUpdateBank(tx, command)
                is Commands.ActivateBank -> verifyActivateBank(tx, command)
                is Commands.DeactivateBank -> verifyDeactivateBank(tx, command)
                is Commands.CreateWallet -> verifyCreateWallet(tx, command)
                is Commands.UpdateWallet -> verifyUpdateWallet(tx, command)
                is Commands.FreezeWallet -> verifyFreezeWallet(tx, command)
                is Commands.CloseWallet -> verifyCloseWallet(tx, command)
                is Commands.IssueToken -> verifyIssueToken(tx, command)
                is Commands.UpdateToken -> verifyUpdateToken(tx, command)
                is Commands.BurnToken -> verifyBurnToken(tx, command)
                is Commands.TransferToken -> verifyTransferToken(tx, command)
                is Commands.UpdateCompliance -> verifyUpdateCompliance(tx, command) // New: Verify compliance updates
                else -> throw IllegalArgumentException("Unknown command: ${command.value}")
            }
        }
    }

    private fun verifyCreateBank(tx: LedgerTransaction, command: CommandWithParties<Commands.CreateBank>) {
        requireThat {
            "Bank creation must have exactly one output" using (tx.outputs.size == 1)
            "Bank creation must have no inputs" using (tx.inputs.isEmpty())
            
            val bankState = tx.outputsOfType<BankState>().single()
            "Bank ID must be unique and non-empty" using (bankState.bankId.isNotEmpty())
            "Bank name must be non-empty" using (bankState.bankName.isNotEmpty())
            "Bank owner must be a valid party" using (bankState.owner is Party)
            "Bank must be created in PENDING status" using (bankState.status == BankState.BankStatus.PENDING)
            "Bank creation time must be valid" using (bankState.createdAt <= Instant.now())
            "Bank update time must equal creation time" using (bankState.updatedAt == bankState.createdAt)
            
            "Bank owner must be a required signer" using (command.signers.contains(bankState.owner.owningKey))
        }
    }

    private fun verifyUpdateBank(tx: LedgerTransaction, command: CommandWithParties<Commands.UpdateBank>) {
        requireThat {
            "Bank update must have exactly one input and one output" using (tx.inputs.size == 1 && tx.outputs.size == 1)
            
            val inputBank = tx.inputsOfType<BankState>().single()
            val outputBank = tx.outputsOfType<BankState>().single()
            
            "Bank ID must remain the same" using (inputBank.bankId == outputBank.bankId)
            "Bank owner must remain the same" using (inputBank.owner == outputBank.owner)
            "Bank update time must be after creation time" using (outputBank.updatedAt > outputBank.createdAt)
            "Bank update time must be current" using (outputBank.updatedAt <= Instant.now())
            
            "Bank owner must be a required signer" using (command.signers.contains(outputBank.owner.owningKey))
        }
    }

    private fun verifyActivateBank(tx: LedgerTransaction, command: CommandWithParties<Commands.ActivateBank>) {
        requireThat {
            "Bank activation must have exactly one input and one output" using (tx.inputs.size == 1 && tx.outputs.size == 1)
            
            val inputBank = tx.inputsOfType<BankState>().single()
            val outputBank = tx.outputsOfType<BankState>().single()
            
            "Bank must be in PENDING status to activate" using (inputBank.status == BankState.BankStatus.PENDING)
            "Bank must transition to ACTIVE status" using (outputBank.status == BankState.BankStatus.ACTIVE)
            "Bank owner must be a required signer" using (command.signers.contains(outputBank.owner.owningKey))
        }
    }

    private fun verifyDeactivateBank(tx: LedgerTransaction, command: CommandWithParties<Commands.DeactivateBank>) {
        requireThat {
            "Bank deactivation must have exactly one input and one output" using (tx.inputs.size == 1 && tx.outputs.size == 1)
            
            val inputBank = tx.inputsOfType<BankState>().single()
            val outputBank = tx.outputsOfType<BankState>().single()
            
            "Bank must be in ACTIVE status to deactivate" using (inputBank.status == BankState.BankStatus.ACTIVE)
            "Bank must transition to INACTIVE status" using (outputBank.status == BankState.BankStatus.INACTIVE)
            "Bank owner must be a required signer" using (command.signers.contains(outputBank.owner.owningKey))
        }
    }

    private fun verifyCreateWallet(tx: LedgerTransaction, command: CommandWithParties<Commands.CreateWallet>) {
        requireThat {
            "Wallet creation must have exactly one output" using (tx.outputs.size == 1)
            "Wallet creation must have no inputs" using (tx.inputs.isEmpty())
            
            val walletState = tx.outputsOfType<WalletState>().single()
            "Wallet ID must be unique and non-empty" using (walletState.walletId.isNotEmpty())
            "Bank ID must be non-empty" using (walletState.bankId.isNotEmpty())
            "Wallet address must be non-empty" using (walletState.walletAddress.isNotEmpty())
            "Wallet owner must be a valid party" using (walletState.owner is Party)
            "Wallet must be created in ACTIVE status" using (walletState.status == WalletState.WalletStatus.ACTIVE)
            "Wallet creation time must be valid" using (walletState.createdAt <= Instant.now())
            "Wallet update time must equal creation time" using (walletState.updatedAt == walletState.createdAt)
            
            "Wallet owner must be a required signer" using (command.signers.contains(walletState.owner.owningKey))
        }
    }

    private fun verifyUpdateWallet(tx: LedgerTransaction, command: CommandWithParties<Commands.UpdateWallet>) {
        requireThat {
            "Wallet update must have exactly one input and one output" using (tx.inputs.size == 1 && tx.outputs.size == 1)
            
            val inputWallet = tx.inputsOfType<WalletState>().single()
            val outputWallet = tx.outputsOfType<WalletState>().single()
            
            "Wallet ID must remain the same" using (inputWallet.walletId == outputWallet.walletId)
            "Bank ID must remain the same" using (inputWallet.bankId == outputWallet.bankId)
            "Wallet owner must remain the same" using (inputWallet.owner == outputWallet.owner)
            "Wallet update time must be after creation time" using (outputWallet.updatedAt > outputWallet.createdAt)
            "Wallet update time must be current" using (outputWallet.updatedAt <= Instant.now())
            
            "Wallet owner must be a required signer" using (command.signers.contains(outputWallet.owner.owningKey))
        }
    }

    private fun verifyFreezeWallet(tx: LedgerTransaction, command: CommandWithParties<Commands.FreezeWallet>) {
        requireThat {
            "Wallet freeze must have exactly one input and one output" using (tx.inputs.size == 1 && tx.outputs.size == 1)
            
            val inputWallet = tx.inputsOfType<WalletState>().single()
            val outputWallet = tx.outputsOfType<WalletState>().single()
            
            "Wallet must be in ACTIVE status to freeze" using (inputWallet.status == WalletState.WalletStatus.ACTIVE)
            "Wallet must transition to FROZEN status" using (outputWallet.status == WalletState.WalletStatus.FROZEN)
            "Wallet owner must be a required signer" using (command.signers.contains(outputWallet.owner.owningKey))
        }
    }

    private fun verifyCloseWallet(tx: LedgerTransaction, command: CommandWithParties<Commands.CloseWallet>) {
        requireThat {
            "Wallet closure must have exactly one input and one output" using (tx.inputs.size == 1 && tx.outputs.size == 1)
            
            val inputWallet = tx.inputsOfType<WalletState>().single()
            val outputWallet = tx.outputsOfType<WalletState>().single()
            
            "Wallet must be in ACTIVE or FROZEN status to close" using (
                inputWallet.status == WalletState.WalletStatus.ACTIVE || 
                inputWallet.status == WalletState.WalletStatus.FROZEN
            )
            "Wallet must transition to CLOSED status" using (outputWallet.status == WalletState.WalletStatus.CLOSED)
            "Wallet owner must be a required signer" using (command.signers.contains(outputWallet.owner.owningKey))
        }
    }

    private fun verifyIssueToken(tx: LedgerTransaction, command: CommandWithParties<Commands.IssueToken>) {
        requireThat {
            "Token issuance must have exactly one output" using (tx.outputs.size == 1)
            "Token issuance must have no inputs" using (tx.inputs.isEmpty())
            
            val tokenState = tx.outputsOfType<TokenState>().single()
            "Token ID must be unique and non-empty" using (tokenState.tokenId.isNotEmpty())
            "Bank ID must be non-empty" using (tokenState.bankId.isNotEmpty())
            "Token name must be non-empty" using (tokenState.name.isNotEmpty())
            "Token symbol must be non-empty" using (tokenState.symbol.isNotEmpty())
            "Total supply must be positive" using (tokenState.totalSupply > 0)
            "Decimals must be between 0 and 18" using (tokenState.decimals in 0..18)
            "Contract address must be non-empty" using (tokenState.contractAddress.isNotEmpty())
            "Token issuer must be a valid party" using (tokenState.issuer is Party)
            "Token creation time must be valid" using (tokenState.createdAt <= Instant.now())
            "Token update time must equal creation time" using (tokenState.updatedAt == tokenState.createdAt)
            
            "Token issuer must be a required signer" using (command.signers.contains(tokenState.issuer.owningKey))
        }
    }

    private fun verifyUpdateToken(tx: LedgerTransaction, command: CommandWithParties<Commands.UpdateToken>) {
        requireThat {
            "Token update must have exactly one input and one output" using (tx.inputs.size == 1 && tx.outputs.size == 1)
            
            val inputToken = tx.inputsOfType<TokenState>().single()
            val outputToken = tx.outputsOfType<TokenState>().single()
            
            "Token ID must remain the same" using (inputToken.tokenId == outputToken.tokenId)
            "Bank ID must remain the same" using (inputToken.bankId == outputToken.bankId)
            "Token issuer must remain the same" using (inputToken.issuer == outputToken.issuer)
            "Token update time must be after creation time" using (outputToken.updatedAt > outputToken.createdAt)
            "Token update time must be current" using (outputToken.updatedAt <= Instant.now())
            
            "Token issuer must be a required signer" using (command.signers.contains(outputToken.issuer.owningKey))
        }
    }

    private fun verifyBurnToken(tx: LedgerTransaction, command: CommandWithParties<Commands.BurnToken>) {
        requireThat {
            "Token burn must have exactly one input and one output" using (tx.inputs.size == 1 && tx.outputs.size == 1)
            
            val inputToken = tx.inputsOfType<TokenState>().single()
            val outputToken = tx.outputsOfType<TokenState>().single()
            
            "Token ID must remain the same" using (inputToken.tokenId == outputToken.tokenId)
            "Token issuer must remain the same" using (inputToken.issuer == outputToken.issuer)
            "Burned tokens must reduce total supply" using (outputToken.totalSupply < inputToken.totalSupply)
            
            "Token issuer must be a required signer" using (command.signers.contains(outputToken.issuer.owningKey))
        }
    }

    private fun verifyTransferToken(tx: LedgerTransaction, command: CommandWithParties<Commands.TransferToken>) {
        requireThat {
            "Token transfer must have exactly one input and one output" using (tx.inputs.size == 1 && tx.outputs.size == 1)
            
            val inputToken = tx.inputsOfType<TokenState>().single()
            val outputToken = tx.outputsOfType<TokenState>().single()
            
            "Token ID must remain the same" using (inputToken.tokenId == outputToken.tokenId)
            "Token issuer must remain the same" using (inputToken.issuer == outputToken.issuer)
            "Total supply must remain the same" using (inputToken.totalSupply == outputToken.totalSupply)
            
            // --- NEW COMPLIANCE CHECKS ---
            val rules = inputToken.complianceRules

            // 1. Check for Transfer Lockup
            if (rules.transferLockupEndDate != null) {
                "Transfer is prohibited: Token is currently in a lockup period." using (tx.timeWindow!!.fromTime!! > rules.transferLockupEndDate)
            }

            // 2. Check for Whitelisting (conceptual - requires a separate whitelist service or state)
            if (rules.isWhitelistRequired) {
                // This is a conceptual check. In a real CorDapp, you would query a whitelist service
                // or check against another on-chain state to verify the recipient is whitelisted.
                "Transfer is prohibited: The recipient is not on the approved whitelist." using (isWhitelisted(outputToken.owner))
            }

            // 3. Check for Maximum Transfer Amount
            if (rules.maxTransferAmount != null) {
                val transferAmount = inputToken.totalSupply - outputToken.totalSupply
                "Transfer amount exceeds maximum allowed." using (transferAmount <= rules.maxTransferAmount)
            }

            // 4. Check for Minimum Holding Period
            if (rules.minHoldingPeriod != null) {
                val holdingTime = tx.timeWindow!!.fromTime!! - inputToken.createdAt
                "Minimum holding period not met." using (holdingTime >= rules.minHoldingPeriod)
            }

            // 5. Check for KYC Requirements
            if (rules.kycRequired) {
                "KYC verification required for token transfer." using (isKycVerified(outputToken.owner))
            }

            // 6. Check for Accredited Investor Requirements
            if (rules.accreditedInvestorOnly) {
                "Only accredited investors can hold this token." using (isAccreditedInvestor(outputToken.owner))
            }
            
            "Token issuer must be a required signer" using (command.signers.contains(outputToken.issuer.owningKey))
        }
    }

    // New verification method for compliance updates
    private fun verifyUpdateCompliance(tx: LedgerTransaction, command: CommandWithParties<Commands.UpdateCompliance>) {
        requireThat {
            "Compliance update must have exactly one input and one output" using (tx.inputs.size == 1 && tx.outputs.size == 1)
            
            val inputToken = tx.inputsOfType<TokenState>().single()
            val outputToken = tx.outputsOfType<TokenState>().single()
            
            "Token ID must remain the same" using (inputToken.tokenId == outputToken.tokenId)
            "Token issuer must remain the same" using (inputToken.issuer == outputToken.issuer)
            "Only compliance rules should change" using (
                inputToken.tokenId == outputToken.tokenId &&
                inputToken.bankId == outputToken.bankId &&
                inputToken.name == outputToken.name &&
                inputToken.symbol == outputToken.symbol &&
                inputToken.totalSupply == outputToken.totalSupply &&
                inputToken.decimals == outputToken.decimals &&
                inputToken.contractAddress == outputToken.contractAddress &&
                inputToken.tokenType == outputToken.tokenType &&
                inputToken.assetReference == outputToken.assetReference &&
                inputToken.issuer == outputToken.issuer &&
                inputToken.createdAt == outputToken.createdAt
            )
            "Token update time must be current" using (outputToken.updatedAt <= Instant.now())
            
            "Token issuer must be a required signer" using (command.signers.contains(outputToken.issuer.owningKey))
        }
    }

    // Conceptual functions for compliance checks
    private fun isWhitelisted(party: AbstractParty): Boolean {
        // In a real implementation, this would involve a more complex check.
        // For now, we'll assume it returns true.
        return true
    }

    private fun isKycVerified(party: AbstractParty): Boolean {
        // In a real implementation, this would check KYC status.
        // For now, we'll assume it returns true.
        return true
    }

    private fun isAccreditedInvestor(party: AbstractParty): Boolean {
        // In a real implementation, this would check accredited investor status.
        // For now, we'll assume it returns true.
        return true
    }
} 