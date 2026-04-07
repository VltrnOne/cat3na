import axios from 'axios';

// API Configuration
const API_BASE_URL = process.env.REACT_APP_API_URL || 'http://localhost:3000/api/v1';

// Create axios instance with default configuration
const api = axios.create({
  baseURL: API_BASE_URL,
  timeout: 10000,
  headers: {
    'Content-Type': 'application/json',
  },
});

// Request interceptor to add auth token
api.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('cat3na_token');
    if (token) {
      config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
  },
  (error) => {
    return Promise.reject(error);
  }
);

// Response interceptor to handle errors
api.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response?.status === 401) {
      // Token expired or invalid
      localStorage.removeItem('cat3na_token');
      localStorage.removeItem('cat3na_user');
      window.location.href = '/login';
    }
    return Promise.reject(error);
  }
);

// Authentication API
export const authAPI = {
  login: async (email, password) => {
    try {
      const response = await api.post('/auth/login', { email, password });
      return response.data;
    } catch (error) {
      throw new Error(error.response?.data?.message || 'Login failed');
    }
  },

  register: async (userData) => {
    try {
      const response = await api.post('/auth/register', userData);
      return response.data;
    } catch (error) {
      throw new Error(error.response?.data?.message || 'Registration failed');
    }
  },

  logout: async () => {
    try {
      await api.post('/auth/logout');
    } catch (error) {
      console.error('Logout error:', error);
    }
  },

  getProfile: async () => {
    try {
      const response = await api.get('/auth/profile');
      return response.data;
    } catch (error) {
      throw new Error(error.response?.data?.message || 'Failed to fetch profile');
    }
  },
};

// Banking API
export const bankingAPI = {
  getBanks: async () => {
    try {
      const response = await api.get('/banks');
      return response.data;
    } catch (error) {
      throw new Error(error.response?.data?.message || 'Failed to fetch banks');
    }
  },

  getBank: async (bankId) => {
    try {
      const response = await api.get(`/banks/${bankId}`);
      return response.data;
    } catch (error) {
      throw new Error(error.response?.data?.message || 'Failed to fetch bank');
    }
  },

  createBank: async (bankData) => {
    try {
      const response = await api.post('/banks', bankData);
      return response.data;
    } catch (error) {
      throw new Error(error.response?.data?.message || 'Failed to create bank');
    }
  },

  updateBank: async (bankId, bankData) => {
    try {
      const response = await api.put(`/banks/${bankId}`, bankData);
      return response.data;
    } catch (error) {
      throw new Error(error.response?.data?.message || 'Failed to update bank');
    }
  },

  deleteBank: async (bankId) => {
    try {
      const response = await api.delete(`/banks/${bankId}`);
      return response.data;
    } catch (error) {
      throw new Error(error.response?.data?.message || 'Failed to delete bank');
    }
  },
};

// Wallet API
export const walletAPI = {
  getWallets: async (bankId) => {
    try {
      const response = await api.get(`/wallets/banks/${bankId}/wallets`);
      return response.data;
    } catch (error) {
      throw new Error(error.response?.data?.message || 'Failed to fetch wallets');
    }
  },

  getUserWallets: async () => {
    try {
      const response = await api.get('/wallets/user/wallets');
      return response.data;
    } catch (error) {
      throw new Error(error.response?.data?.message || 'Failed to fetch user wallets');
    }
  },

  getWallet: async (walletId) => {
    try {
      const response = await api.get(`/wallets/${walletId}`);
      return response.data;
    } catch (error) {
      throw new Error(error.response?.data?.message || 'Failed to fetch wallet');
    }
  },

  getWalletBalance: async (walletId) => {
    try {
      const response = await api.get(`/wallets/${walletId}/balance`);
      return response.data;
    } catch (error) {
      throw new Error(error.response?.data?.message || 'Failed to fetch wallet balance');
    }
  },

  createWallet: async (bankId, walletData) => {
    try {
      const response = await api.post(`/wallets/banks/${bankId}/wallets`, walletData);
      return response.data;
    } catch (error) {
      throw new Error(error.response?.data?.message || 'Failed to create wallet');
    }
  },
};

