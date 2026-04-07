package com.cat3na.workflows

import com.cat3na.contracts.*
import net.corda.core.contracts.*
import net.corda.core.flows.*
import net.corda.core.identity.Party
import net.corda.core.transactions.SignedTransaction
import net.corda.core.transactions.TransactionBuilder
import net.corda.core.utilities.ProgressTracker
import java.time.Instant
import java.util.*
import java.time.Duration

/**
 * Cat3na Banking Flows - Core Business Logic
 * 
 * This file contains the flows for the enterprise banking platform:
 * - Bank management flows (create, activate, deactivate)
 * - Wallet management flows (create, freeze, close)
 * - Token management flows (issue, burn, transfer)
 * 
 * These flows implement the business logic for the Web3 banking engine.
 */

// ============================================================================
// BANK MANAGEMENT FLOWS
// ============================================================================

@InitiatingFlow
@StartableByRPC
class CreateBankFlow(
    private val bankId: String,
    private val bankName: String,
    private val iso20022Compliant: Boolean = true
) : FlowLogic<SignedTransaction>() {

    override val progressTracker = ProgressTracker()

    @Suspendable
    override fun call(): SignedTransaction {
        val notary = serviceHub.networkMapCache.notaryIdentities.first()
        val owner = ourIdentity

        // Create the bank state
        val bankState = BankState(
            bankId = bankId,
            bankName = bankName,
            owner = owner,
            status = BankState.BankStatus.PENDING,
            iso20022Compliant = iso20022Compliant,
            createdAt = Instant.now(),
            updatedAt = Instant.now(),
            participants = listOf(owner)
        )

        // Build the transaction
        val command = Command(BankingContract.Commands.CreateBank(), owner.owningKey)
        val txBuilder = TransactionBuilder(notary)
            .addOutputState(bankState, BankingContract.ID)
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
class ActivateBankFlow(
    private val bankId: String
) : FlowLogic<SignedTransaction>() {

    override val progressTracker = ProgressTracker()

    @Suspendable
    override fun call(): SignedTransaction {
        val notary = serviceHub.networkMapCache.notaryIdentities.first()
        val owner = ourIdentity

        // Query for the existing bank state
        val bankStateRef = serviceHub.vaultService.queryBy<BankState>()
            .states.find { it.state.data.bankId == bankId && it.state.data.owner == owner }
            ?: throw IllegalArgumentException("Bank not found or not owned by this party")

        val currentBankState = bankStateRef.state.data

        // Verify the bank is in PENDING status
        if (currentBankState.status != BankState.BankStatus.PENDING) {
            throw IllegalStateException("Bank must be in PENDING status to activate")
        }

        // Create the updated bank state
        val updatedBankState = currentBankState.copy(
            status = BankState.BankStatus.ACTIVE,
            updatedAt = Instant.now()
        )

        // Build the transaction
        val command = Command(BankingContract.Commands.ActivateBank(), owner.owningKey)
        val txBuilder = TransactionBuilder(notary)
            .addInputState(bankStateRef)
            .addOutputState(updatedBankState, BankingContract.ID)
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
class DeactivateBankFlow(
    private val bankId: String
) : FlowLogic<SignedTransaction>() {

    override val progressTracker = ProgressTracker()

    @Suspendable
    override fun call(): SignedTransaction {
        val notary = serviceHub.networkMapCache.notaryIdentities.first()
        val owner = ourIdentity

        // Query for the existing bank state
        val bankStateRef = serviceHub.vaultService.queryBy<BankState>()
            .states.find { it.state.data.bankId == bankId && it.state.data.owner == owner }
            ?: throw IllegalArgumentException("Bank not found or not owned by this party")

        val currentBankState = bankStateRef.state.data

        // Verify the bank is in ACTIVE status
        if (currentBankState.status != BankState.BankStatus.ACTIVE) {
            throw IllegalStateException("Bank must be in ACTIVE status to deactivate")
        }

        // Create the updated bank state
        val updatedBankState = currentBankState.copy(
            status = BankState.BankStatus.INACTIVE,
            updatedAt = Instant.now()
        )

        // Build the transaction
        val command = Command(BankingContract.Commands.DeactivateBank(), owner.owningKey)
        val txBuilder = TransactionBuilder(notary)
            .addInputState(bankStateRef)
            .addOutputState(updatedBankState, BankingContract.ID)
            .addCommand(command)

        // Verify and sign the transaction
        txBuilder.verify(serviceHub)
        val signedTx = serviceHub.signInitialTransaction(txBuilder)

        // Return the signed transaction
        return subFlow(FinalityFlow(signedTx))
    }
}

// ============================================================================
// WALLET MANAGEMENT FLOWS
// ============================================================================

@InitiatingFlow
@StartableByRPC
class CreateWalletFlow(
    private val walletId: String,
    private val bankId: String,
    private val walletAddress: String,
    private val walletType: WalletState.WalletType = WalletState.WalletType.CUSTODIAL
) : FlowLogic<SignedTransaction>() {

    override val progressTracker = ProgressTracker()

    @Suspendable
    override fun call(): SignedTransaction {
        val notary = serviceHub.networkMapCache.notaryIdentities.first()
        val owner = ourIdentity

        // Verify the bank exists and is active
        val bankStateRef = serviceHub.vaultService.queryBy<BankState>()
            .states.find { it.state.data.bankId == bankId && it.state.data.status == BankState.BankStatus.ACTIVE }
            ?: throw IllegalArgumentException("Active bank not found")

        // Create the wallet state
        val walletState = WalletState(
            walletId = walletId,
            bankId = bankId,
            walletAddress = walletAddress,
            owner = owner,
            walletType = walletType,
            status = WalletState.WalletStatus.ACTIVE,
            createdAt = Instant.now(),
            updatedAt = Instant.now(),
            participants = listOf(owner)
        )

        // Build the transaction
        val command = Command(BankingContract.Commands.CreateWallet(), owner.owningKey)
        val txBuilder = TransactionBuilder(notary)
            .addOutputState(walletState, BankingContract.ID)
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
class FreezeWalletFlow(
    private val walletId: String
) : FlowLogic<SignedTransaction>() {

    override val progressTracker = ProgressTracker()

    @Suspendable
    override fun call(): SignedTransaction {
        val notary = serviceHub.networkMapCache.notaryIdentities.first()
        val owner = ourIdentity

        // Query for the existing wallet state
        val walletStateRef = serviceHub.vaultService.queryBy<WalletState>()
            .states.find { it.state.data.walletId == walletId && it.state.data.owner == owner }
            ?: throw IllegalArgumentException("Wallet not found or not owned by this party")

        val currentWalletState = walletStateRef.state.data

        // Verify the wallet is in ACTIVE status
        if (currentWalletState.status != WalletState.WalletStatus.ACTIVE) {
            throw IllegalStateException("Wallet must be in ACTIVE status to freeze")
        }

        // Create the updated wallet state
        val updatedWalletState = currentWalletState.copy(
            status = WalletState.WalletStatus.FROZEN,
            updatedAt = Instant.now()
        )

        // Build the transaction
        val command = Command(BankingContract.Commands.FreezeWallet(), owner.owningKey)
        val txBuilder = TransactionBuilder(notary)
            .addInputState(walletStateRef)
            .addOutputState(updatedWalletState, BankingContract.ID)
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
class CloseWalletFlow(
    private val walletId: String
) : FlowLogic<SignedTransaction>() {

    override val progressTracker = ProgressTracker()

    @Suspendable
    override fun call(): SignedTransaction {
        val notary = serviceHub.networkMapCache.notaryIdentities.first()
        val owner = ourIdentity

        // Query for the existing wallet state
        val walletStateRef = serviceHub.vaultService.queryBy<WalletState>()
            .states.find { it.state.data.walletId == walletId && it.state.data.owner == owner }
            ?: throw IllegalArgumentException("Wallet not found or not owned by this party")

        val currentWalletState = walletStateRef.state.data

        // Verify the wallet is in ACTIVE or FROZEN status
        if (currentWalletState.status != WalletState.WalletStatus.ACTIVE && 
            currentWalletState.status != WalletState.WalletStatus.FROZEN) {
            throw IllegalStateException("Wallet must be in ACTIVE or FROZEN status to close")
        }

        // Create the updated wallet state
        val updatedWalletState = currentWalletState.copy(
            status = WalletState.WalletStatus.CLOSED,
            updatedAt = Instant.now()
        )

        // Build the transaction
        val command = Command(BankingContract.Commands.CloseWallet(), owner.owningKey)
        val txBuilder = TransactionBuilder(notary)
            .addInputState(walletStateRef)
            .addOutputState(updatedWalletState, BankingContract.ID)
            .addCommand(command)

        // Verify and sign the transaction
        txBuilder.verify(serviceHub)
        val signedTx = serviceHub.signInitialTransaction(txBuilder)

        // Return the signed transaction
        return subFlow(FinalityFlow(signedTx))
    }
}

// ============================================================================
// TOKEN MANAGEMENT FLOWS
// ============================================================================

@InitiatingFlow
@StartableByRPC
class IssueTokenFlow(
    private val tokenId: String,
    private val bankId: String,
    private val name: String,
    private val symbol: String,
    private val totalSupply: Long,
    private val decimals: Int = 18,
    private val contractAddress: String,
    private val tokenType: TokenState.TokenType = TokenState.TokenType.UTILITY,
    private val assetReference: String? = null, // New: Asset reference for security tokens
    private val complianceRules: TokenState.TokenComplianceRules = TokenState.TokenComplianceRules() // New: Enhanced compliance rules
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

        // Create the token state with enhanced features
        val tokenState = TokenState(
            tokenId = tokenId,
            bankId = bankId,
            name = name,
            symbol = symbol,
            totalSupply = totalSupply,
            decimals = decimals,
            contractAddress = contractAddress,
            tokenType = tokenType,
            assetReference = assetReference,
            complianceRules = complianceRules,
            issuer = issuer,
            createdAt = Instant.now(),
            updatedAt = Instant.now(),
            participants = listOf(issuer)
        )

        // Build the transaction
        val command = Command(BankingContract.Commands.IssueToken(), issuer.owningKey)
        val txBuilder = TransactionBuilder(notary)
            .addOutputState(tokenState, BankingContract.ID)
            .addCommand(command)

        // Verify and sign the transaction
        txBuilder.verify(serviceHub)
        val signedTx = serviceHub.signInitialTransaction(txBuilder)

        // Return the signed transaction
        return subFlow(FinalityFlow(signedTx))
    }
}

// New flow for updating compliance rules
@InitiatingFlow
@StartableByRPC
class UpdateComplianceRulesFlow(
    private val tokenId: String,
    private val newComplianceRules: TokenState.TokenComplianceRules
) : FlowLogic<SignedTransaction>() {

    override val progressTracker = ProgressTracker()

    @Suspendable
    override fun call(): SignedTransaction {
        val notary = serviceHub.networkMapCache.notaryIdentities.first()
        val issuer = ourIdentity

        // Query for the existing token state
        val tokenStateRef = serviceHub.vaultService.queryBy<TokenState>()
            .states.find { it.state.data.tokenId == tokenId && it.state.data.issuer == issuer }
            ?: throw IllegalArgumentException("Token not found or not issued by this party")

        val currentTokenState = tokenStateRef.state.data

        // Verify authority: Only the original issuer (bank) can change the rules
        if (ourIdentity != currentTokenState.issuer) {
            throw FlowException("Only the token issuer can update compliance rules.")
        }

        // Create the updated token state with new compliance rules
        val updatedTokenState = currentTokenState.copy(
            complianceRules = newComplianceRules,
            updatedAt = Instant.now()
        )

        // Build the transaction
        val command = Command(BankingContract.Commands.UpdateCompliance(), issuer.owningKey)
        val txBuilder = TransactionBuilder(notary)
            .addInputState(tokenStateRef)
            .addOutputState(updatedTokenState, BankingContract.ID)
            .addCommand(command)

        // Verify and sign the transaction
        txBuilder.verify(serviceHub)
        val signedTx = serviceHub.signInitialTransaction(txBuilder)

        // Return the signed transaction
        return subFlow(FinalityFlow(signedTx))
    }
}

// New flow for creating security tokens with specific compliance rules
@InitiatingFlow
@StartableByRPC
class IssueSecurityTokenFlow(
    private val tokenId: String,
    private val bankId: String,
    private val name: String,
    private val symbol: String,
    private val totalSupply: Long,
    private val decimals: Int = 18,
    private val contractAddress: String,
    private val assetReference: String, // Required for security tokens
    private val isWhitelistRequired: Boolean = true,
    private val isVestingScheduleActive: Boolean = false,
    private val transferLockupEndDate: Instant? = null,
    private val maxTransferAmount: Long? = null,
    private val minHoldingPeriod: Duration? = null,
    private val kycRequired: Boolean = true,
    private val accreditedInvestorOnly: Boolean = false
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

        // Create compliance rules for security token
        val complianceRules = TokenState.TokenComplianceRules(
            isWhitelistRequired = isWhitelistRequired,
            isVestingScheduleActive = isVestingScheduleActive,
            transferLockupEndDate = transferLockupEndDate,
            maxTransferAmount = maxTransferAmount,
            minHoldingPeriod = minHoldingPeriod,
            kycRequired = kycRequired,
            accreditedInvestorOnly = accreditedInvestorOnly
        )

        // Create the security token state
        val tokenState = TokenState(
            tokenId = tokenId,
            bankId = bankId,
            name = name,
            symbol = symbol,
            totalSupply = totalSupply,
            decimals = decimals,
            contractAddress = contractAddress,
            tokenType = TokenState.TokenType.SECURITY,
            assetReference = assetReference,
            complianceRules = complianceRules,
            issuer = issuer,
            createdAt = Instant.now(),
            updatedAt = Instant.now(),
            participants = listOf(issuer)
        )

        // Build the transaction
        val command = Command(BankingContract.Commands.IssueToken(), issuer.owningKey)
        val txBuilder = TransactionBuilder(notary)
            .addOutputState(tokenState, BankingContract.ID)
            .addCommand(command)

        // Verify and sign the transaction
        txBuilder.verify(serviceHub)
        val signedTx = serviceHub.signInitialTransaction(txBuilder)

        // Return the signed transaction
        return subFlow(FinalityFlow(signedTx))
    }
}

// New flow for querying tokens by compliance criteria
@InitiatingFlow
@StartableByRPC
class QuerySecurityTokensFlow : FlowLogic<List<TokenState>>() {

    @Suspendable
    override fun call(): List<TokenState> {
        return serviceHub.vaultService.queryBy<TokenState>()
            .states
            .map { it.state.data }
            .filter { it.tokenType == TokenState.TokenType.SECURITY }
    }
}

// New flow for querying tokens with specific compliance rules
@InitiatingFlow
@StartableByRPC
class QueryTokensByComplianceFlow(
    private val requireKyc: Boolean? = null,
    private val requireWhitelist: Boolean? = null,
    private val accreditedInvestorOnly: Boolean? = null
) : FlowLogic<List<TokenState>>() {

    @Suspendable
    override fun call(): List<TokenState> {
        return serviceHub.vaultService.queryBy<TokenState>()
            .states
            .map { it.state.data }
            .filter { token ->
                val rules = token.complianceRules
                (requireKyc == null || rules.kycRequired == requireKyc) &&
                (requireWhitelist == null || rules.isWhitelistRequired == requireWhitelist) &&
                (accreditedInvestorOnly == null || rules.accreditedInvestorOnly == accreditedInvestorOnly)
            }
    }
}

@InitiatingFlow
@StartableByRPC
class BurnTokenFlow(
    private val tokenId: String,
    private val burnAmount: Long
) : FlowLogic<SignedTransaction>() {

    override val progressTracker = ProgressTracker()

    @Suspendable
    override fun call(): SignedTransaction {
        val notary = serviceHub.networkMapCache.notaryIdentities.first()
        val issuer = ourIdentity

        // Query for the existing token state
        val tokenStateRef = serviceHub.vaultService.queryBy<TokenState>()
            .states.find { it.state.data.tokenId == tokenId && it.state.data.issuer == issuer }
            ?: throw IllegalArgumentException("Token not found or not issued by this party")

        val currentTokenState = tokenStateRef.state.data

        // Verify the burn amount is valid
        if (burnAmount <= 0 || burnAmount > currentTokenState.totalSupply) {
            throw IllegalArgumentException("Invalid burn amount")
        }

        // Create the updated token state
        val updatedTokenState = currentTokenState.copy(
            totalSupply = currentTokenState.totalSupply - burnAmount,
            updatedAt = Instant.now()
        )

        // Build the transaction
        val command = Command(BankingContract.Commands.BurnToken(), issuer.owningKey)
        val txBuilder = TransactionBuilder(notary)
            .addInputState(tokenStateRef)
            .addOutputState(updatedTokenState, BankingContract.ID)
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
class QueryBanksFlow : FlowLogic<List<BankState>>() {

    @Suspendable
    override fun call(): List<BankState> {
        return serviceHub.vaultService.queryBy<BankState>().states.map { it.state.data }
    }
}

@InitiatingFlow
@StartableByRPC
class QueryWalletsFlow : FlowLogic<List<WalletState>>() {

    @Suspendable
    override fun call(): List<WalletState> {
        return serviceHub.vaultService.queryBy<WalletState>().states.map { it.state.data }
    }
}

@InitiatingFlow
@StartableByRPC
class QueryTokensFlow : FlowLogic<List<TokenState>>() {

    @Suspendable
    override fun call(): List<TokenState> {
        return serviceHub.vaultService.queryBy<TokenState>().states.map { it.state.data }
    }
} 