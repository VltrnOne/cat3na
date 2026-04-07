package com.cat3na.contracts

import net.corda.core.contracts.*
import net.corda.core.identity.Party
import net.corda.core.transactions.LedgerTransaction
import net.corda.testing.core.TestIdentity
import net.corda.testing.node.MockNetwork
import net.corda.testing.node.MockNetworkParameters
import net.corda.testing.node.StartedMockNode
import net.corda.testing.node.internal.cordappWithPackages
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Duration
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Advanced Tokenization Tests
 * 
 * Tests for the enhanced tokenization features including:
 * - Security token creation with compliance rules
 * - Compliance rule enforcement
 * - Token transfer restrictions
 * - Regulatory compliance features
 */
class AdvancedTokenizationTest {

    private lateinit var network: MockNetwork
    private lateinit var bankNode: StartedMockNode
    private lateinit var investorNode: StartedMockNode
    private lateinit var bankParty: Party
    private lateinit var investorParty: Party

    @BeforeEach
    fun setup() {
        network = MockNetwork(MockNetworkParameters(cordappsForAllNodes = listOf(
            cordappWithPackages("com.cat3na.contracts")
        )))
        
        bankNode = network.createPartyNode(TestIdentity("Bank", 100))
        investorNode = network.createPartyNode(TestIdentity("Investor", 200))
        
        bankParty = bankNode.info.legalIdentities.first()
        investorParty = investorNode.info.legalIdentities.first()
        
        network.startNodes()
    }

    @AfterEach
    fun tearDown() {
        network.stopNodes()
    }

    @Test
    fun `test security token creation with compliance rules`() {
        // Create compliance rules for a security token
        val complianceRules = TokenState.TokenComplianceRules(
            isWhitelistRequired = true,
            kycRequired = true,
            accreditedInvestorOnly = true,
            transferLockupEndDate = Instant.now().plus(Duration.ofDays(365)),
            maxTransferAmount = 1000000L,
            minHoldingPeriod = Duration.ofDays(30)
        )

        // Create a security token state
        val tokenState = TokenState(
            tokenId = "REAL_ESTATE_TOKEN_001",
            bankId = "BANK_001",
            name = "Real Estate Investment Token",
            symbol = "REIT",
            totalSupply = 10000000L,
            decimals = 18,
            contractAddress = "0x1234567890abcdef",
            tokenType = TokenState.TokenType.SECURITY,
            assetReference = "https://docs.cat3na.com/assets/real-estate-001",
            complianceRules = complianceRules,
            issuer = bankParty,
            createdAt = Instant.now(),
            updatedAt = Instant.now(),
            participants = listOf(bankParty)
        )

        // Verify the token state properties
        assertEquals(TokenState.TokenType.SECURITY, tokenState.tokenType)
        assertEquals("https://docs.cat3na.com/assets/real-estate-001", tokenState.assetReference)
        assertTrue(tokenState.complianceRules.isWhitelistRequired)
        assertTrue(tokenState.complianceRules.kycRequired)
        assertTrue(tokenState.complianceRules.accreditedInvestorOnly)
        assertEquals(1000000L, tokenState.complianceRules.maxTransferAmount)
        assertEquals(Duration.ofDays(30), tokenState.complianceRules.minHoldingPeriod)
    }

    @Test
    fun `test compliance rules enforcement in contract`() {
        val contract = BankingContract()
        
        // Create a token with transfer lockup
        val lockupEndDate = Instant.now().plus(Duration.ofDays(30))
        val complianceRules = TokenState.TokenComplianceRules(
            transferLockupEndDate = lockupEndDate,
            maxTransferAmount = 100000L
        )

        val inputToken = TokenState(
            tokenId = "TEST_TOKEN",
            bankId = "BANK_001",
            name = "Test Token",
            symbol = "TEST",
            totalSupply = 1000000L,
            decimals = 18,
            contractAddress = "0x1234567890abcdef",
            tokenType = TokenState.TokenType.SECURITY,
            complianceRules = complianceRules,
            issuer = bankParty,
            createdAt = Instant.now().minus(Duration.ofDays(10)),
            updatedAt = Instant.now().minus(Duration.ofDays(10)),
            participants = listOf(bankParty)
        )

        val outputToken = inputToken.copy(
            totalSupply = 900000L, // Transfer of 100,000 tokens
            updatedAt = Instant.now()
        )

        // Test transfer before lockup period ends (should fail)
        val txBeforeLockup = createTransferTransaction(inputToken, outputToken, Instant.now())
        
        assertThrows<IllegalArgumentException> {
            contract.verify(txBeforeLockup)
        }

        // Test transfer after lockup period ends (should succeed)
        val txAfterLockup = createTransferTransaction(inputToken, outputToken, lockupEndDate.plus(Duration.ofDays(1)))
        
        // This should not throw an exception
        contract.verify(txAfterLockup)
    }

