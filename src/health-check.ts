import { testConnection } from './database/connection';

const healthCheck = async (): Promise<void> => {
  try {
    // Test database connection
    await testConnection();
    
    // Test basic server functionality
    const response = await fetch('http://localhost:3000/health');
    if (!response.ok) {
      throw new Error('Health check failed');
    }
    
    console.log('Health check passed');
    process.exit(0);
  } catch (error) {
    console.error('Health check failed:', error);
    process.exit(1);
  }
};

healthCheck(); 