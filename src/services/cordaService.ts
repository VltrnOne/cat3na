import { logger } from '../utils/logger';
import axios from 'axios';

/**
 * Cat3na Corda Service - API Gateway Integration
 * 
 * This service handles communication between the Node.js API Gateway and the Corda network.
 * It provides methods to trigger Corda flows and query on-chain states.
 * 
 * Key Features:
 * - Flow triggering for bank, wallet, and token operations
 * - State querying for on-chain data
 * - Error handling and logging
 * - Transaction status tracking
 */

export interface CordaConfig {
  nodeUrl: string;
  username: string;
  password: string;
  timeout: number;
}

export interface BankFlowRequest {
  bankId: string;
  bankName: string;
  iso20022Compliant?: boolean;
}

export interface WalletFlowRequest {
  walletId: string;
  bankId: string;
  walletAddress: string;
  walletType?: 'CUSTODIAL' | 'NON_CUSTODIAL' | 'INSTITUTIONAL';
}

export interface TokenFlowRequest {
  tokenId: string;
  bankId: string;
  name: string;
  symbol: string;
  totalSupply: number;
  decimals?: number;
  contractAddress: string;
  tokenType?: 'UTILITY' | 'SECURITY' | 'ASSET_BACKED' | 'STABLECOIN';
  complianceRules?: any[];
}

export interface PaymentFlowRequest {
  instructionId: string;
  messageId: string;
  interbankSettlementDate: string;
  settlementMethod: string;
  clearingSystem: string;
  instructedAmount: number;
  instructedCurrency: string;
  debtor: {
    name: string;
    account: string;
    agent: {
      financialInstitutionId: string;
      name: string;
    };
  };
  creditor: {
    name: string;
    account: string;
    agent: {
      financialInstitutionId: string;
      name: string;
    };
  };
}

export class CordaService {
  private config: CordaConfig;
  private authToken: string | null = null;

  constructor(config: CordaConfig) {
    this.config = config;
  }

  /**
   * Authenticate with the Corda node
   */
  private async authenticate(): Promise<void> {
    try {
      const response = await axios.post(`${this.config.nodeUrl}/api/auth/login`, {
        username: this.config.username,
        password: this.config.password
      }, {
        timeout: this.config.timeout
      });

      this.authToken = (response.data as any).token;
      logger.info('Successfully authenticated with Corda node');
    } catch (error) {
      logger.error('Corda authentication failed:', error);
      throw new Error('Failed to authenticate with Corda node');
    }
  }

  /**
   * Get authentication headers
   */
  private getAuthHeaders(): Record<string, string> {
    if (!this.authToken) {
      throw new Error('Not authenticated with Corda node');
    }
    return {
      'Authorization': `Bearer ${this.authToken}`,
      'Content-Type': 'application/json'
    };
  }

  /**
   * Trigger a Corda flow
   */
  private async triggerFlow(flowName: string, parameters: any): Promise<any> {
    try {
      if (!this.authToken) {
        await this.authenticate();
      }

      const response = await axios.post(`${this.config.nodeUrl}/api/flows/trigger`, {
        flowName,
        parameters
      }, {
        headers: this.getAuthHeaders(),
        timeout: this.config.timeout
      });

      logger.info(`Successfully triggered Corda flow: ${flowName}`);
      return response.data;
    } catch (error) {
      logger.error(`Failed to trigger Corda flow ${flowName}:`, error);
      throw new Error(`Failed to trigger Corda flow: ${flowName}`);
    }
  }

  /**
   * Query Corda states
   */
  private async queryStates(stateType: string, query?: any): Promise<any[]> {
    try {
      if (!this.authToken) {
        await this.authenticate();
      }

      const response = await axios.get(`${this.config.nodeUrl}/api/states/${stateType}`, {
        headers: this.getAuthHeaders(),
        params: query,
        timeout: this.config.timeout
      });

      logger.info(`Successfully queried Corda states: ${stateType}`);
      return response.data as any[];
    } catch (error) {
      logger.error(`Failed to query Corda states ${stateType}:`, error);
      throw new Error(`Failed to query Corda states: ${stateType}`);
    }
  }

  // ============================================================================
  // BANK MANAGEMENT METHODS
  // ============================================================================

  /**
   * Create a bank on the Corda network
   */
  async createBank(request: BankFlowRequest): Promise<any> {
    const parameters = {
      bankId: request.bankId,
      bankName: request.bankName,
      iso20022Compliant: request.iso20022Compliant ?? true
    };

    return await this.triggerFlow('CreateBankFlow', parameters);
  }

  /**
   * Activate a bank on the Corda network
   */
  async activateBank(bankId: string): Promise<any> {
    const parameters = {
      bankId
    };

    return await this.triggerFlow('ActivateBankFlow', parameters);
  }

  /**
   * Deactivate a bank on the Corda network
   */
  async deactivateBank(bankId: string): Promise<any> {
    const parameters = {
      bankId
    };

    return await this.triggerFlow('DeactivateBankFlow', parameters);
  }

