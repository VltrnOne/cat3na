import React from 'react';
import { 
  BarChart3, 
  Landmark, 
  Coins, 
  Banknote, 
  ShieldCheck, 
  Users, 
  Settings, 
  LogOut,
  Building2,
  TrendingUp,
  FileText,
  Activity
} from 'lucide-react';
import { useAuth } from '../../contexts/AuthContext';

const Sidebar = ({ activeView, setActiveView }) => {
  const { logout } = useAuth();

  const navItems = [
    { 
      id: 'dashboard', 
      label: 'Dashboard', 
      icon: BarChart3,
      description: 'Overview and analytics'
    },
    { 
      id: 'banks', 
      label: 'Bank Management', 
      icon: Landmark,
      description: 'Manage institutional banks'
    },
    { 
      id: 'defi', 
      label: 'DeFi Hub', 
      icon: Coins,
      description: 'Lending pools and swaps'
    },
    { 
      id: 'launchpad', 
      label: 'Launchpad', 
      icon: Banknote,
      description: 'ICO/STO management'
    },
    { 
      id: 'compliance', 
      label: 'Compliance', 
      icon: ShieldCheck,
      description: 'Regulatory monitoring'
    },
    { 
      id: 'users', 
      label: 'User Management', 
      icon: Users,
      description: 'User roles and permissions'
    },
    { 
      id: 'reports', 
      label: 'Reports', 
      icon: FileText,
      description: 'Analytics and reporting'
    },
    { 
      id: 'monitoring', 
      label: 'System Monitoring', 
      icon: Activity,
      description: 'System health and alerts'
    }
  ];

  const handleLogout = async () => {
    await logout();
  };

  return (
    <div className="w-64 bg-white dark:bg-gray-900 text-gray-800 dark:text-gray-200 flex flex-col h-full border-r border-gray-200 dark:border-gray-800">
      {/* Logo and Brand */}
      <div className="p-6 border-b border-gray-200 dark:border-gray-800">
        <div className="flex items-center space-x-3">
          <div className="w-10 h-10 bg-gradient-to-br from-cat3na-500 to-cat3na-600 rounded-lg flex items-center justify-center">
            <Building2 className="w-6 h-6 text-white" />
          </div>
          <div>
            <h1 className="text-xl font-bold text-gray-900 dark:text-white">Cat3na</h1>
            <p className="text-xs text-gray-500 dark:text-gray-400">Enterprise Platform</p>
          </div>
        </div>
      </div>

      {/* Navigation */}
      <nav className="flex-1 p-4 space-y-2">
        <div className="mb-4">
          <h3 className="text-xs font-semibold text-gray-500 dark:text-gray-400 uppercase tracking-wider mb-3">
            Main Navigation
          </h3>
        </div>
        
        {navItems.map(item => (
          <div key={item.id}>
            <button
              className={`w-full flex items-center p-3 rounded-lg transition-all duration-200 group ${
                activeView === item.id 
                  ? 'bg-cat3na-500 text-white shadow-lg' 
                  : 'hover:bg-gray-100 dark:hover:bg-gray-800 text-gray-700 dark:text-gray-300'
              }`}
              onClick={() => setActiveView(item.id)}
            >
              <item.icon className={`w-5 h-5 mr-3 ${
                activeView === item.id ? 'text-white' : 'text-gray-500 dark:text-gray-400 group-hover:text-cat3na-500'
              }`} />
              <div className="flex-1 text-left">
                <div className="font-medium">{item.label}</div>
                <div className={`text-xs ${
                  activeView === item.id 
                    ? 'text-cat3na-100' 
                    : 'text-gray-500 dark:text-gray-400'
                }`}>
                  {item.description}
                </div>
              </div>
            </button>
          </div>
        ))}
      </nav>

      {/* Bottom Actions */}
      <div className="p-4 border-t border-gray-200 dark:border-gray-800 space-y-2">
        <button
          className="w-full flex items-center p-3 rounded-lg transition-all duration-200 hover:bg-gray-100 dark:hover:bg-gray-800 text-gray-700 dark:text-gray-300"
          onClick={() => setActiveView('settings')}
        >
          <Settings className="w-5 h-5 mr-3 text-gray-500 dark:text-gray-400" />
          <span className="font-medium">Settings</span>
        </button>
        
        <button
          className="w-full flex items-center p-3 rounded-lg transition-all duration-200 hover:bg-red-50 dark:hover:bg-red-900/20 text-red-600 dark:text-red-400"
          onClick={handleLogout}
        >
          <LogOut className="w-5 h-5 mr-3" />
          <span className="font-medium">Logout</span>
        </button>
      </div>

      {/* Version Info */}
      <div className="p-4 border-t border-gray-200 dark:border-gray-800">
        <div className="text-xs text-gray-500 dark:text-gray-400 text-center">
          <div>Cat3na Enterprise</div>
          <div>v1.0.0</div>
        </div>
      </div>
    </div>
  );
};

export default Sidebar; 