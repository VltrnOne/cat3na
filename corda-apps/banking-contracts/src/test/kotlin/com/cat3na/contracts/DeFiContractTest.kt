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
import java.math.BigDecimal
import java.time.Instant
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * DeFi Contract Tests
 * 
 * Tests for the DeFi functionality including:
 * - Lending pool creation and management
 * - Loan origination and repayment
 * - Atomic swaps and exchanges
 * - Liquidation processes
 */
class DeFiContractTest {

    private lateinit var network: MockNetwork
    private lateinit var bankNode: StartedMockNode
    private lateinit var borrowerNode: StartedMockNode
    private lateinit var lenderNode: StartedMockNode
    private lateinit var bankParty: Party
    private lateinit var borrowerParty: Party
    private lateinit var lenderParty: Party

    @BeforeEach
    fun setup() {
        network = MockNetwork(MockNetworkParameters(cordappsForAllNodes = listOf(
            cordappWithPackages("com.cat3na.contracts")
        )))
        
        bankNode = network.createPartyNode(TestIdentity("Bank", 100))
        borrowerNode = network.createPartyNode(TestIdentity("Borrower", 200))
        lenderNode = network.createPartyNode(TestIdentity("Lender", 300))
        
        bankParty = bankNode.info.legalIdentities.first()
        borrowerParty = borrowerNode.info.legalIdentities.first()
        lenderParty = lenderNode.info.legalIdentities.first()
        
        network.startNodes()
    }

    @AfterEach
    fun tearDown() {
        network.stopNodes()
    }

    @Test
    fun `test lending pool creation`() {
        val contract = DeFiContract()
        
        val poolId = UniqueIdentifier()
        val now = Instant.now()
        
        val poolState = LendingPoolState(
            poolId = poolId,
            bankId = "BANK_001",
            tokenSymbol = "CUSD",
            tokenAddress = "0x1234567890abcdef",
            totalLiquidity = BigDecimal("1000000"),
            totalBorrowed = BigDecimal.ZERO,
            availableLiquidity = BigDecimal("1000000"),
            interestRate = BigDecimal("0.08"),
            utilizationRate = BigDecimal.ZERO,
            poolOwner = bankParty,
            status = LendingPoolState.PoolStatus.ACTIVE,
            createdAt = now,
            updatedAt = now,
            participants = listOf(bankParty)
        )

        // Test pool creation (should succeed)
        val tx = createPoolTransaction(poolState)
        contract.verify(tx)

        // Verify pool properties
        assertEquals(BigDecimal("1000000"), poolState.totalLiquidity)
        assertEquals(BigDecimal.ZERO, poolState.totalBorrowed)
        assertEquals(BigDecimal("0.08"), poolState.interestRate)
        assertEquals(LendingPoolState.PoolStatus.ACTIVE, poolState.status)
    }

    @Test
    fun `test deposit to pool`() {
        val contract = DeFiContract()
        
        val poolId = UniqueIdentifier()
        val now = Instant.now()
        
        val inputPool = LendingPoolState(
            poolId = poolId,
            bankId = "BANK_001",
            tokenSymbol = "CUSD",
            tokenAddress = "0x1234567890abcdef",
            totalLiquidity = BigDecimal("1000000"),
            totalBorrowed = BigDecimal("200000"),
            availableLiquidity = BigDecimal("800000"),
            interestRate = BigDecimal("0.08"),
            utilizationRate = BigDecimal("0.2"),
            poolOwner = bankParty,
            status = LendingPoolState.PoolStatus.ACTIVE,
            createdAt = now,
            updatedAt = now,
            participants = listOf(bankParty)
        )

        val outputPool = inputPool.copy(
            totalLiquidity = BigDecimal("1100000"),
            availableLiquidity = BigDecimal("900000"),
            updatedAt = Instant.now()
        )

        // Test deposit (should succeed)
        val tx = createDepositTransaction(inputPool, outputPool)
        contract.verify(tx)

        // Verify deposit increased liquidity
        assertEquals(BigDecimal("1100000"), outputPool.totalLiquidity)
        assertEquals(BigDecimal("900000"), outputPool.availableLiquidity)
    }

