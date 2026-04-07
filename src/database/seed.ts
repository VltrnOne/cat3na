import bcrypt from 'bcryptjs';
import mysql from 'mysql2/promise';
import dotenv from 'dotenv';
import { logger } from '../utils/logger';

// Load environment variables
dotenv.config();

const seedDatabase = async (): Promise<void> => {
  let connection: any = null;
  
  try {
    logger.info('🌱 Starting database seeding...');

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

    // Create sample user
    const passwordHash = await bcrypt.hash('password123', 12);
    const [userResult] = await connection.execute(
      'INSERT INTO users (full_name, email, password_hash) VALUES (?, ?, ?)',
      ['John Doe', 'john@cat3na.com', passwordHash]
    );
    const userId = userResult.insertId;
    logger.info(`✅ Created user: John Doe (${userId})`);

    // Create sample bank
    const [bankResult] = await connection.execute(
      'INSERT INTO banks (owner_id, bank_name, status, iso_20022_compliant) VALUES (?, ?, ?, ?)',
      [userId, 'Cat3na Digital Bank', 'active', true]
    );
    const bankId = bankResult.insertId;
    logger.info(`✅ Created bank: Cat3na Digital Bank (${bankId})`);

    // Create sample tokens
    const tokens = [
      {
        name: 'Cat3na USD',
        symbol: 'CUSD',
        totalSupply: '1000000000',
        decimals: 6,
      },
      {
        name: 'Cat3na Euro',
        symbol: 'CEUR',
        totalSupply: '500000000',
        decimals: 6,
      },
      {
        name: 'Cat3na Gold',
        symbol: 'CGOLD',
        totalSupply: '1000000',
        decimals: 8,
      },
    ];

    for (const token of tokens) {
      const contractAddress = `0x${Math.random().toString(16).substr(2, 40)}`;
      const [tokenResult] = await connection.execute(
        'INSERT INTO tokens (bank_id, name, symbol, total_supply, contract_address, decimals) VALUES (?, ?, ?, ?, ?, ?)',
        [bankId, token.name, token.symbol, token.totalSupply, contractAddress, token.decimals]
      );
      logger.info(`✅ Created token: ${token.symbol} (${tokenResult.insertId})`);
    }

    // Create sample wallets
    const wallets = [];
    for (let i = 0; i < 3; i++) {
      const walletAddress = `0x${Math.random().toString(16).substr(2, 40)}`;
      const privateKey = Math.random().toString(16).substr(2, 64);
      const encryptedPrivateKey = Buffer.from(privateKey).toString('base64');
      
      const [walletResult] = await connection.execute(
        'INSERT INTO wallets (bank_id, wallet_address, private_key_encrypted) VALUES (?, ?, ?)',
        [bankId, walletAddress, encryptedPrivateKey]
      );
      wallets.push(walletResult.insertId);
      logger.info(`✅ Created wallet: ${walletAddress} (${walletResult.insertId})`);
    }

    // Create sample transactions
    const [tokenIds] = await connection.execute(
      'SELECT id FROM tokens WHERE bank_id = ?',
      [bankId]
    );

    if (tokenIds.length > 0 && wallets.length >= 2) {
      const sampleTransactions = [
        {
          fromWalletId: wallets[0],
          toWalletId: wallets[1],
          tokenId: tokenIds[0].id,
          amount: '1000.00',
          type: 'transfer',
        },
        {
          fromWalletId: wallets[1],
          toWalletId: wallets[2],
          tokenId: tokenIds[1].id,
          amount: '500.00',
          type: 'exchange',
        },
      ];

      for (const tx of sampleTransactions) {
        const transactionHash = `0x${Math.random().toString(16).substr(2, 64)}`;
        await connection.execute(
          'INSERT INTO transactions (from_wallet_id, to_wallet_id, token_id, amount, type, status, transaction_hash) VALUES (?, ?, ?, ?, ?, ?, ?)',
          [tx.fromWalletId, tx.toWalletId, tx.tokenId, tx.amount, tx.type, 'completed', transactionHash]
        );
        logger.info(`✅ Created transaction: ${transactionHash}`);
      }
    }

    logger.info('🎉 Database seeding completed successfully!');
    logger.info('📋 Sample data created:');
    logger.info(`   - User: john@cat3na.com (password: password123)`);
    logger.info(`   - Bank: Cat3na Digital Bank`);
    logger.info(`   - Tokens: CUSD, CEUR, CGOLD`);
    logger.info(`   - Wallets: 3 sample wallets`);
    logger.info(`   - Transactions: 2 sample transactions`);

  } catch (error) {
    logger.error('❌ Database seeding failed:', error);
    throw error;
  } finally {
    if (connection) {
      await connection.end();
    }
  }
};

// Run seeding if this file is executed directly
if (require.main === module) {
  seedDatabase()
    .then(() => {
      logger.info('Seeding completed successfully');
      process.exit(0);
    })
    .catch((error) => {
      logger.error('Seeding failed:', error);
      process.exit(1);
    });
}

export default seedDatabase; 