import fs from 'fs';
import path from 'path';
import mysql from 'mysql2/promise';
import dotenv from 'dotenv';
import { logger } from '../utils/logger';

// Load environment variables
dotenv.config();

const runMigrations = async (): Promise<void> => {
  let connection: any = null;
  
  try {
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

    logger.info('✅ Database connection established successfully');

    // Read tables schema file
    const tablesSchemaPath = path.join(__dirname, 'schema-tables.sql');
    let tablesSchema = fs.readFileSync(tablesSchemaPath, 'utf8');
    // Remove comment lines and blank lines
    tablesSchema = tablesSchema.split('\n').filter(line => !line.trim().startsWith('--') && line.trim() !== '').join('\n');
    // Split on semicolons
    const tableStatements = tablesSchema.split(';').map(stmt => stmt.trim()).filter(stmt => stmt.length > 0);

    // Read indexes schema file
    const indexesSchemaPath = path.join(__dirname, 'schema-indexes.sql');
    let indexesSchema = fs.readFileSync(indexesSchemaPath, 'utf8');
    indexesSchema = indexesSchema.split('\n').filter(line => !line.trim().startsWith('--') && line.trim() !== '').join('\n');
    const indexStatements = indexesSchema.split(';').map(stmt => stmt.trim()).filter(stmt => stmt.length > 0);

    logger.info(`📋 Found ${tableStatements.length} table statements`);
    logger.info(`📋 Found ${indexStatements.length} index statements`);

    // Execute table creation statements first
    logger.info('📋 Creating tables...');
    for (const statement of tableStatements) {
      if (statement.trim()) {
        try {
          await connection.execute(statement);
          logger.info(`✅ Created table: ${statement.substring(0, 50)}...`);
        } catch (error) {
          // Ignore "table already exists" errors
          if ((error as any).code === 'ER_TABLE_EXISTS_ERROR') {
            logger.info(`ℹ️  Table already exists: ${statement.substring(0, 50)}...`);
          } else {
            throw error;
          }
        }
      }
    }

    // Execute index creation statements
    logger.info('📋 Creating indexes...');
    for (const statement of indexStatements) {
      if (statement.trim()) {
        try {
          await connection.execute(statement);
          logger.info(`✅ Created index: ${statement.substring(0, 50)}...`);
        } catch (error) {
          // Ignore "index already exists" errors
          if ((error as any).code === 'ER_DUP_KEYNAME') {
            logger.info(`ℹ️  Index already exists: ${statement.substring(0, 50)}...`);
          } else {
            throw error;
          }
        }
      }
    }

    logger.info('🎉 Database migration completed successfully!');
  } catch (error) {
    logger.error('❌ Database migration failed:', error);
    throw error;
  } finally {
    if (connection) {
      await connection.end();
    }
  }
};

// Run migrations if this file is executed directly
if (require.main === module) {
  runMigrations()
    .then(() => {
      logger.info('Migration completed successfully');
      process.exit(0);
    })
    .catch((error) => {
      logger.error('Migration failed:', error);
      process.exit(1);
    });
}

export default runMigrations; 