    @Test
    fun `test loan origination with sufficient collateral`() {
        val contract = DeFiContract()
        
        val poolId = UniqueIdentifier()
        val loanId = UniqueIdentifier()
        val now = Instant.now()
        
        val inputPool = LendingPoolState(
            poolId = poolId,
            bankId = "BANK_001",
            tokenSymbol = "CUSD",
            tokenAddress = "0x1234567890abcdef",
            totalLiquidity = BigDecimal("1000000"),
            totalBorrowed = BigDecimal("200000"),
            availableLiquidity = BigDecimal("800000"),
            interestRate = BigDecimal("0.08"),
            utilizationRate = BigDecimal("0.2"),
            poolOwner = bankParty,
            status = LendingPoolState.PoolStatus.ACTIVE,
            createdAt = now,
            updatedAt = now,
            participants = listOf(bankParty)
        )

        val outputPool = inputPool.copy(
            totalBorrowed = BigDecimal("300000"),
            availableLiquidity = BigDecimal("700000"),
            updatedAt = Instant.now()
        )

        val collateral = mapOf(
            "CETH" to LoanState.CollateralItem(
                tokenSymbol = "CETH",
                amount = BigDecimal("10"),
                tokenAddress = "0xabcdef1234567890",
                currentValue = BigDecimal("20000") // 10 ETH at $2000 each
            )
        )

        val loanState = LoanState(
            loanId = loanId,
            poolId = poolId,
            borrower = borrowerParty,
            principal = BigDecimal("10000"),
            collateral = collateral,
            interestAccrued = BigDecimal.ZERO,
            totalOwed = BigDecimal("10000"),
            dueDate = Instant.now().plus(Duration.ofDays(30)),
            status = LoanState.LoanStatus.ACTIVE,
            collateralRatio = BigDecimal("2.0"), // 200% collateral ratio
            createdAt = now,
            updatedAt = now,
            participants = listOf(borrowerParty, bankParty)
        )

        // Test loan origination (should succeed)
        val tx = createLoanTransaction(inputPool, outputPool, loanState)
        contract.verify(tx)

        // Verify loan properties
        assertEquals(BigDecimal("10000"), loanState.principal)
        assertEquals(BigDecimal("2.0"), loanState.collateralRatio)
        assertEquals(LoanState.LoanStatus.ACTIVE, loanState.status)
    }

    @Test
    fun `test loan origination with insufficient collateral`() {
        val contract = DeFiContract()
        
        val poolId = UniqueIdentifier()
        val loanId = UniqueIdentifier()
        val now = Instant.now()
        
        val inputPool = LendingPoolState(
            poolId = poolId,
            bankId = "BANK_001",
            tokenSymbol = "CUSD",
            tokenAddress = "0x1234567890abcdef",
            totalLiquidity = BigDecimal("1000000"),
            totalBorrowed = BigDecimal("200000"),
            availableLiquidity = BigDecimal("800000"),
            interestRate = BigDecimal("0.08"),
            utilizationRate = BigDecimal("0.2"),
            poolOwner = bankParty,
            status = LendingPoolState.PoolStatus.ACTIVE,
            createdAt = now,
            updatedAt = now,
            participants = listOf(bankParty)
        )

        val outputPool = inputPool.copy(
            totalBorrowed = BigDecimal("300000"),
            availableLiquidity = BigDecimal("700000"),
            updatedAt = Instant.now()
        )

        val collateral = mapOf(
            "CETH" to LoanState.CollateralItem(
                tokenSymbol = "CETH",
                amount = BigDecimal("5"),
                tokenAddress = "0xabcdef1234567890",
                currentValue = BigDecimal("8000") // 5 ETH at $1600 each
            )
        )

        val loanState = LoanState(
            loanId = loanId,
            poolId = poolId,
            borrower = borrowerParty,
            principal = BigDecimal("10000"),
            collateral = collateral,
            interestAccrued = BigDecimal.ZERO,
            totalOwed = BigDecimal("10000"),
            dueDate = Instant.now().plus(Duration.ofDays(30)),
            status = LoanState.LoanStatus.ACTIVE,
            collateralRatio = BigDecimal("0.8"), // 80% collateral ratio (insufficient)
            createdAt = now,
            updatedAt = now,
            participants = listOf(borrowerParty, bankParty)
        )

        // Test loan origination with insufficient collateral (should fail)
        val tx = createLoanTransaction(inputPool, outputPool, loanState)
        
        assertThrows<IllegalArgumentException> {
            contract.verify(tx)
        }
    }

