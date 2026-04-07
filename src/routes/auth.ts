import { Router, Request, Response } from 'express';
import bcrypt from 'bcryptjs';
import jwt from 'jsonwebtoken';
import { body, validationResult } from 'express-validator';
import { pool } from '../database/connection';
import { logger } from '../utils/logger';
import { Secret } from 'jsonwebtoken';
import crypto from 'crypto';

const router = Router();

// Register user
router.post('/register', [
  body('fullName').trim().isLength({ min: 2, max: 255 }).withMessage('Full name must be between 2 and 255 characters'),
  body('email').isEmail().normalizeEmail().withMessage('Must be a valid email address'),
  body('password').isLength({ min: 8 }).withMessage('Password must be at least 8 characters long'),
], async (req: Request, res: Response) => {
  try {
    // Check for validation errors
    const errors = validationResult(req);
    if (!errors.isEmpty()) {
      return res.status(400).json({
        success: false,
        errors: errors.array(),
      });
    }

    const { fullName, email, password } = req.body;

    // Check if user already exists
    const [existingUsers] = await pool.execute<any[]>(
      'SELECT id FROM users WHERE email = ?',
      [email]
    );

    if (existingUsers.length > 0) {
      return res.status(400).json({
        success: false,
        error: 'User with this email already exists',
      });
    }

    // Hash password
    const saltRounds = parseInt(process.env['BCRYPT_ROUNDS'] || '12');
    const passwordHash = await bcrypt.hash(password, saltRounds);

    // Insert new user
    const [result] = await pool.execute<any>(
      'INSERT INTO users (full_name, email, password_hash) VALUES (?, ?, ?)',
      [fullName, email, passwordHash]
    );

    // Generate JWT token
    const jwtSecret: Secret = process.env['JWT_SECRET'] || 'fallback-secret';
    const jwtExpiresIn: string = process.env['JWT_EXPIRES_IN'] || '24h';
    const token = jwt.sign(
      {
        id: result.insertId,
        email,
        fullName,
      },
      jwtSecret,
      { expiresIn: jwtExpiresIn } as any
    );

    logger.info(`New user registered: ${email}`);

    res.status(201).json({
      success: true,
      message: 'User registered successfully',
      data: {
        user: {
          id: result.insertId,
          fullName,
          email,
        },
        token,
      },
    });
  } catch (error) {
    logger.error('Registration error:', error);
    res.status(500).json({
      success: false,
      error: 'Internal server error',
    });
  }
});

