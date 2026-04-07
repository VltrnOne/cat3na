# Cat3na Enterprise Dashboard

A comprehensive, production-ready React application for managing the Cat3na institutional banking platform. This dashboard provides a secure and intuitive interface for managing banks, token sales, DeFi operations, and compliance monitoring.

## Features

### 🏦 **Bank Management**
- View and manage institutional banks
- Monitor bank status and compliance
- Track total value locked (TVL) per bank
- ISO 20022 compliance monitoring

### 📊 **DeFi Hub**
- Monitor lending pools and liquidity
- Track interest rates and utilization
- Manage loan origination and repayments
- Real-time DeFi metrics

### 🚀 **ICO/STO Launchpad**
- Create and manage token sales
- Track funding progress and investor participation
- Monitor compliance and regulatory requirements
- Automated token distribution

### 🛡️ **Compliance Dashboard**
- KYC/AML verification tracking
- Regulatory compliance monitoring
- Audit trail management
- Real-time compliance alerts

### 📈 **Analytics & Reporting**
- Comprehensive dashboard with key metrics
- Revenue tracking and forecasting
- Asset distribution visualization
- System health monitoring

### 🎨 **Modern UI/UX**
- Dark/light theme support
- Responsive design for all devices
- Professional institutional-grade interface
- Real-time data updates

## Technology Stack

- **Frontend**: React 18, Tailwind CSS
- **Charts**: Recharts
- **Icons**: Lucide React
- **HTTP Client**: Axios
- **State Management**: React Context API
- **Build Tool**: Create React App

## Getting Started

### Prerequisites

- Node.js 16+ 
- npm or yarn
- Cat3na Backend API running (optional - mock data available)

### Installation

1. **Clone the repository**
   ```bash
   cd cat3na-dashboard
   ```

2. **Install dependencies**
   ```bash
   npm install
   ```

3. **Start the development server**
   ```bash
   npm start
   ```

4. **Open your browser**
   Navigate to `http://localhost:3000`

### Environment Configuration

Create a `.env` file in the root directory:

```env
REACT_APP_API_URL=http://localhost:3000/api/v1
REACT_APP_ENVIRONMENT=development
```

## Authentication

The dashboard uses JWT-based authentication with the following demo credentials:

- **Email**: `john@cat3na.com`
- **Password**: `password123`

### Authentication Flow

1. **Login**: Users authenticate through the secure login screen
2. **Token Storage**: JWT tokens are stored in localStorage
3. **Auto-refresh**: Tokens are automatically refreshed when needed
4. **Logout**: Secure logout with token invalidation

## API Integration

The dashboard is designed to work with the Cat3na backend API but includes comprehensive mock data for development and demonstration purposes.

### API Endpoints

- **Authentication**: `/api/v1/auth/*`
- **Banking**: `/api/v1/banks/*`
- **Wallets**: `/api/v1/wallets/*`
- **Tokens**: `/api/v1/tokens/*`
- **Transactions**: `/api/v1/transactions/*`
- **DeFi**: `/api/v1/defi/*`
- **Launchpad**: `/api/v1/launchpad/*`

### Mock Data

When the real API is unavailable, the dashboard automatically falls back to mock data, ensuring a seamless development experience.

## Project Structure

```
src/
├── components/          # Reusable UI components
│   ├── Auth/           # Authentication components
│   └── Layout/         # Layout components (Sidebar, Header)
├── contexts/           # React Context providers
│   ├── AuthContext.js  # Authentication state management
│   └── ThemeContext.js # Theme state management
├── services/           # API and service layer
│   └── api.js         # API client and mock data
├── views/              # Main view components
│   └── DashboardView.js # Main dashboard view
├── App.js              # Main application component
├── index.js            # Application entry point
└── index.css           # Global styles and Tailwind imports
```

## Key Components

### Authentication System
- **AuthProvider**: Manages user authentication state
- **LoginScreen**: Secure login interface
- **Token Management**: Automatic token refresh and validation

### Layout Components
- **Sidebar**: Navigation with all Cat3na modules
- **Header**: Search, notifications, user menu, theme toggle
- **Responsive Design**: Works on desktop, tablet, and mobile

### Dashboard Views
- **DashboardView**: Main analytics and metrics
- **GenericTableView**: Reusable table component for data display
- **Chart Components**: Interactive charts and visualizations

## Development

### Available Scripts

- `npm start` - Start development server
- `npm build` - Build for production
- `npm test` - Run tests
- `npm run lint` - Run ESLint
- `npm run lint:fix` - Fix ESLint issues

### Code Style

The project uses:
- **ESLint** for code linting
- **Prettier** for code formatting
- **Tailwind CSS** for styling
- **React Hooks** for state management

### Adding New Features

1. **Create new components** in `src/components/`
2. **Add API endpoints** in `src/services/api.js`
3. **Create new views** in `src/views/`
4. **Update navigation** in `src/components/Layout/Sidebar.js`

## Deployment

### Production Build

```bash
npm run build
```

### Environment Variables

Set the following environment variables for production:

```env
REACT_APP_API_URL=https://api.cat3na.com/api/v1
REACT_APP_ENVIRONMENT=production
```

### Docker Deployment

```dockerfile
FROM node:18-alpine
WORKDIR /app
COPY package*.json ./
RUN npm ci --only=production
COPY . .
RUN npm run build
EXPOSE 3000
CMD ["npm", "start"]
```

## Security Features

- **JWT Authentication**: Secure token-based authentication
- **HTTPS Only**: All API calls use HTTPS
- **Token Refresh**: Automatic token refresh mechanism
- **Input Validation**: Client-side form validation
- **XSS Protection**: React's built-in XSS protection
- **CSRF Protection**: API-level CSRF protection

## Performance Optimizations

- **Code Splitting**: Automatic code splitting with React Router
- **Lazy Loading**: Components loaded on demand
- **Memoization**: React.memo for expensive components
- **Bundle Optimization**: Optimized production builds
- **Caching**: API response caching

## Browser Support

- Chrome 90+
- Firefox 88+
- Safari 14+
- Edge 90+

## Contributing

1. Fork the repository
2. Create a feature branch
3. Make your changes
4. Add tests if applicable
5. Submit a pull request

## License

This project is proprietary software for Cat3na Enterprise.

## Support

For technical support or questions:
- Email: support@cat3na.com
- Documentation: https://docs.cat3na.com
- API Reference: https://api.cat3na.com/docs

---

**Cat3na Enterprise Dashboard** - Powering the future of institutional banking 