    @Test
    fun `test loan repayment`() {
        val contract = DeFiContract()
        
        val loanId = UniqueIdentifier()
        val now = Instant.now()
        
        val inputLoan = LoanState(
            loanId = loanId,
            poolId = UniqueIdentifier(),
            borrower = borrowerParty,
            principal = BigDecimal("10000"),
            collateral = emptyMap(),
            interestAccrued = BigDecimal("500"),
            totalOwed = BigDecimal("10500"),
            dueDate = Instant.now().plus(Duration.ofDays(30)),
            status = LoanState.LoanStatus.ACTIVE,
            collateralRatio = BigDecimal("2.0"),
            createdAt = now,
            updatedAt = now,
            participants = listOf(borrowerParty, bankParty)
        )

        val outputLoan = inputLoan.copy(
            totalOwed = BigDecimal("5000"),
            status = LoanState.LoanStatus.PARTIALLY_REPAID,
            updatedAt = Instant.now()
        )

        // Test loan repayment (should succeed)
        val tx = createRepaymentTransaction(inputLoan, outputLoan)
        contract.verify(tx)

        // Verify repayment reduced debt
        assertEquals(BigDecimal("5000"), outputLoan.totalOwed)
        assertEquals(LoanState.LoanStatus.PARTIALLY_REPAID, outputLoan.status)
    }

    @Test
    fun `test atomic swap creation`() {
        val contract = DeFiContract()
        
        val swapId = UniqueIdentifier()
        val now = Instant.now()
        val expiresAt = now.plus(Duration.ofMinutes(30))
        
        val swapState = SwapState(
            swapId = swapId,
            initiator = lenderParty,
            counterparty = borrowerParty,
            tokenInSymbol = "CUSD",
            tokenInAmount = BigDecimal("1000"),
            tokenInAddress = "0x1234567890abcdef",
            tokenOutSymbol = "CETH",
            tokenOutAmount = BigDecimal("0.5"),
            tokenOutAddress = "0xabcdef1234567890",
            exchangeRate = BigDecimal("2000"),
            status = SwapState.SwapStatus.PENDING,
            expiresAt = expiresAt,
            createdAt = now,
            updatedAt = now,
            participants = listOf(lenderParty, borrowerParty)
        )

        // Test swap creation (should succeed)
        val tx = createSwapTransaction(swapState)
        contract.verify(tx)

        // Verify swap properties
        assertEquals(BigDecimal("1000"), swapState.tokenInAmount)
        assertEquals(BigDecimal("0.5"), swapState.tokenOutAmount)
        assertEquals(BigDecimal("2000"), swapState.exchangeRate)
        assertEquals(SwapState.SwapStatus.PENDING, swapState.status)
    }

