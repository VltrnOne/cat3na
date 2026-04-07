import dotenv from 'dotenv';
import { testConnection } from './connection';
import { logger } from '../utils/logger';

// Load environment variables
dotenv.config();

const testDatabaseConnection = async (): Promise<void> => {
  try {
    logger.info('🔍 Testing database connection...');
    logger.info(`Host: ${process.env.DB_HOST}`);
    logger.info(`Port: ${process.env.DB_PORT}`);
    logger.info(`Database: ${process.env.DB_NAME}`);
    logger.info(`User: ${process.env.DB_USER}`);
    
    await testConnection();
    logger.info('✅ Database connection test successful!');
  } catch (error) {
    logger.error('❌ Database connection test failed:', error);
    process.exit(1);
  } finally {
    process.exit(0);
  }
};

testDatabaseConnection(); 