  /**
   * Query banks from the Corda network
   */
  async queryBanks(): Promise<any[]> {
    return await this.queryStates('BankState');
  }

  // ============================================================================
  // WALLET MANAGEMENT METHODS
  // ============================================================================

  /**
   * Create a wallet on the Corda network
   */
  async createWallet(request: WalletFlowRequest): Promise<any> {
    const parameters = {
      walletId: request.walletId,
      bankId: request.bankId,
      walletAddress: request.walletAddress,
      walletType: request.walletType ?? 'CUSTODIAL'
    };

    return await this.triggerFlow('CreateWalletFlow', parameters);
  }

  /**
   * Freeze a wallet on the Corda network
   */
  async freezeWallet(walletId: string): Promise<any> {
    const parameters = {
      walletId
    };

    return await this.triggerFlow('FreezeWalletFlow', parameters);
  }

  /**
   * Close a wallet on the Corda network
   */
  async closeWallet(walletId: string): Promise<any> {
    const parameters = {
      walletId
    };

    return await this.triggerFlow('CloseWalletFlow', parameters);
  }

  /**
   * Query wallets from the Corda network
   */
  async queryWallets(): Promise<any[]> {
    return await this.queryStates('WalletState');
  }

  // ============================================================================
  // TOKEN MANAGEMENT METHODS
  // ============================================================================

  /**
   * Issue a token on the Corda network
   */
  async issueToken(request: TokenFlowRequest): Promise<any> {
    const parameters = {
      tokenId: request.tokenId,
      bankId: request.bankId,
      name: request.name,
      symbol: request.symbol,
      totalSupply: request.totalSupply,
      decimals: request.decimals ?? 18,
      contractAddress: request.contractAddress,
      tokenType: request.tokenType ?? 'UTILITY',
      complianceRules: request.complianceRules ?? []
    };

    return await this.triggerFlow('IssueTokenFlow', parameters);
  }

  /**
   * Burn tokens on the Corda network
   */
  async burnToken(tokenId: string, burnAmount: number): Promise<any> {
    const parameters = {
      tokenId,
      burnAmount
    };

    return await this.triggerFlow('BurnTokenFlow', parameters);
  }

  /**
   * Query tokens from the Corda network
   */
  async queryTokens(): Promise<any[]> {
    return await this.queryStates('TokenState');
  }

  // ============================================================================
  // ISO 20022 PAYMENT METHODS
  // ============================================================================

  /**
   * Create a payment instruction (pacs.008)
   */
  async createPaymentInstruction(request: PaymentFlowRequest): Promise<any> {
    const parameters = {
      instructionId: request.instructionId,
      messageId: request.messageId,
      interbankSettlementDate: request.interbankSettlementDate,
      settlementMethod: request.settlementMethod,
      clearingSystem: request.clearingSystem,
      instructedAmount: request.instructedAmount,
      instructedCurrency: request.instructedCurrency,
      debtor: request.debtor,
      creditor: request.creditor
    };

    return await this.triggerFlow('CreatePaymentInstructionFlow', parameters);
  }

  /**
   * Complete a payment
   */
  async completePayment(instructionId: string): Promise<any> {
    const parameters = {
      instructionId
    };

    return await this.triggerFlow('CompletePaymentFlow', parameters);
  }

  /**
   * Reject a payment
   */
  async rejectPayment(instructionId: string, reason: string): Promise<any> {
    const parameters = {
      instructionId,
      reason
    };

    return await this.triggerFlow('RejectPaymentFlow', parameters);
  }

  /**
   * Query payment instructions from the Corda network
   */
  async queryPaymentInstructions(): Promise<any[]> {
    return await this.queryStates('PaymentInstructionState');
  }

  // ============================================================================
  // HEALTH CHECK METHODS
  // ============================================================================

  /**
   * Check if the Corda node is healthy
   */
  async healthCheck(): Promise<boolean> {
    try {
      const response = await axios.get(`${this.config.nodeUrl}/api/health`, {
        timeout: this.config.timeout
      });
      return response.status === 200;
    } catch (error) {
      logger.error('Corda health check failed:', error);
      return false;
    }
  }

  /**
   * Get Corda node information
   */
  async getNodeInfo(): Promise<any> {
    try {
      if (!this.authToken) {
        await this.authenticate();
      }

      const response = await axios.get(`${this.config.nodeUrl}/api/node/info`, {
        headers: this.getAuthHeaders(),
        timeout: this.config.timeout
      });

      return response.data;
    } catch (error) {
      logger.error('Failed to get Corda node info:', error);
      throw new Error('Failed to get Corda node info');
    }
  }
}

// Create a singleton instance
const cordaConfig: CordaConfig = {
  nodeUrl: process.env['CORDA_NODE_URL'] || 'http://localhost:10009',
  username: process.env['CORDA_USERNAME'] || 'admin',
  password: process.env['CORDA_PASSWORD'] || 'admin',
  timeout: parseInt(process.env['CORDA_TIMEOUT'] || '30000')
};

export const cordaService = new CordaService(cordaConfig); 