    @Test
    fun `test swap acceptance`() {
        val contract = DeFiContract()
        
        val swapId = UniqueIdentifier()
        val now = Instant.now()
        val expiresAt = now.plus(Duration.ofMinutes(30))
        
        val inputSwap = SwapState(
            swapId = swapId,
            initiator = lenderParty,
            counterparty = borrowerParty,
            tokenInSymbol = "CUSD",
            tokenInAmount = BigDecimal("1000"),
            tokenInAddress = "0x1234567890abcdef",
            tokenOutSymbol = "CETH",
            tokenOutAmount = BigDecimal("0.5"),
            tokenOutAddress = "0xabcdef1234567890",
            exchangeRate = BigDecimal("2000"),
            status = SwapState.SwapStatus.PENDING,
            expiresAt = expiresAt,
            createdAt = now,
            updatedAt = now,
            participants = listOf(lenderParty, borrowerParty)
        )

        val outputSwap = inputSwap.copy(
            status = SwapState.SwapStatus.COMPLETED,
            updatedAt = Instant.now()
        )

        // Test swap acceptance (should succeed)
        val tx = createSwapAcceptanceTransaction(inputSwap, outputSwap)
        contract.verify(tx)

        // Verify swap was completed
        assertEquals(SwapState.SwapStatus.COMPLETED, outputSwap.status)
    }

    @Test
    fun `test loan liquidation`() {
        val contract = DeFiContract()
        
        val loanId = UniqueIdentifier()
        val liquidationId = UniqueIdentifier()
        val now = Instant.now()
        
        val inputLoan = LoanState(
            loanId = loanId,
            poolId = UniqueIdentifier(),
            borrower = borrowerParty,
            principal = BigDecimal("10000"),
            collateral = mapOf(
                "CETH" to LoanState.CollateralItem(
                    tokenSymbol = "CETH",
                    amount = BigDecimal("5"),
                    tokenAddress = "0xabcdef1234567890",
                    currentValue = BigDecimal("8000") // Collateral value dropped
                )
            ),
            interestAccrued = BigDecimal("500"),
            totalOwed = BigDecimal("10500"),
            dueDate = Instant.now().plus(Duration.ofDays(30)),
            status = LoanState.LoanStatus.ACTIVE,
            collateralRatio = BigDecimal("0.76"), // Below liquidation threshold
            createdAt = now,
            updatedAt = now,
            participants = listOf(borrowerParty, bankParty)
        )

        val outputLoan = inputLoan.copy(
            status = LoanState.LoanStatus.LIQUIDATED,
            updatedAt = Instant.now()
        )

        val liquidationState = LiquidationState(
            liquidationId = liquidationId,
            loanId = loanId,
            liquidator = lenderParty,
            borrower = borrowerParty,
            collateralSeized = mapOf("CETH" to BigDecimal("5")),
            debtRepaid = BigDecimal("10500"),
            liquidationBonus = BigDecimal("525"), // 5% of debt
            status = LiquidationState.LiquidationStatus.IN_PROGRESS,
            createdAt = now,
            updatedAt = now,
            participants = listOf(lenderParty, borrowerParty)
        )

        // Test loan liquidation (should succeed)
        val tx = createLiquidationTransaction(inputLoan, outputLoan, liquidationState)
        contract.verify(tx)

        // Verify liquidation properties
        assertEquals(LoanState.LoanStatus.LIQUIDATED, outputLoan.status)
        assertEquals(LiquidationState.LiquidationStatus.IN_PROGRESS, liquidationState.status)
        assertEquals(BigDecimal("525"), liquidationState.liquidationBonus)
    }

