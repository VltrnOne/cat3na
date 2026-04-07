# Cat3na ICO/STO Launchpad Module Implementation

## Overview

The Cat3na ICO/STO Launchpad module provides a comprehensive, compliant solution for launching and managing token sales (Initial Coin Offerings and Security Token Offerings) on the Cat3na platform. This module enables enterprise clients to conduct secure, transparent, and regulatory-compliant token sales with full audit trails and automated compliance enforcement.

## Architecture

### Core Components

1. **LaunchpadState** - Represents a token sale event with all its parameters and progress
2. **InvestorState** - Tracks investor participation and compliance status
3. **TokenDistributionState** - Manages token distribution after successful sales
4. **RefundState** - Handles refunds for failed sales
5. **ComplianceState** - Manages KYC and regulatory compliance
6. **SaleMetricsState** - Tracks sale performance and analytics

### Key Features

- **Multi-Token Support**: Support for various token types (ICO, STO, Private Sale, Public Sale, Whitelist Sale)
- **Compliance Engine**: Built-in KYC, whitelist, and accredited investor verification
- **Vesting Schedules**: Configurable token vesting with cliff periods and gradual releases
- **Lockup Periods**: Token lockup mechanisms for regulatory compliance
- **Geographic Restrictions**: Country-based investment restrictions
- **Investment Limits**: Configurable minimum and maximum investment amounts
- **Real-time Metrics**: Live tracking of sale performance and investor analytics

## State Definitions

### LaunchpadState

The primary state representing a token sale event:

```kotlin
data class LaunchpadState(
    val saleId: UniqueIdentifier,
    val issuer: AbstractParty,
    val bankId: String,
    val tokenToSellSymbol: String,
    val tokenToSellAddress: String,
    val tokenToAcceptSymbol: String,
    val tokenToAcceptAddress: String,
    val totalTokensForSale: BigDecimal,
    val pricePerToken: BigDecimal,
    val fundingGoal: BigDecimal,
    val amountRaised: BigDecimal = BigDecimal.ZERO,
    val tokensSold: BigDecimal = BigDecimal.ZERO,
    val startDate: Instant,
    val endDate: Instant,
    val status: SaleStatus = SaleStatus.SCHEDULED,
    val saleType: SaleType = SaleType.ICO,
    val complianceRules: SaleComplianceRules = SaleComplianceRules(),
    val investors: Map<AbstractParty, InvestorParticipation> = emptyMap(),
    val createdAt: Instant,
    val updatedAt: Instant,
    override val participants: List<AbstractParty>
) : LinearState
```

### Sale Status Flow

1. **SCHEDULED** - Sale created but not yet active
2. **ACTIVE** - Sale is accepting investments
3. **PAUSED** - Sale temporarily paused
4. **SUCCESSFUL** - Funding goal met
5. **FAILED** - End date reached without meeting funding goal
6. **CLOSED** - Tokens distributed or funds returned
7. **CANCELLED** - Sale cancelled by issuer

### Compliance Rules

```kotlin
data class SaleComplianceRules(
    val isKYCRequired: Boolean = true,
    val isWhitelistRequired: Boolean = false,
    val minInvestmentAmount: BigDecimal = BigDecimal.ZERO,
    val maxInvestmentAmount: BigDecimal? = null,
    val isAccreditedInvestorRequired: Boolean = false,
    val geographicRestrictions: List<String> = emptyList(),
    val lockupPeriod: Duration? = null,
    val vestingSchedule: VestingSchedule? = null
)
```

## Contract Rules

### Sale Creation Rules

- Sale ID must be unique
- Bank ID must be non-empty and reference an active bank
- Token symbols and addresses must be non-empty
- Total tokens, price per token, and funding goal must be positive
- End date must be after start date
- Start date must be in the future
- Sale must be created in SCHEDULED status

### Investment Rules

- Sale must be in ACTIVE status
- Sale must be able to accept investments (not ended, tokens available)
- Investment amount must meet minimum requirements
- Investment amount must not exceed maximum limits
- Sufficient tokens must be available for purchase

### Compliance Rules

- KYC verification required if enabled
- Whitelist approval required if enabled
- Accredited investor verification required if enabled
- Geographic restrictions must be respected
- Investment limits must be enforced

## Flow Implementation

### Sale Management Flows

#### CreateSaleFlow
- Creates a new token sale with specified parameters
- Validates bank existence and active status
- Sets up compliance rules and vesting schedules
- Initializes sale in SCHEDULED status

#### ActivateSaleFlow
- Activates a scheduled sale when start date is reached
- Transitions sale to ACTIVE status
- Enables investment acceptance

#### PauseSaleFlow
- Temporarily pauses an active sale
- Prevents new investments while paused
- Can be resumed by activating again

#### CancelSaleFlow
- Cancels a sale in SCHEDULED, ACTIVE, or PAUSED status
- Transitions sale to CANCELLED status
- Triggers refund process for existing investors

### Investment Flows

#### InvestInSaleFlow
- Allows investors to participate in active sales
- Validates compliance requirements
- Calculates tokens to be purchased
- Updates sale metrics and investor participation

#### CancelInvestmentFlow
- Allows investors to cancel their investment
- Refunds invested amount
- Removes investor from participation list

### Finalization Flows

#### FinalizeSaleFlow
- Automatically finalizes sales after end date
- Determines success or failure based on funding goal
- Triggers token distribution or refund processes

#### DistributeTokensFlow
- Distributes tokens to investors after successful sales
- Handles vesting schedules and lockup periods
- Creates individual distribution states for each investor