// Token API
export const tokenAPI = {
  getTokens: async (bankId) => {
    try {
      const response = await api.get(`/tokens/banks/${bankId}/tokens`);
      return response.data;
    } catch (error) {
      throw new Error(error.response?.data?.message || 'Failed to fetch tokens');
    }
  },

  getToken: async (tokenId) => {
    try {
      const response = await api.get(`/tokens/${tokenId}`);
      return response.data;
    } catch (error) {
      throw new Error(error.response?.data?.message || 'Failed to fetch token');
    }
  },

  createToken: async (bankId, tokenData) => {
    try {
      const response = await api.post(`/tokens/banks/${bankId}/tokens`, tokenData);
      return response.data;
    } catch (error) {
      throw new Error(error.response?.data?.message || 'Failed to create token');
    }
  },

  updateToken: async (tokenId, tokenData) => {
    try {
      const response = await api.put(`/tokens/${tokenId}`, tokenData);
      return response.data;
    } catch (error) {
      throw new Error(error.response?.data?.message || 'Failed to update token');
    }
  },
};

// Transaction API
export const transactionAPI = {
  getTransactions: async (walletId) => {
    try {
      const response = await api.get(`/transactions/wallet/${walletId}/history`);
      return response.data;
    } catch (error) {
      throw new Error(error.response?.data?.message || 'Failed to fetch transactions');
    }
  },

  createTransfer: async (transferData) => {
    try {
      const response = await api.post('/transactions/transfer', transferData);
      return response.data;
    } catch (error) {
      throw new Error(error.response?.data?.message || 'Failed to create transfer');
    }
  },

  getTransaction: async (transactionId) => {
    try {
      const response = await api.get(`/transactions/${transactionId}`);
      return response.data;
    } catch (error) {
      throw new Error(error.response?.data?.message || 'Failed to fetch transaction');
    }
  },
};

// DeFi API
export const defiAPI = {
  getLendingPools: async () => {
    try {
      const response = await api.get('/defi/lending-pools');
      return response.data;
    } catch (error) {
      throw new Error(error.response?.data?.message || 'Failed to fetch lending pools');
    }
  },

  getLoans: async () => {
    try {
      const response = await api.get('/defi/loans');
      return response.data;
    } catch (error) {
      throw new Error(error.response?.data?.message || 'Failed to fetch loans');
    }
  },

  createLoan: async (loanData) => {
    try {
      const response = await api.post('/defi/loans', loanData);
      return response.data;
    } catch (error) {
      throw new Error(error.response?.data?.message || 'Failed to create loan');
    }
  },

  getSwaps: async () => {
    try {
      const response = await api.get('/defi/swaps');
      return response.data;
    } catch (error) {
      throw new Error(error.response?.data?.message || 'Failed to fetch swaps');
    }
  },
};

// Launchpad API
export const launchpadAPI = {
  getSales: async () => {
    try {
      const response = await api.get('/launchpad/sales');
      return response.data;
    } catch (error) {
      throw new Error(error.response?.data?.message || 'Failed to fetch sales');
    }
  },

  getSale: async (saleId) => {
    try {
      const response = await api.get(`/launchpad/sales/${saleId}`);
      return response.data;
    } catch (error) {
      throw new Error(error.response?.data?.message || 'Failed to fetch sale');
    }
  },

  createSale: async (saleData) => {
    try {
      const response = await api.post('/launchpad/sales', saleData);
      return response.data;
    } catch (error) {
      throw new Error(error.response?.data?.message || 'Failed to create sale');
    }
  },

  investInSale: async (saleId, investmentData) => {
    try {
      const response = await api.post(`/launchpad/sales/${saleId}/invest`, investmentData);
      return response.data;
    } catch (error) {
      throw new Error(error.response?.data?.message || 'Failed to invest in sale');
    }
  },

  getInvestors: async (saleId) => {
    try {
      const response = await api.get(`/launchpad/sales/${saleId}/investors`);
      return response.data;
    } catch (error) {
      throw new Error(error.response?.data?.message || 'Failed to fetch investors');
    }
  },
};

