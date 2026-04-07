import { Router, Request, Response } from 'express';
import { body, validationResult } from 'express-validator';
import { pool } from '../database/connection';
import { logger } from '../utils/logger';
import { AuthRequest } from '../middleware/authMiddleware';

const router = Router();

// Transfer tokens between wallets
router.post('/transfer', [
  body('fromWalletId').isInt().withMessage('From wallet ID must be an integer'),
  body('toWalletId').isInt().withMessage('To wallet ID must be an integer'),
  body('tokenId').isInt().withMessage('Token ID must be an integer'),
  body('amount').isNumeric().withMessage('Amount must be a number'),
  body('type').optional().isIn(['transfer', 'exchange', 'loan_disbursement', 'loan_repayment']).withMessage('Invalid transaction type'),
], async (req: AuthRequest, res: Response) => {
  try {
    // Check for validation errors
    const errors = validationResult(req);
    if (!errors.isEmpty()) {
      return res.status(400).json({
        success: false,
        errors: errors.array(),
      });
    }

    const { fromWalletId, toWalletId, tokenId, amount, type = 'transfer' } = req.body;
    const userId = req.user?.id;

    if (!userId) {
      return res.status(401).json({
        success: false,
        error: 'User not authenticated',
      });
    }

    // Verify wallet ownership
    const [fromWallets] = await pool.execute<any[]>(
      `SELECT w.id, w.wallet_address, b.owner_id, b.iso_20022_compliant
       FROM wallets w
       JOIN banks b ON w.bank_id = b.id
       WHERE w.id = ? AND b.owner_id = ?`,
      [fromWalletId, userId]
    );

    if (fromWallets.length === 0) {
      return res.status(404).json({
        success: false,
        error: 'From wallet not found or not owned by user',
      });
    }

    // Verify destination wallet exists
    const [toWallets] = await pool.execute<any[]>(
      `SELECT w.id, w.wallet_address, b.bank_name
       FROM wallets w
       JOIN banks b ON w.bank_id = b.id
       WHERE w.id = ?`,
      [toWalletId]
    );

    if (toWallets.length === 0) {
      return res.status(404).json({
        success: false,
        error: 'Destination wallet not found',
      });
    }

    // Verify token exists and belongs to user's bank
    const [tokens] = await pool.execute<any[]>(
      `SELECT t.id, t.name, t.symbol, b.owner_id
       FROM tokens t
       JOIN banks b ON t.bank_id = b.id
       WHERE t.id = ? AND b.owner_id = ?`,
      [tokenId, userId]
    );

    if (tokens.length === 0) {
      return res.status(404).json({
        success: false,
        error: 'Token not found or not owned by user',
      });
    }

    // Generate transaction hash (in production, this would be a real blockchain transaction)
    const transactionHash = `0x${Math.random().toString(16).substr(2, 64)}`;

    // Execute transaction in database
    const connection = await pool.getConnection();
    
    try {
      await connection.beginTransaction();
      
      const [result] = await connection.execute<any>(
        'INSERT INTO transactions (from_wallet_id, to_wallet_id, token_id, amount, type, status, transaction_hash) VALUES (?, ?, ?, ?, ?, ?, ?)',
        [fromWalletId, toWalletId, tokenId, amount, type, 'completed', transactionHash]
      );
      
      await connection.commit();

      logger.info(`Transaction completed: ${transactionHash} from wallet ${fromWalletId} to ${toWalletId}`);

      res.status(201).json({
        success: true,
        message: 'Transaction completed successfully',
        data: {
          transaction: {
            id: result.insertId,
            fromWalletId,
            toWalletId,
            tokenId,
            amount,
            type,
            status: 'completed',
            transactionHash,
            executedAt: new Date().toISOString(),
          },
        },
      });
    } catch (error) {
      await connection.rollback();
      throw error;
    } finally {
      connection.release();
    }
  } catch (error) {
    logger.error('Transaction error:', error);
    res.status(500).json({
      success: false,
      error: 'Internal server error',
    });
  }
});

