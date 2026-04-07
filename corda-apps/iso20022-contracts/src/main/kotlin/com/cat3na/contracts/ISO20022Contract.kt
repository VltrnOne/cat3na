package com.cat3na.contracts

import net.corda.core.contracts.*
import net.corda.core.transactions.LedgerTransaction
import net.corda.core.identity.AbstractParty
import net.corda.core.identity.Party
import java.time.Instant
import java.math.BigDecimal

/**
 * Cat3na ISO 20022 Contract - Compliant Payment Messaging
 * 
 * This contract implements ISO 20022 compliant payment messaging for inter-bank communication.
 * It supports the core pacs.008 (payment instruction) message flow between bank nodes.
 * 
 * Key Features:
 * - pacs.008: Payment Instruction
 * - pacs.002: Payment Status Report
 * - pacs.004: Payment Return
 * - Compliance with ISO 20022 standards
 * - Inter-bank communication
 */
@BelongsToContract(ISO20022Contract::class)
data class PaymentInstructionState(
    val instructionId: String,
    val messageId: String,
    val creationDateTime: Instant,
    val interbankSettlementDate: Instant,
    val settlementMethod: SettlementMethod,
    val clearingSystem: ClearingSystem,
    val paymentTypeInformation: PaymentTypeInformation,
    val instructedAmount: BigDecimal,
    val instructedCurrency: String,
    val exchangeRate: BigDecimal?,
    val chargesAccount: String?,
    val chargesAccountType: String?,
    val instructingAgent: BankAgent,
    val instructedAgent: BankAgent,
    val ultimateDebtor: Party?,
    val ultimateCreditor: Party?,
    val debtor: Party,
    val debtorAccount: Account,
    val debtorAgent: BankAgent,
    val creditor: Party,
    val creditorAccount: Account,
    val creditorAgent: BankAgent,
    val purpose: String?,
    val regulatoryReporting: List<RegulatoryReporting>?,
    val supplementaryData: Map<String, String>?,
    val status: PaymentStatus,
    val statusReason: String?,
    val statusDateTime: Instant,
    override val participants: List<AbstractParty>
) : ContractState {
    enum class SettlementMethod {
        CLRG, INDA, INGA, COVE, CLRG
    }
    
    enum class ClearingSystem {
        CHIPS, FEDWIRE, TARGET2, CHAPS, EBA_STEP2
    }
    
    enum class PaymentStatus {
        PENDING, ACCEPTED, REJECTED, COMPLETED, RETURNED, CANCELLED
    }
    
    data class PaymentTypeInformation(
        val categoryPurpose: String,
        val localInstrument: String?,
        val serviceLevel: String?
    )
    
    data class BankAgent(
        val financialInstitutionId: String,
        val name: String,
        val address: String?,
        val country: String?
    )
    
    data class Account(
        val identification: String,
        val schemeName: String,
        val name: String?,
        val type: String?
    )
    
    data class RegulatoryReporting(
        val type: String,
        val date: Instant,
        val code: String,
        val amount: BigDecimal?,
        val information: String?
    )
}

@BelongsToContract(ISO20022Contract::class)
data class PaymentStatusReportState(
    val reportId: String,
    val originalInstructionId: String,
    val originalMessageId: String,
    val status: PaymentInstructionState.PaymentStatus,
    val statusReason: String?,
    val statusDateTime: Instant,
    val originalCreationDateTime: Instant,
    val originalInstructedAmount: BigDecimal,
    val originalInstructedCurrency: String,
    val debtor: Party,
    val creditor: Party,
    val instructingAgent: PaymentInstructionState.BankAgent,
    val instructedAgent: PaymentInstructionState.BankAgent,
    override val participants: List<AbstractParty>
) : ContractState

@BelongsToContract(ISO20022Contract::class)
data class PaymentReturnState(
    val returnId: String,
    val originalInstructionId: String,
    val originalMessageId: String,
    val returnReason: ReturnReason,
    val returnReasonInformation: String?,
    val returnDateTime: Instant,
    val originalCreationDateTime: Instant,
    val originalInstructedAmount: BigDecimal,
    val originalInstructedCurrency: String,
    val exchangeRate: BigDecimal?,
    val debtor: Party,
    val creditor: Party,
    val instructingAgent: PaymentInstructionState.BankAgent,
    val instructedAgent: PaymentInstructionState.BankAgent,
    override val participants: List<AbstractParty>
) : ContractState {
    enum class ReturnReason {
        AC01, AC02, AC03, AC04, AC05, AC06, AC07, AC08, AC09, AC10,
        AC11, AC12, AC13, AC14, AC15, AC16, AC17, AC18, AC19, AC20,
        AM01, AM02, AM03, AM04, AM05, AM06, AM07, AM08, AM09, AM10,
        BE01, BE02, BE03, BE04, BE05, BE06, BE07, BE08, BE09, BE10,
        CH01, CH02, CH03, CH04, CH05, CH06, CH07, CH08, CH09, CH10,
        CUSTOM
    }
}

