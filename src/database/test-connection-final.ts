import dotenv from 'dotenv';
import mysql from 'mysql2/promise';
import { logger } from '../utils/logger';

// Load environment variables
dotenv.config();

const testFinalConnection = async (): Promise<void> => {
  try {
    logger.info('🔍 Testing final database connection...');
    
    const config = {
      host: process.env.DB_HOST || 'localhost',
      port: parseInt(process.env.DB_PORT || '3306'),
      user: process.env.DB_USER || 'root',
      password: process.env.DB_PASSWORD || '',
      database: process.env.DB_NAME || 'cat3na_db',
      ssl: {
        rejectUnauthorized: false
      }
    };
    
    logger.info('Connection config:', {
      host: config.host,
      port: config.port,
      user: config.user,
      database: config.database,
      // Don't log password
    });
    
    const connection = await mysql.createConnection(config);
    logger.info('✅ Database connection established successfully!');
    
    // Test a simple query
    const [rows] = await connection.execute('SELECT 1 as test');
    logger.info('✅ Database query test successful:', rows);
    
    await connection.end();
    logger.info('🎉 All database tests passed!');
  } catch (error) {
    logger.error('❌ Connection failed:', error);
    process.exit(1);
  }
};

testFinalConnection(); 