// Dashboard API
export const dashboardAPI = {
  getDashboardData: async () => {
    try {
      const response = await api.get('/dashboard');
      return response.data;
    } catch (error) {
      throw new Error(error.response?.data?.message || 'Failed to fetch dashboard data');
    }
  },

  getMetrics: async () => {
    try {
      const response = await api.get('/dashboard/metrics');
      return response.data;
    } catch (error) {
      throw new Error(error.response?.data?.message || 'Failed to fetch metrics');
    }
  },
};

// Mock API for development (fallback)
export const mockAPI = {
  login: async (email, password) => {
    console.log(`Mock login attempt for ${email}`);
    if (email === 'john@cat3na.com' && password === 'password123') {
      return {
        success: true,
        token: 'mock-jwt-token',
        user: { id: 1, fullName: 'John Doe', email: 'john@cat3na.com' }
      };
    }
    return { success: false, message: 'Invalid credentials' };
  },

  getDashboardData: async () => {
    return {
      totalValueLocked: 125834567.89,
      totalBanks: 12,
      activeUsers: 4500,
      transactions24h: 12345,
      revenueOverTime: [
        { name: 'Jan', revenue: 4000 }, { name: 'Feb', revenue: 3000 },
        { name: 'Mar', revenue: 5000 }, { name: 'Apr', revenue: 4500 },
        { name: 'May', revenue: 6000 }, { name: 'Jun', revenue: 5500 },
      ],
      assetDistribution: [
        { name: 'Tokenized Real Estate', value: 400 },
        { name: 'DeFi Lending Pools', value: 300 },
        { name: 'Security Tokens', value: 300 },
        { name: 'Utility Tokens', value: 200 },
      ],
      recentTransactions: [
        { id: 'tx_1', type: 'pacs.008', amount: 50000, status: 'Completed', timestamp: '2025-07-18T10:00:00Z' },
        { id: 'tx_2', type: 'Token Issuance', amount: 1000000, status: 'Completed', timestamp: '2025-07-18T09:30:00Z' },
        { id: 'tx_3', type: 'Loan Origination', amount: 25000, status: 'Active', timestamp: '2025-07-18T09:00:00Z' },
        { id: 'tx_4', type: 'pacs.002', amount: 50000, status: 'Rejected', timestamp: '2025-07-18T08:45:00Z' },
      ],
    };
  },

  getBanks: async () => {
    return [
      { id: 1, name: 'Quantum Financial', status: 'Active', tvl: 50000000, compliance: 'ISO 20022' },
      { id: 2, name: 'Apex Digital Trust', status: 'Active', tvl: 35000000, compliance: 'ISO 20022' },
      { id: 3, name: 'Innovate Bank & Co', status: 'Pending', tvl: 0, compliance: 'ISO 20022' },
    ];
  },

  getDeFiPools: async () => {
    return [
      { id: 'pool_1', token: 'CUSD', liquidity: 15000000, borrowed: 10000000, interestRate: 5.5, utilization: 66.6 },
      { id: 'pool_2', token: 'CEUR', liquidity: 10000000, borrowed: 4500000, interestRate: 4.8, utilization: 45.0 },
      { id: 'pool_3', token: 'CGLD', liquidity: 5000000, borrowed: 4000000, interestRate: 7.2, utilization: 80.0 },
    ];
  },

  getLaunchpads: async () => {
    return [
      { id: 'sto_1', token: 'REAL-T', goal: 5000000, raised: 5000000, status: 'Successful', endDate: '2025-06-30' },
      { id: 'ico_1', token: 'INNO', goal: 2000000, raised: 1850000, status: 'Active', endDate: '2025-08-15' },
      { id: 'sto_2', token: 'ART-F', goal: 1000000, raised: 250000, status: 'Failed', endDate: '2025-07-15' },
    ];
  }
};

export default api; 