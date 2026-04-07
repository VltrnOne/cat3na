import { Router, Request, Response } from 'express';
import { body, validationResult } from 'express-validator';
import { pool } from '../database/connection';
import { logger } from '../utils/logger';
import { AuthRequest } from '../middleware/authMiddleware';
import crypto from 'crypto';

const router = Router();

// Create a new wallet for a bank
router.post('/banks/:bankId/wallets', async (req: AuthRequest, res: Response) => {
  try {
    const { bankId } = req.params;
    const userId = req.user?.id;

    if (!userId) {
      return res.status(401).json({
        success: false,
        error: 'User not authenticated',
      });
    }

    // Verify bank ownership
    const [banks] = await pool.execute<any[]>(
      'SELECT id FROM banks WHERE id = ? AND owner_id = ?',
      [bankId, userId]
    );

    if (banks.length === 0) {
      return res.status(404).json({
        success: false,
        error: 'Bank not found',
      });
    }

    // Generate wallet address and private key (in production, use proper cryptographic methods)
    const walletAddress = `0x${crypto.randomBytes(20).toString('hex')}`;
    const privateKey = crypto.randomBytes(32).toString('hex');
    
    // Encrypt private key (in production, use proper encryption)
    const encryptedPrivateKey = Buffer.from(privateKey).toString('base64');

    // Insert new wallet
    const [result] = await pool.execute<any>(
      'INSERT INTO wallets (bank_id, wallet_address, private_key_encrypted) VALUES (?, ?, ?)',
      [bankId, walletAddress, encryptedPrivateKey]
    );

    logger.info(`New wallet created: ${walletAddress} for bank ${bankId} by user ${userId}`);

    res.status(201).json({
      success: true,
      message: 'Wallet created successfully',
      data: {
        wallet: {
          id: result.insertId,
          walletAddress,
          bankId,
        },
      },
    });
  } catch (error) {
    logger.error('Wallet creation error:', error);
    res.status(500).json({
      success: false,
      error: 'Internal server error',
    });
  }
});

// Get user's custodial wallets (Task 1.2)
router.get('/user/wallets', async (req: AuthRequest, res: Response) => {
  try {
    const userId = req.user?.id;

    if (!userId) {
      return res.status(401).json({
        success: false,
        error: 'User not authenticated',
      });
    }

    // Get all wallets for the user across all banks
    const [wallets] = await pool.execute<any[]>(
      `SELECT w.id, w.wallet_address, w.created_at,
              b.bank_name, b.id as bank_id, b.status as bank_status
       FROM wallets w
       JOIN banks b ON w.bank_id = b.id
       WHERE b.status = 'active'
       ORDER BY w.created_at DESC`
    );

    res.status(200).json({
      success: true,
      data: {
        wallets: wallets.map(wallet => ({
          id: wallet.id,
          walletAddress: wallet.wallet_address,
          bankName: wallet.bank_name,
          bankId: wallet.bank_id,
          bankStatus: wallet.bank_status,
          createdAt: wallet.created_at,
        })),
      },
    });
  } catch (error) {
    logger.error('User wallets retrieval error:', error);
    res.status(500).json({
      success: false,
      error: 'Internal server error',
    });
  }
});

// Get user's custodial wallet by ID
router.get('/user/wallets/:walletId', async (req: AuthRequest, res: Response) => {
  try {
    const { walletId } = req.params;
    const userId = req.user?.id;

    if (!userId) {
      return res.status(401).json({
        success: false,
        error: 'User not authenticated',
      });
    }

    // Get wallet details
    const [wallets] = await pool.execute<any[]>(
      `SELECT w.id, w.wallet_address, w.created_at,
              b.bank_name, b.id as bank_id, b.status as bank_status
       FROM wallets w
       JOIN banks b ON w.bank_id = b.id
       WHERE w.id = ? AND b.status = 'active'`,
      [walletId]
    );

    if (wallets.length === 0) {
      return res.status(404).json({
        success: false,
        error: 'Wallet not found',
      });
    }

    const wallet = wallets[0];

    res.status(200).json({
      success: true,
      data: {
        wallet: {
          id: wallet.id,
          walletAddress: wallet.wallet_address,
          bankName: wallet.bank_name,
          bankId: wallet.bank_id,
          bankStatus: wallet.bank_status,
          createdAt: wallet.created_at,
        },
      },
    });
  } catch (error) {
    logger.error('User wallet retrieval error:', error);
    res.status(500).json({
      success: false,
      error: 'Internal server error',
    });
  }
});

// Get wallet balance
router.get('/:walletId/balance', async (req: AuthRequest, res: Response) => {
  try {
    const { walletId } = req.params;
    const userId = req.user?.id;

    if (!userId) {
      return res.status(401).json({
        success: false,
        error: 'User not authenticated',
      });
    }

    // Get wallet with ownership verification
    const [wallets] = await pool.execute<any[]>(
      `SELECT w.id, w.wallet_address, b.bank_name, b.id as bank_id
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

    const wallet = wallets[0];

    // Get all tokens for this bank
    const [tokens] = await pool.execute<any[]>(
      'SELECT id, name, symbol, total_supply, contract_address FROM tokens WHERE bank_id = ?',
      [wallet.bank_id]
    );

    // Calculate balances (in production, this would query the blockchain)
    const balances = tokens.map(token => ({
      tokenId: token.id,
      tokenName: token.name,
      tokenSymbol: token.symbol,
      contractAddress: token.contract_address,
      balance: '0', // Mock balance - in production, query blockchain
      totalSupply: token.total_supply,
    }));

    res.status(200).json({
      success: true,
      data: {
        wallet: {
          id: wallet.id,
          walletAddress: wallet.wallet_address,
          bankName: wallet.bank_name,
        },
        balances,
      },
    });
  } catch (error) {
    logger.error('Wallet balance retrieval error:', error);
    res.status(500).json({
      success: false,
      error: 'Internal server error',
    });
  }
});

// Get all wallets for a bank
router.get('/banks/:bankId/wallets', async (req: AuthRequest, res: Response) => {
  try {
    const { bankId } = req.params;
    const userId = req.user?.id;

    if (!userId) {
      return res.status(401).json({
        success: false,
        error: 'User not authenticated',
      });
    }

    // Verify bank ownership and get wallets
    const [wallets] = await pool.execute<any[]>(
      `SELECT w.id, w.wallet_address, w.created_at
       FROM wallets w
       JOIN banks b ON w.bank_id = b.id
       WHERE b.id = ? AND b.owner_id = ?
       ORDER BY w.created_at DESC`,
      [bankId, userId]
    );

    res.status(200).json({
      success: true,
      data: {
        wallets: wallets.map(wallet => ({
          id: wallet.id,
          walletAddress: wallet.wallet_address,
          createdAt: wallet.created_at,
        })),
      },
    });
  } catch (error) {
    logger.error('Wallets retrieval error:', error);
    res.status(500).json({
      success: false,
      error: 'Internal server error',
    });
  }
});

export default router; 