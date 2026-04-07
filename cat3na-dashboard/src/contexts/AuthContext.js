import React, { createContext, useContext, useState, useEffect } from 'react';
import { authAPI, mockAPI } from '../services/api';

const AuthContext = createContext(null);

export const useAuth = () => {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  return context;
};

export const AuthProvider = ({ children }) => {
  const [user, setUser] = useState(null);
  const [token, setToken] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  // Check for existing session on mount
  useEffect(() => {
    const initializeAuth = async () => {
      try {
        const storedToken = localStorage.getItem('cat3na_token');
        const storedUser = localStorage.getItem('cat3na_user');
        
        if (storedToken && storedUser) {
          setToken(storedToken);
          setUser(JSON.parse(storedUser));
          
          // Validate token with backend
          try {
            await authAPI.getProfile();
          } catch (error) {
            // Token is invalid, clear storage
            localStorage.removeItem('cat3na_token');
            localStorage.removeItem('cat3na_user');
            setToken(null);
            setUser(null);
          }
        }
      } catch (error) {
        console.error('Auth initialization error:', error);
      } finally {
        setLoading(false);
      }
    };

    initializeAuth();
  }, []);

  const login = async (email, password) => {
    setError(null);
    setLoading(true);
    
    try {
      // Try real API first, fallback to mock
      let response;
      try {
        response = await authAPI.login(email, password);
      } catch (apiError) {
        console.warn('Real API failed, using mock:', apiError.message);
        response = await mockAPI.login(email, password);
      }

      if (response.success || response.token) {
        const userData = response.user || response;
        const authToken = response.token;
        
        setUser(userData);
        setToken(authToken);
        localStorage.setItem('cat3na_token', authToken);
        localStorage.setItem('cat3na_user', JSON.stringify(userData));
        
        return { success: true };
      } else {
        setError(response.message || 'Login failed');
        return { success: false, message: response.message };
      }
    } catch (error) {
      const errorMessage = error.message || 'Login failed';
      setError(errorMessage);
      return { success: false, message: errorMessage };
    } finally {
      setLoading(false);
    }
  };

  const logout = async () => {
    try {
      // Try to logout from backend
      await authAPI.logout();
    } catch (error) {
      console.warn('Logout API call failed:', error);
    } finally {
      // Clear local state regardless of API call success
      setUser(null);
      setToken(null);
      localStorage.removeItem('cat3na_token');
      localStorage.removeItem('cat3na_user');
      setError(null);
    }
  };

  const updateProfile = async (profileData) => {
    try {
      const response = await authAPI.getProfile();
      setUser(response);
      localStorage.setItem('cat3na_user', JSON.stringify(response));
      return { success: true };
    } catch (error) {
      setError(error.message);
      return { success: false, message: error.message };
    }
  };

  const clearError = () => {
    setError(null);
  };

  const value = {
    user,
    token,
    loading,
    error,
    isAuthenticated: !!token,
    login,
    logout,
    updateProfile,
    clearError,
  };

  return (
    <AuthContext.Provider value={value}>
      {children}
    </AuthContext.Provider>
  );
}; 