class ISO20022Contract : Contract {
    companion object {
        const val ID = "com.cat3na.contracts.ISO20022Contract"
    }

    interface Commands : CommandData {
        // Payment Instruction Commands
        class CreatePaymentInstruction : Commands
        class UpdatePaymentStatus : Commands
        class CompletePayment : Commands
        class RejectPayment : Commands
        
        // Payment Status Report Commands
        class CreateStatusReport : Commands
        class UpdateStatusReport : Commands
        
        // Payment Return Commands
        class CreatePaymentReturn : Commands
        class UpdatePaymentReturn : Commands
    }

    override fun verify(tx: LedgerTransaction) {
        val commands = tx.commands.requireNoDuplicates()
        
        commands.forEach { command ->
            when (command.value) {
                is Commands.CreatePaymentInstruction -> verifyCreatePaymentInstruction(tx, command)
                is Commands.UpdatePaymentStatus -> verifyUpdatePaymentStatus(tx, command)
                is Commands.CompletePayment -> verifyCompletePayment(tx, command)
                is Commands.RejectPayment -> verifyRejectPayment(tx, command)
                is Commands.CreateStatusReport -> verifyCreateStatusReport(tx, command)
                is Commands.UpdateStatusReport -> verifyUpdateStatusReport(tx, command)
                is Commands.CreatePaymentReturn -> verifyCreatePaymentReturn(tx, command)
                is Commands.UpdatePaymentReturn -> verifyUpdatePaymentReturn(tx, command)
                else -> throw IllegalArgumentException("Unknown command: ${command.value}")
            }
        }
    }

    private fun verifyCreatePaymentInstruction(tx: LedgerTransaction, command: CommandWithParties<Commands.CreatePaymentInstruction>) {
        requireThat {
            "Payment instruction creation must have exactly one output" using (tx.outputs.size == 1)
            "Payment instruction creation must have no inputs" using (tx.inputs.isEmpty())
            
            val paymentState = tx.outputsOfType<PaymentInstructionState>().single()
            "Instruction ID must be unique and non-empty" using (paymentState.instructionId.isNotEmpty())
            "Message ID must be non-empty" using (paymentState.messageId.isNotEmpty())
            "Creation date time must be valid" using (paymentState.creationDateTime <= Instant.now())
            "Interbank settlement date must be in the future" using (paymentState.interbankSettlementDate > Instant.now())
            "Instructed amount must be positive" using (paymentState.instructedAmount > BigDecimal.ZERO)
            "Instructed currency must be valid ISO 4217 code" using (paymentState.instructedCurrency.length == 3)
            "Payment must be created in PENDING status" using (paymentState.status == PaymentInstructionState.PaymentStatus.PENDING)
            "Status date time must equal creation date time" using (paymentState.statusDateTime == paymentState.creationDateTime)
            
            "Debtor must be a required signer" using (command.signers.contains(paymentState.debtor.owningKey))
            "Instructing agent must be a required signer" using (command.signers.contains(paymentState.instructingAgent.financialInstitutionId))
        }
    }

    private fun verifyUpdatePaymentStatus(tx: LedgerTransaction, command: CommandWithParties<Commands.UpdatePaymentStatus>) {
        requireThat {
            "Payment status update must have exactly one input and one output" using (tx.inputs.size == 1 && tx.outputs.size == 1)
            
            val inputPayment = tx.inputsOfType<PaymentInstructionState>().single()
            val outputPayment = tx.outputsOfType<PaymentInstructionState>().single()
            
            "Instruction ID must remain the same" using (inputPayment.instructionId == outputPayment.instructionId)
            "Message ID must remain the same" using (inputPayment.messageId == outputPayment.messageId)
            "Status date time must be updated" using (outputPayment.statusDateTime > inputPayment.statusDateTime)
            "Status date time must be current" using (outputPayment.statusDateTime <= Instant.now())
            
            "Instructing agent must be a required signer" using (command.signers.contains(outputPayment.instructingAgent.financialInstitutionId))
        }
    }

    private fun verifyCompletePayment(tx: LedgerTransaction, command: CommandWithParties<Commands.CompletePayment>) {
        requireThat {
            "Payment completion must have exactly one input and one output" using (tx.inputs.size == 1 && tx.outputs.size == 1)
            
            val inputPayment = tx.inputsOfType<PaymentInstructionState>().single()
            val outputPayment = tx.outputsOfType<PaymentInstructionState>().single()
            
            "Payment must be in PENDING or ACCEPTED status to complete" using (
                inputPayment.status == PaymentInstructionState.PaymentStatus.PENDING ||
                inputPayment.status == PaymentInstructionState.PaymentStatus.ACCEPTED
            )
            "Payment must transition to COMPLETED status" using (outputPayment.status == PaymentInstructionState.PaymentStatus.COMPLETED)
            
            "Instructing agent must be a required signer" using (command.signers.contains(outputPayment.instructingAgent.financialInstitutionId))
            "Instructed agent must be a required signer" using (command.signers.contains(outputPayment.instructedAgent.financialInstitutionId))
        }
    }

