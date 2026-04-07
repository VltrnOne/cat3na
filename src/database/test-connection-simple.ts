import dotenv from 'dotenv';
import mysql from 'mysql2/promise';
import { logger } from '../utils/logger';

// Load environment variables
dotenv.config();

const testSimpleConnection = async (): Promise<void> => {
  try {
    logger.info('🔍 Testing simple database connection...');
    
    const config = {
      host: process.env.DB_HOST || 'localhost',
      port: parseInt(process.env.DB_PORT || '3306'),
      user: process.env.DB_USER || 'root',
      password: process.env.DB_PASSWORD || '',
      ssl: {
        rejectUnauthorized: false
      }
    };
    
    logger.info('Connection config:', {
      host: config.host,
      port: config.port,
      user: config.user,
      // Don't log password
    });
    
    const connection = await mysql.createConnection(config);
    logger.info('✅ Basic connection successful!');
    
    // Try to list databases
    const [rows] = await connection.execute('SHOW DATABASES');
    logger.info('Available databases:', rows);
    
    await connection.end();
  } catch (error) {
    logger.error('❌ Connection failed:', error);
  }
};

testSimpleConnection(); 