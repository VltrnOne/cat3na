import React, { useState } from 'react';
import { AuthProvider } from './contexts/AuthContext';
import { ThemeProvider } from './contexts/ThemeContext';
import { useAuth } from './contexts/AuthContext';
import Sidebar from './components/Layout/Sidebar';
import Header from './components/Layout/Header';
import LoginScreen from './components/Auth/LoginScreen';
import DashboardView from './views/DashboardView';
import { bankingAPI, defiAPI, launchpadAPI, mockAPI } from './services/api';

// Generic Table View Component
const GenericTableView = ({ title, fetchData, columns = [] }) => {
  const [data, setData] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  React.useEffect(() => {
    const loadData = async () => {
      try {
        setLoading(true);
        let result;
        try {
          result = await fetchData();
        } catch (apiError) {
          console.warn('Real API failed, using mock:', apiError.message);
          result = await mockAPI[`get${title.replace(/\s+/g, '')}`]();
        }
        setData(result);
      } catch (err) {
        setError(err.message);
      } finally {
        setLoading(false);
      }
    };
    loadData();
  }, [fetchData, title]);

  const formatValue = (value) => {
    if (typeof value === 'number') {
      return value.toLocaleString('en-US', { style: 'currency', currency: 'USD' });
    }
    if (typeof value === 'boolean') {
      return value ? 'Yes' : 'No';
    }
    return value;
  };

  if (loading) {
    return (
      <div className="flex items-center justify-center h-64">
        <div className="flex items-center space-x-2">
          <div className="w-6 h-6 border-2 border-cat3na-500 border-t-transparent rounded-full animate-spin"></div>
          <span className="text-gray-600 dark:text-gray-400">Loading {title}...</span>
        </div>
      </div>
    );
  }

  if (error) {
    return (
      <div className="flex items-center justify-center h-64">
        <div className="text-center">
          <div className="text-red-500 mb-2">Error loading {title}</div>
          <div className="text-sm text-gray-600 dark:text-gray-400">{error}</div>
        </div>
      </div>
    );
  }

  if (data.length === 0) {
    return (
      <div className="flex items-center justify-center h-64">
        <div className="text-center">
          <div className="text-gray-500 dark:text-gray-400 mb-2">No data available</div>
          <div className="text-sm text-gray-600 dark:text-gray-400">No {title.toLowerCase()} found</div>
        </div>
      </div>
    );
  }

  const dataColumns = columns.length > 0 ? columns : Object.keys(data[0] || {});

  return (
    <div className="p-6">
      <div className="flex items-center justify-between mb-6">
        <h1 className="text-3xl font-bold text-gray-900 dark:text-white">{title}</h1>
        <button className="btn-primary">
          Add New
        </button>
      </div>
      
      <div className="bg-white dark:bg-gray-800 rounded-xl shadow-sm border border-gray-200 dark:border-gray-700 overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full">
            <thead className="bg-gray-50 dark:bg-gray-700">
              <tr>
                {dataColumns.map(column => (
                  <th key={column} className="px-6 py-3 text-left text-xs font-medium text-gray-500 dark:text-gray-400 uppercase tracking-wider">
                    {column.replace(/([A-Z])/g, ' $1').replace(/^./, str => str.toUpperCase())}
                  </th>
                ))}
                <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 dark:text-gray-400 uppercase tracking-wider">
                  Actions
                </th>
              </tr>
            </thead>
            <tbody className="bg-white dark:bg-gray-800 divide-y divide-gray-200 dark:divide-gray-700">
              {data.map((row, rowIndex) => (
                <tr key={rowIndex} className="hover:bg-gray-50 dark:hover:bg-gray-700 transition-colors">
                  {dataColumns.map(column => (
                    <td key={column} className="px-6 py-4 whitespace-nowrap text-sm text-gray-900 dark:text-gray-100">
                      {formatValue(row[column])}
                    </td>
                  ))}
                  <td className="px-6 py-4 whitespace-nowrap text-sm text-gray-500 dark:text-gray-400">
                    <div className="flex space-x-2">
                      <button className="text-cat3na-600 dark:text-cat3na-400 hover:text-cat3na-500 dark:hover:text-cat3na-300">
                        Edit
                      </button>
                      <button className="text-red-600 dark:text-red-400 hover:text-red-500 dark:hover:text-red-300">
                        Delete
                      </button>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
};

// View Components
const BanksView = () => (
  <GenericTableView 
    title="Bank Management" 
    fetchData={bankingAPI.getBanks}
  />
);

const DeFiView = () => (
  <GenericTableView 
    title="DeFi Hub" 
    fetchData={defiAPI.getLendingPools}
  />
);

const LaunchpadView = () => (
  <GenericTableView 
    title="ICO/STO Launchpad" 
    fetchData={launchpadAPI.getSales}
  />
);

const ComplianceView = () => (
  <div className="p-6">
    <h1 className="text-3xl font-bold text-gray-900 dark:text-white mb-6">Compliance Dashboard</h1>
    <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
      <div className="bg-white dark:bg-gray-800 p-6 rounded-xl shadow-sm border border-gray-200 dark:border-gray-700">
        <h3 className="text-lg font-semibold text-gray-900 dark:text-white mb-4">KYC Verification</h3>
        <div className="space-y-3">
          <div className="flex justify-between">
            <span className="text-gray-600 dark:text-gray-400">Pending</span>
            <span className="font-semibold text-yellow-600 dark:text-yellow-400">12</span>
          </div>
          <div className="flex justify-between">
            <span className="text-gray-600 dark:text-gray-400">Approved</span>
            <span className="font-semibold text-green-600 dark:text-green-400">1,234</span>
          </div>
          <div className="flex justify-between">
            <span className="text-gray-600 dark:text-gray-400">Rejected</span>
            <span className="font-semibold text-red-600 dark:text-red-400">5</span>
          </div>
        </div>
      </div>
      
      <div className="bg-white dark:bg-gray-800 p-6 rounded-xl shadow-sm border border-gray-200 dark:border-gray-700">
        <h3 className="text-lg font-semibold text-gray-900 dark:text-white mb-4">Regulatory Compliance</h3>
        <div className="space-y-3">
          <div className="flex justify-between">
            <span className="text-gray-600 dark:text-gray-400">ISO 20022</span>
            <span className="font-semibold text-green-600 dark:text-green-400">100%</span>
          </div>
          <div className="flex justify-between">
            <span className="text-gray-600 dark:text-gray-400">GDPR</span>
            <span className="font-semibold text-green-600 dark:text-green-400">100%</span>
          </div>
          <div className="flex justify-between">
            <span className="text-gray-600 dark:text-gray-400">AML/KYC</span>
            <span className="font-semibold text-green-600 dark:text-green-400">100%</span>
          </div>
        </div>
      </div>
      
      <div className="bg-white dark:bg-gray-800 p-6 rounded-xl shadow-sm border border-gray-200 dark:border-gray-700">
        <h3 className="text-lg font-semibold text-gray-900 dark:text-white mb-4">Audit Trail</h3>
        <div className="space-y-3">
          <div className="flex justify-between">
            <span className="text-gray-600 dark:text-gray-400">Last Audit</span>
            <span className="font-semibold text-gray-900 dark:text-white">2025-01-15</span>
          </div>
          <div className="flex justify-between">
            <span className="text-gray-600 dark:text-gray-400">Next Audit</span>
            <span className="font-semibold text-gray-900 dark:text-white">2025-04-15</span>
          </div>
          <div className="flex justify-between">
            <span className="text-gray-600 dark:text-gray-400">Status</span>
            <span className="font-semibold text-green-600 dark:text-green-400">Compliant</span>
          </div>
        </div>
      </div>
    </div>
  </div>
);

const UsersView = () => (
  <div className="p-6">
    <h1 className="text-3xl font-bold text-gray-900 dark:text-white mb-6">User Management</h1>
    <div className="bg-white dark:bg-gray-800 rounded-xl shadow-sm border border-gray-200 dark:border-gray-700 p-6">
      <p className="text-gray-600 dark:text-gray-400">User roles, permissions, and activity logs will be displayed here.</p>
    </div>
  </div>
);

const ReportsView = () => (
  <div className="p-6">
    <h1 className="text-3xl font-bold text-gray-900 dark:text-white mb-6">Reports & Analytics</h1>
    <div className="bg-white dark:bg-gray-800 rounded-xl shadow-sm border border-gray-200 dark:border-gray-700 p-6">
      <p className="text-gray-600 dark:text-gray-400">Comprehensive reporting and analytics will be displayed here.</p>
    </div>
  </div>
);

const MonitoringView = () => (
  <div className="p-6">
    <h1 className="text-3xl font-bold text-gray-900 dark:text-white mb-6">System Monitoring</h1>
    <div className="bg-white dark:bg-gray-800 rounded-xl shadow-sm border border-gray-200 dark:border-gray-700 p-6">
      <p className="text-gray-600 dark:text-gray-400">System health, alerts, and monitoring will be displayed here.</p>
    </div>
  </div>
);

const SettingsView = () => (
  <div className="p-6">
    <h1 className="text-3xl font-bold text-gray-900 dark:text-white mb-6">Settings</h1>
    <div className="bg-white dark:bg-gray-800 rounded-xl shadow-sm border border-gray-200 dark:border-gray-700 p-6">
      <p className="text-gray-600 dark:text-gray-400">User and application settings will be displayed here.</p>
    </div>
  </div>
);

// Main App Content
const AppContent = () => {
  const { isAuthenticated, loading } = useAuth();
  const [activeView, setActiveView] = useState('dashboard');

  if (loading) {
    return (
      <div className="min-h-screen flex items-center justify-center">
        <div className="flex items-center space-x-2">
          <div className="w-8 h-8 border-2 border-cat3na-500 border-t-transparent rounded-full animate-spin"></div>
          <span className="text-gray-600 dark:text-gray-400">Loading Cat3na Enterprise...</span>
        </div>
      </div>
    );
  }

  if (!isAuthenticated) {
    return <LoginScreen />;
  }

  const renderView = () => {
    switch (activeView) {
      case 'dashboard': return <DashboardView />;
      case 'banks': return <BanksView />;
      case 'defi': return <DeFiView />;
      case 'launchpad': return <LaunchpadView />;
      case 'compliance': return <ComplianceView />;
      case 'users': return <UsersView />;
      case 'reports': return <ReportsView />;
      case 'monitoring': return <MonitoringView />;
      case 'settings': return <SettingsView />;
      default: return <DashboardView />;
    }
  };

  return (
    <div className="flex h-screen bg-gray-50 dark:bg-gray-900">
      <Sidebar activeView={activeView} setActiveView={setActiveView} />
      <div className="flex-1 flex flex-col overflow-hidden">
        <Header />
        <main className="flex-1 overflow-y-auto">
          {renderView()}
        </main>
      </div>
    </div>
  );
};

// Main App Component
const App = () => {
  return (
    <ThemeProvider>
      <AuthProvider>
        <AppContent />
      </AuthProvider>
    </ThemeProvider>
  );
};

export default App; 