#### ProcessRefundFlow
- Processes refunds for failed sales
- Returns invested amounts to investors
- Creates refund states for tracking

### Compliance Flows

#### VerifyKYCFlow
- Verifies investor KYC documentation
- Updates compliance status
- Enables investment participation

#### ApproveWhitelistFlow
- Approves or rejects whitelist applications
- Updates investor whitelist status
- Controls access to restricted sales

## Business Logic

### Token Calculation

```kotlin
fun calculateTokensForInvestment(investmentAmount: BigDecimal): BigDecimal {
    return investmentAmount.divide(pricePerToken, 8, BigDecimal.ROUND_HALF_UP)
}
```

### Funding Progress

```kotlin
fun getFundingProgress(): BigDecimal {
    return if (fundingGoal > BigDecimal.ZERO) {
        amountRaised.divide(fundingGoal, 4, BigDecimal.ROUND_HALF_UP).multiply(BigDecimal("100"))
    } else {
        BigDecimal.ZERO
    }
}
```

### Vesting Calculation

```kotlin
fun calculateVestedTokens(): BigDecimal {
    return vestingSchedule?.let { schedule ->
        val now = Instant.now()
        if (now.isBefore(schedule.cliffEndDate)) {
            BigDecimal.ZERO
        } else if (now.isAfter(schedule.vestingEndDate)) {
            tokensToDistribute
        } else {
            val totalVestingPeriod = Duration.between(schedule.cliffEndDate, schedule.vestingEndDate)
            val elapsedVestingPeriod = Duration.between(schedule.cliffEndDate, now)
            val vestingProgress = elapsedVestingPeriod.toDays().toBigDecimal()
                .divide(totalVestingPeriod.toDays().toBigDecimal(), 8, BigDecimal.ROUND_HALF_UP)
            tokensToDistribute.multiply(vestingProgress)
        }
    } ?: tokensToDistribute
}
```

## Compliance Features

### KYC Verification
- Document upload and verification
- Identity verification processes
- Status tracking (PENDING, VERIFIED, REJECTED, EXPIRED)

### Whitelist Management
- Investor application process
- Approval/rejection workflow
- Status tracking (PENDING, APPROVED, REJECTED, EXPIRED)

### Accredited Investor Verification
- Financial qualification verification
- Document-based verification
- Regulatory compliance tracking

### Geographic Restrictions
- Country-based investment restrictions
- Compliance with local regulations
- Automated restriction enforcement

## Security Features

### Access Control
- Issuer-only sale management
- Investor-specific participation tracking
- Multi-signature requirements for critical operations

### Audit Trail
- Complete transaction history
- Compliance verification records
- Investment and distribution tracking

### Data Integrity
- Immutable sale parameters
- Tamper-proof investor records
- Verifiable compliance status

## Integration Points

### Banking Module Integration
- Bank state validation
- Wallet integration for payments
- Token balance tracking

### Token Module Integration
- Token contract interaction
- Token transfer automation
- Balance verification

### DeFi Module Integration
- Lending pool integration
- Liquidity provision
- Yield farming opportunities

## Use Cases

### ICO Launch
1. Issuer creates sale with ICO parameters
2. Investors complete KYC verification
3. Sale activates and accepts investments
4. Tokens distributed upon successful completion

### STO Launch
1. Issuer creates sale with STO parameters
2. Investors complete accredited investor verification
3. Whitelist approval process
4. Compliant token distribution with vesting

### Private Sale
1. Issuer creates restricted sale
2. Pre-approved investors participate
3. Limited token distribution
4. Lockup period enforcement

### Public Sale
1. Issuer creates public sale
2. Open participation with KYC
3. Real-time metrics tracking
4. Automated finalization

## Performance Considerations

### Scalability
- Efficient state querying
- Batch processing for large sales
- Optimized transaction handling

### Monitoring
- Real-time metrics tracking
- Performance analytics
- Error handling and recovery

### Compliance
- Regulatory reporting
- Audit trail maintenance
- Data retention policies

## Future Enhancements

### Advanced Features
- Multi-currency support
- Dynamic pricing models
- Advanced vesting schedules
- Automated compliance reporting

### Integration Capabilities
- External KYC providers
- Regulatory reporting systems
- Third-party compliance services
- Advanced analytics platforms

## Testing Strategy

### Unit Testing
- State validation
- Contract rule verification
- Flow logic testing

### Integration Testing
- End-to-end sale lifecycle
- Compliance workflow testing
- Multi-party interaction testing

### Performance Testing
- Large-scale sale simulation
- Concurrent investment testing
- System load testing

## Deployment Guide

### Prerequisites
- Cat3na banking module deployed
- Token module configured
- Compliance providers integrated
- Regulatory requirements identified

### Configuration
- Compliance rule setup
- Geographic restriction configuration
- Vesting schedule templates
- Reporting requirements

### Monitoring
- Sale performance tracking
- Compliance status monitoring
- Error alerting and resolution
- Regulatory reporting automation

## Conclusion

The Cat3na ICO/STO Launchpad module provides a comprehensive, enterprise-grade solution for token sales with built-in compliance, security, and transparency features. The modular architecture enables flexible configuration for various sale types while maintaining regulatory compliance and investor protection.

The implementation supports the full lifecycle of token sales from creation to finalization, with automated compliance enforcement, real-time metrics, and comprehensive audit trails. This positions Cat3na as a leading platform for secure and compliant token sales in the Web3 banking ecosystem. 