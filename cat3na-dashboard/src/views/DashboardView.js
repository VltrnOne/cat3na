import React, { useState, useEffect } from 'react';
import { 
  BarChart, 
  Bar, 
  XAxis, 
  YAxis, 
  CartesianGrid, 
  Tooltip, 
  Legend, 
  ResponsiveContainer, 
  LineChart, 
  Line, 
  PieChart, 
  Pie, 
  Cell,
  AreaChart,
  Area
} from 'recharts';
import { 
  ShieldCheck, 
  Landmark, 
  Users, 
  Banknote, 
  TrendingUp,
  TrendingDown,
  Activity,
  DollarSign,
  ArrowUpRight,
  ArrowDownRight
} from 'lucide-react';
import { dashboardAPI, mockAPI } from '../services/api';

const DashboardView = () => {
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  useEffect(() => {
    const fetchDashboardData = async () => {
      try {
        setLoading(true);
        // Try real API first, fallback to mock
        let result;
        try {
          result = await dashboardAPI.getDashboardData();
        } catch (apiError) {
          console.warn('Real API failed, using mock:', apiError.message);
          result = await mockAPI.getDashboardData();
        }
        setData(result);
      } catch (err) {
        setError(err.message);
      } finally {
        setLoading(false);
      }
    };

    fetchDashboardData();
  }, []);

  if (loading) {
    return (
      <div className="flex items-center justify-center h-64">
        <div className="flex items-center space-x-2">
          <div className="w-6 h-6 border-2 border-cat3na-500 border-t-transparent rounded-full animate-spin"></div>
          <span className="text-gray-600 dark:text-gray-400">Loading dashboard...</span>
        </div>
      </div>
    );
  }

  if (error) {
    return (
      <div className="flex items-center justify-center h-64">
        <div className="text-center">
          <div className="text-red-500 mb-2">Error loading dashboard</div>
          <div className="text-sm text-gray-600 dark:text-gray-400">{error}</div>
        </div>
      </div>
    );
  }

  if (!data) return null;

  const StatCard = ({ title, value, icon: Icon, change, changeType = 'neutral' }) => (
    <div className="bg-white dark:bg-gray-800 p-6 rounded-xl shadow-sm border border-gray-200 dark:border-gray-700">
      <div className="flex items-center justify-between">
        <div>
          <p className="text-sm text-gray-500 dark:text-gray-400 mb-1">{title}</p>
          <p className="text-2xl font-bold text-gray-900 dark:text-white">
            {typeof value === 'number' 
              ? value.toLocaleString('en-US', { 
                  style: 'currency', 
                  currency: 'USD', 
                  minimumFractionDigits: 0, 
                  maximumFractionDigits: 0 
                })
              : value
            }
          </p>
          {change && (
            <div className={`flex items-center mt-2 text-sm ${
              changeType === 'positive' ? 'text-green-600 dark:text-green-400' :
              changeType === 'negative' ? 'text-red-600 dark:text-red-400' :
              'text-gray-600 dark:text-gray-400'
            }`}>
              {changeType === 'positive' ? (
                <ArrowUpRight className="w-4 h-4 mr-1" />
              ) : changeType === 'negative' ? (
                <ArrowDownRight className="w-4 h-4 mr-1" />
              ) : null}
              {change}
            </div>
          )}
        </div>
        <div className="bg-cat3na-100 dark:bg-cat3na-900/50 p-3 rounded-lg">
          <Icon className="w-6 h-6 text-cat3na-600 dark:text-cat3na-400" />
        </div>
      </div>
    </div>
  );

  const PIE_COLORS = ['#0ea5e9', '#10b981', '#f59e0b', '#ef4444', '#8b5cf6'];

  const recentActivity = [
    { id: 1, type: 'Bank Registration', entity: 'Quantum Financial', status: 'Pending', time: '2 min ago' },
    { id: 2, type: 'Token Issuance', entity: 'REAL-T', status: 'Completed', time: '15 min ago' },
    { id: 3, type: 'DeFi Pool', entity: 'CUSD Lending', status: 'Active', time: '1 hour ago' },
    { id: 4, type: 'ICO Launch', entity: 'INNO Token', status: 'Active', time: '2 hours ago' },
  ];

  return (
    <div className="p-6 space-y-6">
      {/* Header */}
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-3xl font-bold text-gray-900 dark:text-white">Dashboard</h1>
          <p className="text-gray-600 dark:text-gray-400">Welcome to your Cat3na Enterprise overview</p>
        </div>
        <div className="flex items-center space-x-2 text-sm text-gray-500 dark:text-gray-400">
          <Activity className="w-4 h-4" />
          <span>Last updated: {new Date().toLocaleTimeString()}</span>
        </div>
      </div>

      {/* Key Metrics */}
      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-6">
        <StatCard 
          title="Total Value Locked" 
          value={data.totalValueLocked} 
          icon={ShieldCheck}
          change="+12.5%"
          changeType="positive"
        />
        <StatCard 
          title="Managed Banks" 
          value={data.totalBanks} 
          icon={Landmark}
          change="+2 this month"
          changeType="positive"
        />
        <StatCard 
          title="Active Users" 
          value={data.activeUsers.toLocaleString()} 
          icon={Users}
          change="+8.2%"
          changeType="positive"
        />
        <StatCard 
          title="Transactions (24h)" 
          value={data.transactions24h.toLocaleString()} 
          icon={Banknote}
          change="-2.1%"
          changeType="negative"
        />
      </div>

      {/* Charts Section */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        {/* Revenue Chart */}
        <div className="lg:col-span-2 bg-white dark:bg-gray-800 p-6 rounded-xl shadow-sm border border-gray-200 dark:border-gray-700">
          <div className="flex items-center justify-between mb-6">
            <h3 className="text-lg font-semibold text-gray-900 dark:text-white">Revenue Overview</h3>
            <div className="flex items-center space-x-2">
              <TrendingUp className="w-4 h-4 text-green-500" />
              <span className="text-sm text-green-600 dark:text-green-400">+15.3% vs last month</span>
            </div>
          </div>
          <ResponsiveContainer width="100%" height={300}>
            <LineChart data={data.revenueOverTime}>
              <CartesianGrid strokeDasharray="3 3" strokeOpacity={0.2} />
              <XAxis 
                dataKey="name" 
                stroke="#6b7280"
                fontSize={12}
              />
              <YAxis 
                stroke="#6b7280"
                fontSize={12}
                tickFormatter={(value) => `$${value}k`}
              />
              <Tooltip 
                contentStyle={{ 
                  backgroundColor: 'rgba(31, 41, 55, 0.9)', 
                  border: 'none', 
                  borderRadius: '0.5rem',
                  color: '#f9fafb'
                }}
                formatter={(value) => [`$${value}k`, 'Revenue']}
              />
              <Line 
                type="monotone" 
                dataKey="revenue" 
                stroke="#0ea5e9" 
                strokeWidth={3} 
                dot={{ fill: '#0ea5e9', strokeWidth: 2, r: 4 }}
                activeDot={{ r: 6, stroke: '#0ea5e9', strokeWidth: 2 }}
              />
            </LineChart>
          </ResponsiveContainer>
        </div>

        {/* Asset Distribution */}
        <div className="bg-white dark:bg-gray-800 p-6 rounded-xl shadow-sm border border-gray-200 dark:border-gray-700">
          <h3 className="text-lg font-semibold text-gray-900 dark:text-white mb-6">Asset Distribution</h3>
          <ResponsiveContainer width="100%" height={300}>
            <PieChart>
              <Pie 
                data={data.assetDistribution} 
                dataKey="value" 
                nameKey="name" 
                cx="50%" 
                cy="50%" 
                outerRadius={80} 
                fill="#8884d8" 
                label={({ name, percent }) => `${name} ${(percent * 100).toFixed(0)}%`}
                labelLine={false}
              >
                {data.assetDistribution.map((entry, index) => (
                  <Cell key={`cell-${index}`} fill={PIE_COLORS[index % PIE_COLORS.length]} />
                ))}
              </Pie>
              <Tooltip 
                contentStyle={{ 
                  backgroundColor: 'rgba(31, 41, 55, 0.9)', 
                  border: 'none', 
                  borderRadius: '0.5rem',
                  color: '#f9fafb'
                }}
                formatter={(value) => [`$${value}M`, 'Value']}
              />
            </PieChart>
          </ResponsiveContainer>
        </div>
      </div>

      {/* Recent Activity & Transactions */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        {/* Recent Activity */}
        <div className="bg-white dark:bg-gray-800 p-6 rounded-xl shadow-sm border border-gray-200 dark:border-gray-700">
          <h3 className="text-lg font-semibold text-gray-900 dark:text-white mb-6">Recent Activity</h3>
          <div className="space-y-4">
            {recentActivity.map(activity => (
              <div key={activity.id} className="flex items-center space-x-4 p-3 rounded-lg hover:bg-gray-50 dark:hover:bg-gray-700 transition-colors">
                <div className={`w-2 h-2 rounded-full ${
                  activity.status === 'Completed' ? 'bg-green-500' :
                  activity.status === 'Active' ? 'bg-blue-500' :
                  'bg-yellow-500'
                }`} />
                <div className="flex-1">
                  <div className="flex items-center justify-between">
                    <span className="font-medium text-gray-900 dark:text-white">{activity.type}</span>
                    <span className="text-xs text-gray-500 dark:text-gray-400">{activity.time}</span>
                  </div>
                  <div className="flex items-center justify-between">
                    <span className="text-sm text-gray-600 dark:text-gray-400">{activity.entity}</span>
                    <span className={`text-xs px-2 py-1 rounded-full ${
                      activity.status === 'Completed' ? 'bg-green-100 dark:bg-green-900 text-green-700 dark:text-green-300' :
                      activity.status === 'Active' ? 'bg-blue-100 dark:bg-blue-900 text-blue-700 dark:text-blue-300' :
                      'bg-yellow-100 dark:bg-yellow-900 text-yellow-700 dark:text-yellow-300'
                    }`}>
                      {activity.status}
                    </span>
                  </div>
                </div>
              </div>
            ))}
          </div>
        </div>

        {/* Recent Transactions */}
        <div className="bg-white dark:bg-gray-800 p-6 rounded-xl shadow-sm border border-gray-200 dark:border-gray-700">
          <h3 className="text-lg font-semibold text-gray-900 dark:text-white mb-6">Recent Transactions</h3>
          <div className="space-y-4">
            {data.recentTransactions.map(tx => (
              <div key={tx.id} className="flex items-center justify-between p-3 rounded-lg hover:bg-gray-50 dark:hover:bg-gray-700 transition-colors">
                <div className="flex items-center space-x-3">
                  <div className="w-8 h-8 bg-cat3na-100 dark:bg-cat3na-900/50 rounded-lg flex items-center justify-center">
                    <DollarSign className="w-4 h-4 text-cat3na-600 dark:text-cat3na-400" />
                  </div>
                  <div>
                    <div className="font-medium text-gray-900 dark:text-white">{tx.type}</div>
                    <div className="text-xs text-gray-500 dark:text-gray-400 font-mono">{tx.id}</div>
                  </div>
                </div>
                <div className="text-right">
                  <div className="font-medium text-gray-900 dark:text-white">
                    {tx.amount.toLocaleString('en-US', { style: 'currency', currency: 'USD' })}
                  </div>
                  <div className={`text-xs px-2 py-1 rounded-full ${
                    tx.status === 'Completed' ? 'bg-green-100 dark:bg-green-900 text-green-700 dark:text-green-300' :
                    tx.status === 'Active' ? 'bg-blue-100 dark:bg-blue-900 text-blue-700 dark:text-blue-300' :
                    'bg-red-100 dark:bg-red-900 text-red-700 dark:text-red-300'
                  }`}>
                    {tx.status}
                  </div>
                </div>
              </div>
            ))}
          </div>
        </div>
      </div>

      {/* System Health */}
      <div className="bg-white dark:bg-gray-800 p-6 rounded-xl shadow-sm border border-gray-200 dark:border-gray-700">
        <h3 className="text-lg font-semibold text-gray-900 dark:text-white mb-6">System Health</h3>
        <div className="grid grid-cols-1 md:grid-cols-4 gap-4">
          <div className="text-center p-4 bg-green-50 dark:bg-green-900/20 rounded-lg">
            <div className="text-2xl font-bold text-green-600 dark:text-green-400">99.9%</div>
            <div className="text-sm text-green-600 dark:text-green-400">Uptime</div>
          </div>
          <div className="text-center p-4 bg-blue-50 dark:bg-blue-900/20 rounded-lg">
            <div className="text-2xl font-bold text-blue-600 dark:text-blue-400">1.2ms</div>
            <div className="text-sm text-blue-600 dark:text-blue-400">Avg Response</div>
          </div>
          <div className="text-center p-4 bg-yellow-50 dark:bg-yellow-900/20 rounded-lg">
            <div className="text-2xl font-bold text-yellow-600 dark:text-yellow-400">85%</div>
            <div className="text-sm text-yellow-600 dark:text-yellow-400">CPU Usage</div>
          </div>
          <div className="text-center p-4 bg-purple-50 dark:bg-purple-900/20 rounded-lg">
            <div className="text-2xl font-bold text-purple-600 dark:text-purple-400">2.1GB</div>
            <div className="text-sm text-purple-600 dark:text-purple-400">Memory</div>
          </div>
        </div>
      </div>
    </div>
  );
};

export default DashboardView; 