    private fun verifyRejectPayment(tx: LedgerTransaction, command: CommandWithParties<Commands.RejectPayment>) {
        requireThat {
            "Payment rejection must have exactly one input and one output" using (tx.inputs.size == 1 && tx.outputs.size == 1)
            
            val inputPayment = tx.inputsOfType<PaymentInstructionState>().single()
            val outputPayment = tx.outputsOfType<PaymentInstructionState>().single()
            
            "Payment must be in PENDING status to reject" using (inputPayment.status == PaymentInstructionState.PaymentStatus.PENDING)
            "Payment must transition to REJECTED status" using (outputPayment.status == PaymentInstructionState.PaymentStatus.REJECTED)
            "Rejection must have a reason" using (outputPayment.statusReason != null && outputPayment.statusReason.isNotEmpty())
            
            "Instructing agent must be a required signer" using (command.signers.contains(outputPayment.instructingAgent.financialInstitutionId))
        }
    }

    private fun verifyCreateStatusReport(tx: LedgerTransaction, command: CommandWithParties<Commands.CreateStatusReport>) {
        requireThat {
            "Status report creation must have exactly one output" using (tx.outputs.size == 1)
            "Status report creation must have no inputs" using (tx.inputs.isEmpty())
            
            val statusReport = tx.outputsOfType<PaymentStatusReportState>().single()
            "Report ID must be unique and non-empty" using (statusReport.reportId.isNotEmpty())
            "Original instruction ID must be non-empty" using (statusReport.originalInstructionId.isNotEmpty())
            "Original message ID must be non-empty" using (statusReport.originalMessageId.isNotEmpty())
            "Status date time must be valid" using (statusReport.statusDateTime <= Instant.now())
            "Original creation date time must be valid" using (statusReport.originalCreationDateTime <= Instant.now())
            
            "Instructing agent must be a required signer" using (command.signers.contains(statusReport.instructingAgent.financialInstitutionId))
        }
    }

    private fun verifyUpdateStatusReport(tx: LedgerTransaction, command: CommandWithParties<Commands.UpdateStatusReport>) {
        requireThat {
            "Status report update must have exactly one input and one output" using (tx.inputs.size == 1 && tx.outputs.size == 1)
            
            val inputReport = tx.inputsOfType<PaymentStatusReportState>().single()
            val outputReport = tx.outputsOfType<PaymentStatusReportState>().single()
            
            "Report ID must remain the same" using (inputReport.reportId == outputReport.reportId)
            "Original instruction ID must remain the same" using (inputReport.originalInstructionId == outputReport.originalInstructionId)
            "Status date time must be updated" using (outputReport.statusDateTime > inputReport.statusDateTime)
            
            "Instructing agent must be a required signer" using (command.signers.contains(outputReport.instructingAgent.financialInstitutionId))
        }
    }

    private fun verifyCreatePaymentReturn(tx: LedgerTransaction, command: CommandWithParties<Commands.CreatePaymentReturn>) {
        requireThat {
            "Payment return creation must have exactly one output" using (tx.outputs.size == 1)
            "Payment return creation must have no inputs" using (tx.inputs.isEmpty())
            
            val paymentReturn = tx.outputsOfType<PaymentReturnState>().single()
            "Return ID must be unique and non-empty" using (paymentReturn.returnId.isNotEmpty())
            "Original instruction ID must be non-empty" using (paymentReturn.originalInstructionId.isNotEmpty())
            "Original message ID must be non-empty" using (paymentReturn.originalMessageId.isNotEmpty())
            "Return date time must be valid" using (paymentReturn.returnDateTime <= Instant.now())
            "Original creation date time must be valid" using (paymentReturn.originalCreationDateTime <= Instant.now())
            "Original instructed amount must be positive" using (paymentReturn.originalInstructedAmount > BigDecimal.ZERO)
            "Original instructed currency must be valid ISO 4217 code" using (paymentReturn.originalInstructedCurrency.length == 3)
            
            "Instructing agent must be a required signer" using (command.signers.contains(paymentReturn.instructingAgent.financialInstitutionId))
        }
    }

    private fun verifyUpdatePaymentReturn(tx: LedgerTransaction, command: CommandWithParties<Commands.UpdatePaymentReturn>) {
        requireThat {
            "Payment return update must have exactly one input and one output" using (tx.inputs.size == 1 && tx.outputs.size == 1)
            
            val inputReturn = tx.inputsOfType<PaymentReturnState>().single()
            val outputReturn = tx.outputsOfType<PaymentReturnState>().single()
            
            "Return ID must remain the same" using (inputReturn.returnId == outputReturn.returnId)
            "Original instruction ID must remain the same" using (inputReturn.originalInstructionId == outputReturn.originalInstructionId)
            
            "Instructing agent must be a required signer" using (command.signers.contains(outputReturn.instructingAgent.financialInstitutionId))
        }
    }
} 