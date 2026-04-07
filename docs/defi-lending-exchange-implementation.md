# Cat3na: DeFi Lending & Exchange CorDapp Module

## Overview

This document describes the implementation of DeFi (Decentralized Finance) functionality in the Cat3na Banking CorDapp, enabling enterprise clients to offer secure and compliant lending, borrowing, and atomic swap services.

## Key Features

### 1. Lending Pool Management

The `LendingPoolState` represents liquidity pools for lending and borrowing:

```kotlin
data class LendingPoolState(
    val poolId: UniqueIdentifier,
    val bankId: String,
    val tokenSymbol: String,
    val tokenAddress: String,
    val totalLiquidity: BigDecimal,
    val totalBorrowed: BigDecimal,
    val availableLiquidity: BigDecimal,
    val interestRate: BigDecimal,
    val utilizationRate: BigDecimal,
    val maxUtilizationRate: BigDecimal = BigDecimal("0.85"),
    val minCollateralRatio: BigDecimal = BigDecimal("1.5"),
    val liquidationThreshold: BigDecimal = BigDecimal("1.1"),
    val poolOwner: AbstractParty,
    val status: PoolStatus = PoolStatus.ACTIVE
) : LinearState
```

#### Pool Features:
- **Liquidity Management**: Track total and available liquidity
- **Interest Rate**: Configurable APY for borrowers
- **Utilization Rate**: Monitor pool usage (max 85%)
- **Collateral Requirements**: Minimum 150% collateral ratio
- **Liquidation Threshold**: Automatic liquidation at 110% ratio

### 2. Loan Management

The `LoanState` represents individual loans with collateral:

```kotlin
data class LoanState(
    val loanId: UniqueIdentifier,
    val poolId: UniqueIdentifier,
    val borrower: AbstractParty,
    val principal: BigDecimal,
    val collateral: Map<String, CollateralItem>,
    val interestAccrued: BigDecimal = BigDecimal.ZERO,
    val totalOwed: BigDecimal,
    val dueDate: Instant,
    val status: LoanStatus = LoanStatus.ACTIVE,
    val collateralRatio: BigDecimal
) : LinearState
```

#### Loan Features:
- **Multi-Collateral Support**: Accept multiple token types as collateral
- **Interest Accrual**: Real-time interest calculation
- **Health Monitoring**: Track collateral ratio and liquidation risk
- **Flexible Repayment**: Partial or full repayment options

### 3. Atomic Swaps

The `SwapState` enables trustless token exchanges:

```kotlin
data class SwapState(
    val swapId: UniqueIdentifier,
    val initiator: AbstractParty,
    val counterparty: AbstractParty,
    val tokenInSymbol: String,
    val tokenInAmount: BigDecimal,
    val tokenOutSymbol: String,
    val tokenOutAmount: BigDecimal,
    val exchangeRate: BigDecimal,
    val slippageTolerance: BigDecimal = BigDecimal("0.01"),
    val status: SwapStatus = SwapStatus.PENDING,
    val expiresAt: Instant
) : LinearState
```

#### Swap Features:
- **Atomic Execution**: All-or-nothing token exchange
- **Slippage Protection**: 1% default slippage tolerance
- **Expiration Handling**: Automatic cancellation after timeout
- **Price Impact Calculation**: Market impact assessment

### 4. Liquidation System

The `LiquidationState` manages loan liquidations:

```kotlin
data class LiquidationState(
    val liquidationId: UniqueIdentifier,
    val loanId: UniqueIdentifier,
    val liquidator: AbstractParty,
    val borrower: AbstractParty,
    val collateralSeized: Map<String, BigDecimal>,
    val debtRepaid: BigDecimal,
    val liquidationBonus: BigDecimal,
    val status: LiquidationStatus = LiquidationStatus.IN_PROGRESS
) : LinearState
```

#### Liquidation Features:
- **Automatic Triggers**: Liquidation when collateral ratio < 105%
- **Liquidation Bonus**: 5% bonus for liquidators
- **Collateral Seizure**: Automatic collateral transfer
- **Debt Repayment**: Partial debt settlement

## Business Logic Implementation

### 1. Lending Pool Operations

#### Pool Creation
```kotlin
@InitiatingFlow
@StartableByRPC
class CreateLendingPoolFlow(
    private val bankId: String,
    private val tokenSymbol: String,
    private val tokenAddress: String,
    private val initialLiquidity: BigDecimal,
    private val interestRate: BigDecimal
) : FlowLogic<SignedTransaction>()
```

**Features:**
- Bank verification before pool creation
- Initial liquidity requirement
- Configurable interest rates
- Pool owner assignment