    @Test
    fun `test maximum transfer amount enforcement`() {
        val contract = BankingContract()
        
        val complianceRules = TokenState.TokenComplianceRules(
            maxTransferAmount = 50000L
        )

        val inputToken = TokenState(
            tokenId = "TEST_TOKEN",
            bankId = "BANK_001",
            name = "Test Token",
            symbol = "TEST",
            totalSupply = 100000L,
            decimals = 18,
            contractAddress = "0x1234567890abcdef",
            tokenType = TokenState.TokenType.SECURITY,
            complianceRules = complianceRules,
            issuer = bankParty,
            createdAt = Instant.now(),
            updatedAt = Instant.now(),
            participants = listOf(bankParty)
        )

        // Test transfer within limit (should succeed)
        val outputTokenWithinLimit = inputToken.copy(
            totalSupply = 60000L // Transfer of 40,000 tokens
        )
        
        val txWithinLimit = createTransferTransaction(inputToken, outputTokenWithinLimit, Instant.now())
        contract.verify(txWithinLimit)

        // Test transfer exceeding limit (should fail)
        val outputTokenExceedingLimit = inputToken.copy(
            totalSupply = 40000L // Transfer of 60,000 tokens
        )
        
        val txExceedingLimit = createTransferTransaction(inputToken, outputTokenExceedingLimit, Instant.now())
        
        assertThrows<IllegalArgumentException> {
            contract.verify(txExceedingLimit)
        }
    }

    @Test
    fun `test minimum holding period enforcement`() {
        val contract = BankingContract()
        
        val minHoldingPeriod = Duration.ofDays(30)
        val complianceRules = TokenState.TokenComplianceRules(
            minHoldingPeriod = minHoldingPeriod
        )

        val tokenCreationTime = Instant.now().minus(Duration.ofDays(10))
        val inputToken = TokenState(
            tokenId = "TEST_TOKEN",
            bankId = "BANK_001",
            name = "Test Token",
            symbol = "TEST",
            totalSupply = 100000L,
            decimals = 18,
            contractAddress = "0x1234567890abcdef",
            tokenType = TokenState.TokenType.SECURITY,
            complianceRules = complianceRules,
            issuer = bankParty,
            createdAt = tokenCreationTime,
            updatedAt = tokenCreationTime,
            participants = listOf(bankParty)
        )

        val outputToken = inputToken.copy(
            totalSupply = 90000L,
            updatedAt = Instant.now()
        )

        // Test transfer before minimum holding period (should fail)
        val txBeforeHoldingPeriod = createTransferTransaction(inputToken, outputToken, Instant.now())
        
        assertThrows<IllegalArgumentException> {
            contract.verify(txBeforeHoldingPeriod)
        }

        // Test transfer after minimum holding period (should succeed)
        val txAfterHoldingPeriod = createTransferTransaction(
            inputToken, 
            outputToken, 
            tokenCreationTime.plus(minHoldingPeriod).plus(Duration.ofDays(1))
        )
        
        contract.verify(txAfterHoldingPeriod)
    }

    @Test
    fun `test compliance rules update`() {
        val contract = BankingContract()
        
        val originalRules = TokenState.TokenComplianceRules(
            isWhitelistRequired = false,
            kycRequired = false,
            maxTransferAmount = 100000L
        )

        val inputToken = TokenState(
            tokenId = "TEST_TOKEN",
            bankId = "BANK_001",
            name = "Test Token",
            symbol = "TEST",
            totalSupply = 100000L,
            decimals = 18,
            contractAddress = "0x1234567890abcdef",
            tokenType = TokenState.TokenType.SECURITY,
            complianceRules = originalRules,
            issuer = bankParty,
            createdAt = Instant.now().minus(Duration.ofDays(10)),
            updatedAt = Instant.now().minus(Duration.ofDays(10)),
            participants = listOf(bankParty)
        )

        val updatedRules = TokenState.TokenComplianceRules(
            isWhitelistRequired = true,
            kycRequired = true,
            maxTransferAmount = 50000L
        )

        val outputToken = inputToken.copy(
            complianceRules = updatedRules,
            updatedAt = Instant.now()
        )

        // Test compliance rules update (should succeed)
        val tx = createComplianceUpdateTransaction(inputToken, outputToken)
        contract.verify(tx)

        // Verify the rules were updated correctly
        assertEquals(true, outputToken.complianceRules.isWhitelistRequired)
        assertEquals(true, outputToken.complianceRules.kycRequired)
        assertEquals(50000L, outputToken.complianceRules.maxTransferAmount)
    }