    @Test
    fun `test pool utilization rate calculation`() {
        val poolState = LendingPoolState(
            poolId = UniqueIdentifier(),
            bankId = "BANK_001",
            tokenSymbol = "CUSD",
            tokenAddress = "0x1234567890abcdef",
            totalLiquidity = BigDecimal("1000000"),
            totalBorrowed = BigDecimal("500000"),
            availableLiquidity = BigDecimal("500000"),
            interestRate = BigDecimal("0.08"),
            utilizationRate = BigDecimal.ZERO,
            poolOwner = bankParty,
            status = LendingPoolState.PoolStatus.ACTIVE,
            createdAt = Instant.now(),
            updatedAt = Instant.now(),
            participants = listOf(bankParty)
        )

        // Test utilization rate calculation
        val utilizationRate = poolState.getUtilizationRate()
        assertEquals(BigDecimal("0.5"), utilizationRate) // 50% utilization

        // Test available liquidity calculation
        val availableLiquidity = poolState.getAvailableLiquidity()
        assertEquals(BigDecimal("500000"), availableLiquidity)
    }

    @Test
    fun `test loan health monitoring`() {
        val healthyLoan = LoanState(
            loanId = UniqueIdentifier(),
            poolId = UniqueIdentifier(),
            borrower = borrowerParty,
            principal = BigDecimal("10000"),
            collateral = mapOf(
                "CETH" to LoanState.CollateralItem(
                    tokenSymbol = "CETH",
                    amount = BigDecimal("10"),
                    tokenAddress = "0xabcdef1234567890",
                    currentValue = BigDecimal("20000")
                )
            ),
            interestAccrued = BigDecimal.ZERO,
            totalOwed = BigDecimal("10000"),
            dueDate = Instant.now().plus(Duration.ofDays(30)),
            status = LoanState.LoanStatus.ACTIVE,
            collateralRatio = BigDecimal("2.0"),
            createdAt = Instant.now(),
            updatedAt = Instant.now(),
            participants = listOf(borrowerParty, bankParty)
        )

        val unhealthyLoan = healthyLoan.copy(
            collateral = mapOf(
                "CETH" to LoanState.CollateralItem(
                    tokenSymbol = "CETH",
                    amount = BigDecimal("5"),
                    tokenAddress = "0xabcdef1234567890",
                    currentValue = BigDecimal("8000")
                )
            ),
            collateralRatio = BigDecimal("0.8")
        )

        // Test healthy loan
        assertTrue(healthyLoan.isHealthy())
        assertFalse(healthyLoan.shouldBeLiquidated())

        // Test unhealthy loan
        assertFalse(unhealthyLoan.isHealthy())
        assertTrue(unhealthyLoan.shouldBeLiquidated())
    }

    @Test
    fun `test swap expiration handling`() {
        val now = Instant.now()
        val validSwap = SwapState(
            swapId = UniqueIdentifier(),
            initiator = lenderParty,
            counterparty = borrowerParty,
            tokenInSymbol = "CUSD",
            tokenInAmount = BigDecimal("1000"),
            tokenInAddress = "0x1234567890abcdef",
            tokenOutSymbol = "CETH",
            tokenOutAmount = BigDecimal("0.5"),
            tokenOutAddress = "0xabcdef1234567890",
            exchangeRate = BigDecimal("2000"),
            status = SwapState.SwapStatus.PENDING,
            expiresAt = now.plus(Duration.ofMinutes(30)),
            createdAt = now,
            updatedAt = now,
            participants = listOf(lenderParty, borrowerParty)
        )

        val expiredSwap = validSwap.copy(
            expiresAt = now.minus(Duration.ofMinutes(30))
        )

        // Test valid swap
        assertTrue(validSwap.isValid())
        assertFalse(validSwap.hasExpired())

        // Test expired swap
        assertFalse(expiredSwap.isValid())
        assertTrue(expiredSwap.hasExpired())
    }

    // Helper methods for creating test transactions
    private fun createPoolTransaction(poolState: LendingPoolState): LedgerTransaction {
        val command = Command(DeFiContract.Commands.CreatePool(), poolState.poolOwner.owningKey)
        
        return LedgerTransaction(
            inputs = emptyList(),
            outputs = listOf(StateAndRef(poolState, StateRef(TransactionId(), 0))),
            commands = listOf(command),
            timeWindow = TimeWindow.between(Instant.now(), Instant.now().plus(Duration.ofHours(1)))
        )
    }

