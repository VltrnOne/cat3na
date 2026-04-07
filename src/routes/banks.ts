import { Router, Request, Response } from 'express';
import { body, validationResult } from 'express-validator';
import mysql from 'mysql2/promise';
import { logger } from '../utils/logger';
import { AuthRequest } from '../middleware/authMiddleware';

const router = Router();

// Create a new bank
router.post('/', [
  body('bankName').trim().isLength({ min: 2, max: 255 }).withMessage('Bank name must be between 2 and 255 characters'),
  body('iso20022Compliant').optional().isBoolean().withMessage('ISO 20022 compliance must be a boolean'),
], async (req: AuthRequest, res: Response) => {
  let connection: any = null;
  
  try {
    // Check for validation errors
    const errors = validationResult(req);
    if (!errors.isEmpty()) {
      return res.status(400).json({
        success: false,
        errors: errors.array(),
      });
    }

    const { bankName, iso20022Compliant = true } = req.body;
    const userId = req.user?.id;

    if (!userId) {
      return res.status(401).json({
        success: false,
        error: 'User not authenticated',
      });
    }

    // Create database connection
    connection = await mysql.createConnection({
      host: process.env.DB_HOST || 'localhost',
      port: parseInt(process.env.DB_PORT || '3306'),
      user: process.env.DB_USER || 'root',
      password: process.env.DB_PASSWORD || '',
      database: process.env.DB_NAME || 'cat3na_db',
      ssl: {
        rejectUnauthorized: false
      }
    });

    // Insert new bank
    const [result] = await connection.execute(
      'INSERT INTO banks (owner_id, bank_name, iso_20022_compliant) VALUES (?, ?, ?)',
      [userId, bankName, iso20022Compliant]
    );

    logger.info(`New bank created: ${bankName} by user ${userId}`);

    res.status(201).json({
      success: true,
      message: 'Bank created successfully',
      data: {
        bank: {
          id: result.insertId,
          bankName,
          status: 'pending',
          iso20022Compliant,
          ownerId: userId,
        },
      },
    });
  } catch (error) {
    logger.error('Bank creation error:', error);
    res.status(500).json({
      success: false,
      error: 'Internal server error',
    });
  } finally {
    if (connection) {
      await connection.end();
    }
  }
});

// Get bank by ID
router.get('/:bankId', async (req: AuthRequest, res: Response) => {
  let connection: any = null;
  
  try {
    const { bankId } = req.params;
    const userId = req.user?.id;

    if (!userId) {
      return res.status(401).json({
        success: false,
        error: 'User not authenticated',
      });
    }

    // Create database connection
    connection = await mysql.createConnection({
      host: process.env.DB_HOST || 'localhost',
      port: parseInt(process.env.DB_PORT || '3306'),
      user: process.env.DB_USER || 'root',
      password: process.env.DB_PASSWORD || '',
      database: process.env.DB_NAME || 'cat3na_db',
      ssl: {
        rejectUnauthorized: false
      }
    });

    // Get bank details
    const [banks] = await connection.execute(
      `SELECT b.id, b.bank_name, b.status, b.iso_20022_compliant, b.created_at,
              u.full_name as owner_name, u.email as owner_email
       FROM banks b
       JOIN users u ON b.owner_id = u.id
       WHERE b.id = ? AND b.owner_id = ?`,
      [bankId, userId]
    );

    if (banks.length === 0) {
      return res.status(404).json({
        success: false,
        error: 'Bank not found',
      });
    }

    const bank = banks[0];

    res.status(200).json({
      success: true,
      data: {
        bank: {
          id: bank.id,
          bankName: bank.bank_name,
          status: bank.status,
          iso20022Compliant: bank.iso_20022_compliant,
          createdAt: bank.created_at,
          owner: {
            name: bank.owner_name,
            email: bank.owner_email,
          },
        },
      },
    });
  } catch (error) {
    logger.error('Bank retrieval error:', error);
    res.status(500).json({
      success: false,
      error: 'Internal server error',
    });
  } finally {
    if (connection) {
      await connection.end();
    }
  }
});