// Get transaction history for a wallet
router.get('/wallet/:walletId/history', async (req: AuthRequest, res: Response) => {
  try {
    const { walletId } = req.params;
    const userId = req.user?.id;

    if (!userId) {
      return res.status(401).json({
        success: false,
        error: 'User not authenticated',
      });
    }

    // Verify wallet ownership
    const [wallets] = await pool.execute<any[]>(
      `SELECT w.id, w.wallet_address, b.owner_id
       FROM wallets w
       JOIN banks b ON w.bank_id = b.id
       WHERE w.id = ? AND b.owner_id = ?`,
      [walletId, userId]
    );

    if (wallets.length === 0) {
      return res.status(404).json({
        success: false,
        error: 'Wallet not found',
      });
    }

    // Get transaction history
    const [transactions] = await pool.execute<any[]>(
      `SELECT t.id, t.from_wallet_id, t.to_wallet_id, t.token_id, t.amount, t.type, t.status, t.transaction_hash, t.executed_at,
              tok.name as token_name, tok.symbol as token_symbol,
              from_w.wallet_address as from_address,
              to_w.wallet_address as to_address
       FROM transactions t
       JOIN tokens tok ON t.token_id = tok.id
       JOIN wallets from_w ON t.from_wallet_id = from_w.id
       JOIN wallets to_w ON t.to_wallet_id = to_w.id
       WHERE t.from_wallet_id = ? OR t.to_wallet_id = ?
       ORDER BY t.executed_at DESC
       LIMIT 50`,
      [walletId, walletId]
    );

    res.status(200).json({
      success: true,
      data: {
        transactions: transactions.map(tx => ({
          id: tx.id,
          fromWalletId: tx.from_wallet_id,
          toWalletId: tx.to_wallet_id,
          fromAddress: tx.from_address,
          toAddress: tx.to_address,
          tokenId: tx.token_id,
          tokenName: tx.token_name,
          tokenSymbol: tx.token_symbol,
          amount: tx.amount,
          type: tx.type,
          status: tx.status,
          transactionHash: tx.transaction_hash,
          executedAt: tx.executed_at,
        })),
      },
    });
  } catch (error) {
    logger.error('Transaction history error:', error);
    res.status(500).json({
      success: false,
      error: 'Internal server error',
    });
  }
});

// Get transaction by ID
router.get('/:transactionId', async (req: AuthRequest, res: Response) => {
  try {
    const { transactionId } = req.params;
    const userId = req.user?.id;

    if (!userId) {
      return res.status(401).json({
        success: false,
        error: 'User not authenticated',
      });
    }

    // Get transaction with ownership verification
    const [transactions] = await pool.execute<any[]>(
      `SELECT t.id, t.from_wallet_id, t.to_wallet_id, t.token_id, t.amount, t.type, t.status, t.transaction_hash, t.executed_at,
              tok.name as token_name, tok.symbol as token_symbol,
              from_w.wallet_address as from_address,
              to_w.wallet_address as to_address
       FROM transactions t
       JOIN tokens tok ON t.token_id = tok.id
       JOIN wallets from_w ON t.from_wallet_id = from_w.id
       JOIN wallets to_w ON t.to_wallet_id = to_w.id
       JOIN banks b ON from_w.bank_id = b.id
       WHERE t.id = ? AND b.owner_id = ?`,
      [transactionId, userId]
    );

    if (transactions.length === 0) {
      return res.status(404).json({
        success: false,
        error: 'Transaction not found',
      });
    }

    const transaction = transactions[0];

    res.status(200).json({
      success: true,
      data: {
        transaction: {
          id: transaction.id,
          fromWalletId: transaction.from_wallet_id,
          toWalletId: transaction.to_wallet_id,
          fromAddress: transaction.from_address,
          toAddress: transaction.to_address,
          tokenId: transaction.token_id,
          tokenName: transaction.token_name,
          tokenSymbol: transaction.token_symbol,
          amount: transaction.amount,
          type: transaction.type,
          status: transaction.status,
          transactionHash: transaction.transaction_hash,
          executedAt: transaction.executed_at,
        },
      },
    });
  } catch (error) {
    logger.error('Transaction retrieval error:', error);
    res.status(500).json({
      success: false,
      error: 'Internal server error',
    });
  }
});

export default router; 