#### Deposit/Withdrawal
```kotlin
@InitiatingFlow
@StartableByRPC
class DepositToPoolFlow(
    private val poolId: UniqueIdentifier,
    private val amount: BigDecimal
) : FlowLogic<SignedTransaction>()

@InitiatingFlow
@StartableByRPC
class WithdrawFromPoolFlow(
    private val poolId: UniqueIdentifier,
    private val amount: BigDecimal
) : FlowLogic<SignedTransaction>()
```

**Features:**
- Utilization rate checks
- Available liquidity validation
- Automatic pool state updates

### 2. Loan Operations

#### Loan Origination
```kotlin
@InitiatingFlow
@StartableByRPC
class TakeLoanFlow(
    private val poolId: UniqueIdentifier,
    private val principal: BigDecimal,
    private val collateral: Map<String, LoanState.CollateralItem>,
    private val dueDate: Instant
) : FlowLogic<SignedTransaction>()
```

**Features:**
- Collateral ratio validation (minimum 150%)
- Available liquidity checks
- Multi-collateral support
- Interest rate application

#### Loan Repayment
```kotlin
@InitiatingFlow
@StartableByRPC
class RepayLoanFlow(
    private val loanId: UniqueIdentifier,
    private val repaymentAmount: BigDecimal
) : FlowLogic<SignedTransaction>()
```

**Features:**
- Partial repayment support
- Interest calculation
- Loan status updates
- Collateral release

### 3. Atomic Swaps

#### Swap Creation
```kotlin
@InitiatingFlow
@StartableByRPC
class CreateSwapFlow(
    private val counterparty: Party,
    private val tokenInSymbol: String,
    private val tokenInAmount: BigDecimal,
    private val tokenOutSymbol: String,
    private val tokenOutAmount: BigDecimal,
    private val exchangeRate: BigDecimal,
    private val expiresInMinutes: Long = 30
) : FlowLogic<SignedTransaction>()
```

**Features:**
- Counterparty specification
- Exchange rate setting
- Expiration handling
- Slippage tolerance

#### Swap Execution
```kotlin
@InitiatingFlow
@StartableByRPC
class AcceptSwapFlow(
    private val swapId: UniqueIdentifier
) : FlowLogic<SignedTransaction>()

@InitiatingFlow
@StartableByRPC
class CancelSwapFlow(
    private val swapId: UniqueIdentifier
) : FlowLogic<SignedTransaction>()
```

**Features:**
- Atomic execution
- Expiration validation
- Status management
- Counterparty verification

### 4. Liquidation Process

#### Automatic Liquidation
```kotlin
@InitiatingFlow
@StartableByRPC
class LiquidateLoanFlow(
    private val loanId: UniqueIdentifier
) : FlowLogic<SignedTransaction>()
```

**Features:**
- Health check validation
- Collateral seizure
- Debt repayment
- Liquidation bonus calculation

## Contract Enforcement

### 1. Pool Management Rules

```kotlin
private fun verifyCreatePool(tx: LedgerTransaction, command: CommandWithParties<Commands.CreatePool>) {
    requireThat {
        "Initial liquidity must be positive" using (poolState.totalLiquidity > BigDecimal.ZERO)
        "Interest rate must be non-negative" using (poolState.interestRate >= BigDecimal.ZERO)
        "Pool owner must be a required signer" using (command.signers.contains(poolState.poolOwner.owningKey))
    }
}
```

### 2. Loan Validation Rules

```kotlin
private fun verifyTakeLoan(tx: LedgerTransaction, command: CommandWithParties<Commands.TakeLoan>) {
    requireThat {
        "Loan amount must not exceed available liquidity" using (loanState.principal <= inputPool.getAvailableLiquidity())
        "Loan collateral must be sufficient" using (isCollateralSufficient(loanState.collateral, loanState.principal))
        "Loan collateral ratio must meet minimum requirement" using (loanState.collateralRatio >= inputPool.minCollateralRatio)
    }
}
```

### 3. Swap Validation Rules

```kotlin
private fun verifyCreateSwap(tx: LedgerTransaction, command: CommandWithParties<Commands.CreateSwap>) {
    requireThat {
        "Token amounts must be positive" using (swapState.tokenInAmount > BigDecimal.ZERO && swapState.tokenOutAmount > BigDecimal.ZERO)
        "Exchange rate must be positive" using (swapState.exchangeRate > BigDecimal.ZERO)
        "Swap must expire in the future" using (swapState.expiresAt > Instant.now())
    }
}
```

## Usage Examples

### Creating a Lending Pool