    @Test
    fun `test utility token creation without compliance restrictions`() {
        val tokenState = TokenState(
            tokenId = "UTILITY_TOKEN_001",
            bankId = "BANK_001",
            name = "Utility Token",
            symbol = "UTIL",
            totalSupply = 1000000L,
            decimals = 18,
            contractAddress = "0x1234567890abcdef",
            tokenType = TokenState.TokenType.UTILITY,
            assetReference = null,
            complianceRules = TokenState.TokenComplianceRules(), // Default rules
            issuer = bankParty,
            createdAt = Instant.now(),
            updatedAt = Instant.now(),
            participants = listOf(bankParty)
        )

        // Verify utility token has no compliance restrictions
        assertEquals(TokenState.TokenType.UTILITY, tokenState.tokenType)
        assertFalse(tokenState.complianceRules.isWhitelistRequired)
        assertFalse(tokenState.complianceRules.kycRequired)
        assertFalse(tokenState.complianceRules.accreditedInvestorOnly)
        assertEquals(null, tokenState.complianceRules.maxTransferAmount)
        assertEquals(null, tokenState.complianceRules.transferLockupEndDate)
    }

    @Test
    fun `test asset-backed token with real estate reference`() {
        val complianceRules = TokenState.TokenComplianceRules(
            isWhitelistRequired = true,
            kycRequired = true,
            accreditedInvestorOnly = true,
            geographicRestrictions = listOf("US", "CA")
        )

        val tokenState = TokenState(
            tokenId = "REAL_ESTATE_001",
            bankId = "BANK_001",
            name = "Manhattan Office Building Token",
            symbol = "MOBT",
            totalSupply = 10000000L,
            decimals = 18,
            contractAddress = "0x1234567890abcdef",
            tokenType = TokenState.TokenType.ASSET_BACKED,
            assetReference = "https://docs.cat3na.com/assets/manhattan-office-001",
            complianceRules = complianceRules,
            issuer = bankParty,
            createdAt = Instant.now(),
            updatedAt = Instant.now(),
            participants = listOf(bankParty)
        )

        // Verify asset-backed token properties
        assertEquals(TokenState.TokenType.ASSET_BACKED, tokenState.tokenType)
        assertEquals("https://docs.cat3na.com/assets/manhattan-office-001", tokenState.assetReference)
        assertTrue(tokenState.complianceRules.isWhitelistRequired)
        assertTrue(tokenState.complianceRules.kycRequired)
        assertTrue(tokenState.complianceRules.accreditedInvestorOnly)
        assertEquals(listOf("US", "CA"), tokenState.complianceRules.geographicRestrictions)
    }

    // Helper methods for creating test transactions
    private fun createTransferTransaction(
        inputToken: TokenState,
        outputToken: TokenState,
        transactionTime: Instant
    ): LedgerTransaction {
        val command = Command(BankingContract.Commands.TransferToken(), bankParty.owningKey)
        
        return LedgerTransaction(
            inputs = listOf(StateAndRef(inputToken, StateRef(TransactionId(), 0))),
            outputs = listOf(StateAndRef(outputToken, StateRef(TransactionId(), 0))),
            commands = listOf(command),
            timeWindow = TimeWindow.between(transactionTime, transactionTime.plus(Duration.ofHours(1)))
        )
    }

    private fun createComplianceUpdateTransaction(
        inputToken: TokenState,
        outputToken: TokenState
    ): LedgerTransaction {
        val command = Command(BankingContract.Commands.UpdateCompliance(), bankParty.owningKey)
        
        return LedgerTransaction(
            inputs = listOf(StateAndRef(inputToken, StateRef(TransactionId(), 0))),
            outputs = listOf(StateAndRef(outputToken, StateRef(TransactionId(), 0))),
            commands = listOf(command),
            timeWindow = TimeWindow.between(Instant.now(), Instant.now().plus(Duration.ofHours(1)))
        )
    }
} 