// Custodial user registration for fans (Task 1.2)
router.post('/register/custodial', [
  body('fullName').trim().isLength({ min: 2, max: 255 }).withMessage('Full name must be between 2 and 255 characters'),
  body('email').isEmail().normalizeEmail().withMessage('Must be a valid email address'),
  body('password').isLength({ min: 8 }).withMessage('Password must be at least 8 characters long'),
  body('bankId').isInt().withMessage('Bank ID must be an integer'),
], async (req: Request, res: Response) => {
  try {
    // Check for validation errors
    const errors = validationResult(req);
    if (!errors.isEmpty()) {
      return res.status(400).json({
        success: false,
        errors: errors.array(),
      });
    }

    const { fullName, email, password, bankId } = req.body;

    // Check if user already exists
    const [existingUsers] = await pool.execute<any[]>(
      'SELECT id FROM users WHERE email = ?',
      [email]
    );

    if (existingUsers.length > 0) {
      return res.status(400).json({
        success: false,
        error: 'User with this email already exists',
      });
    }

    // Verify bank exists and is active
    const [banks] = await pool.execute<any[]>(
      'SELECT id, bank_name FROM banks WHERE id = ? AND status = "active"',
      [bankId]
    );

    if (banks.length === 0) {
      return res.status(404).json({
        success: false,
        error: 'Bank not found or not active',
      });
    }

    const bank = banks[0];

    // Hash password
    const saltRounds = parseInt(process.env['BCRYPT_ROUNDS'] || '12');
    const passwordHash = await bcrypt.hash(password, saltRounds);

    // Start transaction for user and wallet creation
    const connection = await pool.getConnection();
    
    try {
      await connection.beginTransaction();

      // Insert new user
      const [userResult] = await connection.execute<any>(
        'INSERT INTO users (full_name, email, password_hash) VALUES (?, ?, ?)',
        [fullName, email, passwordHash]
      );

      const userId = userResult.insertId;

      // Generate custodial wallet for the user
      const walletAddress = `0x${crypto.randomBytes(20).toString('hex')}`;
      const privateKey = crypto.randomBytes(32).toString('hex');
      const encryptedPrivateKey = Buffer.from(privateKey).toString('base64');

      // Insert custodial wallet
      const [walletResult] = await connection.execute<any>(
        'INSERT INTO wallets (bank_id, wallet_address, private_key_encrypted) VALUES (?, ?, ?)',
        [bankId, walletAddress, encryptedPrivateKey]
      );

      await connection.commit();

      // Generate JWT token
      const jwtSecret: Secret = process.env['JWT_SECRET'] || 'fallback-secret';
      const jwtExpiresIn: string = process.env['JWT_EXPIRES_IN'] || '24h';
      const token = jwt.sign(
        {
          id: userId,
          email,
          fullName,
        },
        jwtSecret,
        { expiresIn: jwtExpiresIn } as any
      );

      logger.info(`New custodial user registered: ${email} with wallet ${walletAddress} for bank ${bank.bank_name}`);

      res.status(201).json({
        success: true,
        message: 'Custodial account created successfully',
        data: {
          user: {
            id: userId,
            fullName,
            email,
          },
          wallet: {
            id: walletResult.insertId,
            walletAddress,
            bankName: bank.bank_name,
          },
          token,
        },
      });
    } catch (error) {
      await connection.rollback();
      throw error;
    } finally {
      connection.release();
    }
  } catch (error) {
    logger.error('Custodial registration error:', error);
    res.status(500).json({
      success: false,
      error: 'Internal server error',
    });
  }
});

// Login user
router.post('/login', [
  body('email').isEmail().normalizeEmail().withMessage('Must be a valid email address'),
  body('password').notEmpty().withMessage('Password is required'),
], async (req: Request, res: Response) => {
  try {
    // Check for validation errors
    const errors = validationResult(req);
    if (!errors.isEmpty()) {
      return res.status(400).json({
        success: false,
        errors: errors.array(),
      });
    }

    const { email, password } = req.body;

    // Find user by email
    const [users] = await pool.execute<any[]>(
      'SELECT id, full_name, email, password_hash FROM users WHERE email = ?',
      [email]
    );

    if (users.length === 0) {
      return res.status(401).json({
        success: false,
        error: 'Invalid credentials',
      });
    }

    const user = users[0];

    // Verify password
    const isPasswordValid = await bcrypt.compare(password, user.password_hash);
    if (!isPasswordValid) {
      return res.status(401).json({
        success: false,
        error: 'Invalid credentials',
      });
    }

    // Generate JWT token
    const jwtSecret: Secret = process.env['JWT_SECRET'] || 'fallback-secret';
    const jwtExpiresIn: string = process.env['JWT_EXPIRES_IN'] ? String(process.env['JWT_EXPIRES_IN']) : '24h';
    const token = jwt.sign(
      {
        id: user.id,
        email: user.email,
        fullName: user.full_name,
      },
      jwtSecret,
      { expiresIn: jwtExpiresIn } as any
    );

    logger.info(`User logged in: ${email}`);

    res.status(200).json({
      success: true,
      message: 'Login successful',
      data: {
        user: {
          id: user.id,
          fullName: user.full_name,
          email: user.email,
        },
        token,
      },
    });
  } catch (error) {
    logger.error('Login error:', error);
    res.status(500).json({
      success: false,
      error: 'Internal server error',
    });
  }
});

// Get current user profile
router.get('/profile', async (req: Request, res: Response) => {
  try {
    // This route should be protected by authMiddleware
    // For now, we'll return a placeholder
    res.status(200).json({
      success: true,
      message: 'Profile endpoint - requires authentication middleware',
    });
  } catch (error) {
    logger.error('Profile error:', error);
    res.status(500).json({
      success: false,
      error: 'Internal server error',
    });
  }
});

export default router; 