```kotlin
// Create a lending pool for CUSD token
val flow = CreateLendingPoolFlow(
    bankId = "BANK_001",
    tokenSymbol = "CUSD",
    tokenAddress = "0x1234567890abcdef",
    initialLiquidity = BigDecimal("1000000"), // 1M CUSD
    interestRate = BigDecimal("0.08") // 8% APY
)
val signedTx = flow.call()
```

### Taking a Loan

```kotlin
// Create collateral items
val collateral = mapOf(
    "CETH" to LoanState.CollateralItem(
        tokenSymbol = "CETH",
        amount = BigDecimal("10"),
        tokenAddress = "0xabcdef1234567890",
        currentValue = BigDecimal("20000") // 10 ETH at $2000 each
    )
)

// Take a loan
val flow = TakeLoanFlow(
    poolId = poolId,
    principal = BigDecimal("10000"), // 10K CUSD
    collateral = collateral,
    dueDate = Instant.now().plus(Duration.ofDays(30))
)
val signedTx = flow.call()
```

### Creating an Atomic Swap

```kotlin
// Create a swap offer
val flow = CreateSwapFlow(
    counterparty = counterpartyParty,
    tokenInSymbol = "CUSD",
    tokenInAmount = BigDecimal("1000"),
    tokenInAddress = "0x1234567890abcdef",
    tokenOutSymbol = "CETH",
    tokenOutAmount = BigDecimal("0.5"),
    tokenOutAddress = "0xabcdef1234567890",
    exchangeRate = BigDecimal("2000"), // 1 ETH = 2000 USD
    expiresInMinutes = 30
)
val signedTx = flow.call()
```

### Liquidating a Loan

```kotlin
// Liquidate an unhealthy loan
val flow = LiquidateLoanFlow(loanId = loanId)
val signedTx = flow.call()
```

## Risk Management

### 1. Collateral Management

- **Minimum Collateral Ratio**: 150% required
- **Liquidation Threshold**: 110% trigger
- **Multi-Collateral Support**: Accept various token types
- **Real-time Valuation**: Current market price tracking

### 2. Liquidity Management

- **Utilization Rate Limits**: Maximum 85% utilization
- **Available Liquidity Tracking**: Real-time availability
- **Withdrawal Limits**: Prevent over-withdrawal
- **Emergency Pause**: Pool suspension capability

### 3. Interest Rate Management

- **Dynamic Rates**: Adjustable based on utilization
- **Accrual Tracking**: Real-time interest calculation
- **Rate Caps**: Maximum rate limits
- **Market Alignment**: Competitive rate setting

## Security Features

### 1. Access Control

- **Pool Owner Authority**: Only owners can manage pools
- **Borrower Verification**: Loan ownership validation
- **Counterparty Verification**: Swap participant validation
- **Liquidator Authorization**: Liquidation permission checks

### 2. Data Integrity

- **Atomic Transactions**: All-or-nothing operations
- **State Validation**: Comprehensive rule enforcement
- **Audit Trail**: Complete transaction history
- **Immutable Records**: Tamper-proof state changes

### 3. Risk Mitigation

- **Collateral Locking**: Secure collateral management
- **Liquidation Automation**: Automatic risk management
- **Slippage Protection**: Price movement safeguards
- **Expiration Handling**: Time-based risk management

## Integration Points

### 1. External Services

The DeFi module can integrate with:

1. **Price Oracles**: Real-time token pricing
2. **KYC Providers**: Borrower verification
3. **AML Services**: Transaction monitoring
4. **Regulatory APIs**: Compliance reporting

### 2. API Endpoints

The CorDapp exposes REST APIs for:

- Pool creation and management
- Loan origination and repayment
- Swap creation and execution
- Liquidation monitoring

## Future Enhancements

### Planned Features

1. **Automated Market Making**: AMM-style liquidity pools
2. **Yield Farming**: Incentive-based liquidity provision
3. **Flash Loans**: Uncollateralized borrowing
4. **Options and Derivatives**: Advanced financial instruments
5. **Cross-Chain Swaps**: Multi-blockchain support

### Technical Improvements

1. **Performance Optimization**: Efficient state management
2. **Scalability**: Support for millions of transactions
3. **Interoperability**: Cross-chain standards
4. **Privacy**: Zero-knowledge proofs for DeFi

## Conclusion

The DeFi Lending & Exchange module provides a comprehensive foundation for enterprise-grade DeFi services. The implementation ensures security, compliance, and scalability while enabling banks to offer innovative financial products to their clients.

The modular design allows for easy extension and customization, while the robust contract enforcement ensures reliable and secure operations. This positions Cat3na as a leading platform for institutional DeFi services. 