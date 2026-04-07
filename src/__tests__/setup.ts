import dotenv from 'dotenv';

// Load test environment variables
dotenv.config({ path: '.env.test' });

// Mock database connection for tests
jest.mock('../database/connection', () => ({
  pool: {
    execute: jest.fn(),
    getConnection: jest.fn(),
  },
  testConnection: jest.fn(),
  executeQuery: jest.fn(),
  executeTransaction: jest.fn(),
}));

// Global test setup
beforeAll(async () => {
  // Setup test environment
});

afterAll(async () => {
  // Cleanup test environment
});

beforeEach(() => {
  // Reset mocks before each test
  jest.clearAllMocks();
}); 