// Update bank
router.put('/:bankId', [
  body('bankName').optional().trim().isLength({ min: 2, max: 255 }).withMessage('Bank name must be between 2 and 255 characters'),
  body('status').optional().isIn(['active', 'inactive', 'pending']).withMessage('Status must be active, inactive, or pending'),
  body('iso20022Compliant').optional().isBoolean().withMessage('ISO 20022 compliance must be a boolean'),
], async (req: AuthRequest, res: Response) => {
  let connection: any = null;
  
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
    const { bankName, status, iso20022Compliant } = req.body;
    const userId = req.user?.id;

    if (!userId) {
      return res.status(401).json({
        success: false,
        error: 'User not authenticated',
      });
    }

    // Create database connection
    connection = await mysql.createConnection({
      host: process.env.DB_HOST || 'localhost',
      port: parseInt(process.env.DB_PORT || '3306'),
      user: process.env.DB_USER || 'root',
      password: process.env.DB_PASSWORD || '',
      database: process.env.DB_NAME || 'cat3na_db',
      ssl: {
        rejectUnauthorized: false
      }
    });

    // Check if bank exists and belongs to user
    const [existingBanks] = await connection.execute(
      'SELECT id FROM banks WHERE id = ? AND owner_id = ?',
      [bankId, userId]
    );

    if (existingBanks.length === 0) {
      return res.status(404).json({
        success: false,
        error: 'Bank not found',
      });
    }

    // Build update query dynamically
    const updateFields: string[] = [];
    const updateValues: any[] = [];

    if (bankName !== undefined) {
      updateFields.push('bank_name = ?');
      updateValues.push(bankName);
    }

    if (status !== undefined) {
      updateFields.push('status = ?');
      updateValues.push(status);
    }

    if (iso20022Compliant !== undefined) {
      updateFields.push('iso_20022_compliant = ?');
      updateValues.push(iso20022Compliant);
    }

    if (updateFields.length === 0) {
      return res.status(400).json({
        success: false,
        error: 'No fields to update',
      });
    }

    updateValues.push(bankId, userId);

    // Update bank
    await connection.execute(
      `UPDATE banks SET ${updateFields.join(', ')} WHERE id = ? AND owner_id = ?`,
      updateValues
    );

    logger.info(`Bank updated: ${bankId} by user ${userId}`);

    res.status(200).json({
      success: true,
      message: 'Bank updated successfully',
    });
  } catch (error) {
    logger.error('Bank update error:', error);
    res.status(500).json({
      success: false,
      error: 'Internal server error',
    });
  } finally {
    if (connection) {
      await connection.end();
    }
  }
});

// Get all banks for the authenticated user
router.get('/', async (req: AuthRequest, res: Response) => {
  let connection: any = null;
  
  try {
    const userId = req.user?.id;

    if (!userId) {
      return res.status(401).json({
        success: false,
        error: 'User not authenticated',
      });
    }

    // Create database connection
    connection = await mysql.createConnection({
      host: process.env.DB_HOST || 'localhost',
      port: parseInt(process.env.DB_PORT || '3306'),
      user: process.env.DB_USER || 'root',
      password: process.env.DB_PASSWORD || '',
      database: process.env.DB_NAME || 'cat3na_db',
      ssl: {
        rejectUnauthorized: false
      }
    });

    // Get all banks for the user
    const [banks] = await connection.execute(
      `SELECT id, bank_name, status, iso_20022_compliant, created_at
       FROM banks
       WHERE owner_id = ?
       ORDER BY created_at DESC`,
      [userId]
    );

    res.status(200).json({
      success: true,
      data: {
        banks: banks.map(bank => ({
          id: bank.id,
          bankName: bank.bank_name,
          status: bank.status,
          iso20022Compliant: bank.iso_20022_compliant,
          createdAt: bank.created_at,
        })),
      },
    });
  } catch (error) {
    logger.error('Banks retrieval error:', error);
    res.status(500).json({
      success: false,
      error: 'Internal server error',
    });
  } finally {
    if (connection) {
      await connection.end();
    }
  }
});

export default router; 