    private fun createDepositTransaction(inputPool: LendingPoolState, outputPool: LendingPoolState): LedgerTransaction {
        val command = Command(DeFiContract.Commands.Deposit(), inputPool.poolOwner.owningKey)
        
        return LedgerTransaction(
            inputs = listOf(StateAndRef(inputPool, StateRef(TransactionId(), 0))),
            outputs = listOf(StateAndRef(outputPool, StateRef(TransactionId(), 0))),
            commands = listOf(command),
            timeWindow = TimeWindow.between(Instant.now(), Instant.now().plus(Duration.ofHours(1)))
        )
    }

    private fun createLoanTransaction(inputPool: LendingPoolState, outputPool: LendingPoolState, loanState: LoanState): LedgerTransaction {
        val command = Command(DeFiContract.Commands.TakeLoan(), loanState.borrower.owningKey, inputPool.poolOwner.owningKey)
        
        return LedgerTransaction(
            inputs = listOf(StateAndRef(inputPool, StateRef(TransactionId(), 0))),
            outputs = listOf(
                StateAndRef(outputPool, StateRef(TransactionId(), 0)),
                StateAndRef(loanState, StateRef(TransactionId(), 1))
            ),
            commands = listOf(command),
            timeWindow = TimeWindow.between(Instant.now(), Instant.now().plus(Duration.ofHours(1)))
        )
    }

    private fun createRepaymentTransaction(inputLoan: LoanState, outputLoan: LoanState): LedgerTransaction {
        val command = Command(DeFiContract.Commands.RepayLoan(), inputLoan.borrower.owningKey)
        
        return LedgerTransaction(
            inputs = listOf(StateAndRef(inputLoan, StateRef(TransactionId(), 0))),
            outputs = listOf(StateAndRef(outputLoan, StateRef(TransactionId(), 0))),
            commands = listOf(command),
            timeWindow = TimeWindow.between(Instant.now(), Instant.now().plus(Duration.ofHours(1)))
        )
    }

    private fun createSwapTransaction(swapState: SwapState): LedgerTransaction {
        val command = Command(DeFiContract.Commands.CreateSwap(), swapState.initiator.owningKey)
        
        return LedgerTransaction(
            inputs = emptyList(),
            outputs = listOf(StateAndRef(swapState, StateRef(TransactionId(), 0))),
            commands = listOf(command),
            timeWindow = TimeWindow.between(Instant.now(), Instant.now().plus(Duration.ofHours(1)))
        )
    }

    private fun createSwapAcceptanceTransaction(inputSwap: SwapState, outputSwap: SwapState): LedgerTransaction {
        val command = Command(DeFiContract.Commands.AcceptSwap(), inputSwap.counterparty.owningKey)
        
        return LedgerTransaction(
            inputs = listOf(StateAndRef(inputSwap, StateRef(TransactionId(), 0))),
            outputs = listOf(StateAndRef(outputSwap, StateRef(TransactionId(), 0))),
            commands = listOf(command),
            timeWindow = TimeWindow.between(Instant.now(), Instant.now().plus(Duration.ofHours(1)))
        )
    }

    private fun createLiquidationTransaction(inputLoan: LoanState, outputLoan: LoanState, liquidationState: LiquidationState): LedgerTransaction {
        val command = Command(DeFiContract.Commands.LiquidateLoan(), liquidationState.liquidator.owningKey)
        
        return LedgerTransaction(
            inputs = listOf(StateAndRef(inputLoan, StateRef(TransactionId(), 0))),
            outputs = listOf(
                StateAndRef(outputLoan, StateRef(TransactionId(), 0)),
                StateAndRef(liquidationState, StateRef(TransactionId(), 1))
            ),
            commands = listOf(command),
            timeWindow = TimeWindow.between(Instant.now(), Instant.now().plus(Duration.ofHours(1)))
        )
    }
} 