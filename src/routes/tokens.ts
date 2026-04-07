import { Router, Request, Response } from 'express';
import { body, validationResult } from 'express-validator';
import { pool } from '../database/connection';
import { logger } from '../utils/logger';
import { AuthRequest } from '../middleware/authMiddleware';

const router = Router();

// Create a new token for a bank
router.post('/banks/:bankId/tokens', [
  body('name').trim().isLength({ min: 1, max: 255 }).withMessage('Token name is required'),
  body('symbol').trim().isLength({ min: 1, max: 10 }).withMessage('Token symbol must be between 1 and 10 characters'),
  body('totalSupply').isNumeric().withMessage('Total supply must be a number'),
  body('decimals').optional().isInt({ min: 0, max: 18 }).withMessage('Decimals must be between 0 and 18'),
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

    const { bankId } = req.params;
    const { name, symbol, totalSupply, decimals = 18 } = req.body;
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

    // Generate a mock contract address (in production, this would deploy an actual smart contract)
    const contractAddress = `0x${Math.random().toString(16).substr(2, 40)}`;

    // Insert new token
    const [result] = await pool.execute<any>(
      'INSERT INTO tokens (bank_id, name, symbol, total_supply, contract_address, decimals) VALUES (?, ?, ?, ?, ?, ?)',
      [bankId, name, symbol, totalSupply, contractAddress, decimals]
    );

    logger.info(`New token created: ${symbol} for bank ${bankId} by user ${userId}`);

    res.status(201).json({
      success: true,
      message: 'Token created successfully',
      data: {
        token: {
          id: result.insertId,
          name,
          symbol,
          totalSupply,
          contractAddress,
          decimals,
          bankId,
        },
      },
    });
  } catch (error) {
    logger.error('Token creation error:', error);
    res.status(500).json({
      success: false,
      error: 'Internal server error',
    });
  }
});

// Get token by ID
router.get('/:tokenId', async (req: AuthRequest, res: Response) => {
  try {
    const { tokenId } = req.params;
    const userId = req.user?.id;

    if (!userId) {
      return res.status(401).json({
        success: false,
        error: 'User not authenticated',
      });
    }

    // Get token details with bank ownership verification
    const [tokens] = await pool.execute<any[]>(
      `SELECT t.id, t.name, t.symbol, t.total_supply, t.contract_address, t.decimals, t.created_at,
              b.bank_name, b.status as bank_status
       FROM tokens t
       JOIN banks b ON t.bank_id = b.id
       WHERE t.id = ? AND b.owner_id = ?`,
      [tokenId, userId]
    );

    if (tokens.length === 0) {
      return res.status(404).json({
        success: false,
        error: 'Token not found',
      });
    }

    const token = tokens[0];

    res.status(200).json({
      success: true,
      data: {
        token: {
          id: token.id,
          name: token.name,
          symbol: token.symbol,
          totalSupply: token.total_supply,
          contractAddress: token.contract_address,
          decimals: token.decimals,
          createdAt: token.created_at,
          bank: {
            name: token.bank_name,
            status: token.bank_status,
          },
        },
      },
    });
  } catch (error) {
    logger.error('Token retrieval error:', error);
    res.status(500).json({
      success: false,
      error: 'Internal server error',
    });
  }
});

// Get all tokens for a bank
router.get('/banks/:bankId/tokens', async (req: AuthRequest, res: Response) => {
  try {
    const { bankId } = req.params;
    const userId = req.user?.id;

    if (!userId) {
      return res.status(401).json({
        success: false,
        error: 'User not authenticated',
      });
    }

    // Verify bank ownership and get tokens
    const [tokens] = await pool.execute<any[]>(
      `SELECT t.id, t.name, t.symbol, t.total_supply, t.contract_address, t.decimals, t.created_at
       FROM tokens t
       JOIN banks b ON t.bank_id = b.id
       WHERE b.id = ? AND b.owner_id = ?
       ORDER BY t.created_at DESC`,
      [bankId, userId]
    );

    res.status(200).json({
      success: true,
      data: {
        tokens: tokens.map(token => ({
          id: token.id,
          name: token.name,
          symbol: token.symbol,
          totalSupply: token.total_supply,
          contractAddress: token.contract_address,
          decimals: token.decimals,
          createdAt: token.created_at,
        })),
      },
    });
  } catch (error) {
    logger.error('Tokens retrieval error:', error);
    res.status(500).json({
      success: false,
      error: 'Internal server error',
    });
  }
});

export default router; 