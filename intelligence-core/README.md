# Cat3na Intelligence Core

AI-powered regulatory simulation and compliance analysis service for the Cat3na platform.

## Overview

The Intelligence Core is a Python-based microservice that provides advanced regulatory compliance analysis for financial products. It runs "what-if" scenarios to help enterprise clients identify potential compliance breaches, conflicts, and areas of high risk.

## Architecture

```
+--------------------------------+
|    Cat3na Node.js API Gateway  |
+--------------------------------+
             ^
             | (REST API Calls)
             v
+--------------------------------+
|  Intelligence Core (Python)    |
|--------------------------------|
|  +--------------------------+  |
|  |   API Layer (FastAPI)    |  |
|  +--------------------------+  |
|  +--------------------------+  |
|  |  Simulation Engine (Core)|  |
|  +--------------------------+  |
|  +--------------------------+  |
|  | Data Ingestion & Models  |  |
|  +--------------------------+  |
+--------------------------------+
```

## Features

- **Regulatory Simulation**: Run compliance checks against multiple regulatory frameworks
- **Risk Assessment**: Calculate risk scores and identify potential issues
- **Multi-Jurisdiction Support**: USA SEC, EU MiFID II, Global frameworks
- **Real-time Analysis**: Fast simulation processing with detailed reports
- **Framework Management**: Create, update, and manage regulatory frameworks
- **Comprehensive Reporting**: Detailed compliance reports with recommendations

## Technology Stack

- **Language**: Python 3.10+
- **API Framework**: FastAPI
- **Data Science**: Pandas, Scikit-learn
- **Database**: PostgreSQL, MongoDB
- **Containerization**: Docker
- **Documentation**: Auto-generated OpenAPI/Swagger docs

## Quick Start

### Prerequisites

- Python 3.10+
- Docker and Docker Compose
- Node.js backend running (for integration)

### Development Setup

1. **Clone and navigate to the directory**:
   ```bash
   cd intelligence-core
   ```

2. **Install dependencies**:
   ```bash
   pip install -r requirements.txt
   ```

3. **Start with Docker Compose**:
   ```bash
   docker-compose up --build
   ```

4. **Or run locally**:
   ```bash
   python -m uvicorn app.main:app --host 0.0.0.0 --port 8000 --reload
   ```

### API Documentation

Once running, access the interactive API documentation:

- **Swagger UI**: http://localhost:8000/api/v1/docs
- **ReDoc**: http://localhost:8000/api/v1/redoc
- **Health Check**: http://localhost:8000/health

## API Endpoints

### Simulation Endpoints

- `POST /api/v1/simulate/regulatory` - Run regulatory compliance simulation
- `GET /api/v1/simulate/history` - Get simulation history
- `GET /api/v1/simulate/{simulation_id}` - Get specific simulation
- `POST /api/v1/simulate/batch` - Run batch simulations

### Framework Management

- `GET /api/v1/frameworks` - Get all frameworks
- `GET /api/v1/frameworks/{framework_id}` - Get specific framework
- `POST /api/v1/frameworks` - Create new framework
- `PUT /api/v1/frameworks/{framework_id}` - Update framework
- `DELETE /api/v1/frameworks/{framework_id}` - Delete framework

## Example Usage

### Running a Simulation

```python
import requests

# Define a financial product
product = {
    "product_id": "token_001",
    "product_name": "Real Estate Security Token",
    "token_type": "SECURITY",
    "total_supply": 1000000,
    "price_per_token": 100.0,
    "min_investment": 1000.0,
    "investor_types": ["ACCREDITED", "INSTITUTIONAL"],
    "jurisdictions": ["USA"],
    "kyc_required": True,
    "aml_required": True
}

# Run simulation
response = requests.post(
    "http://localhost:8000/api/v1/simulate/regulatory",
    json={
        "product": product,
        "framework_id": "usa_sec_v1",
        "simulation_type": "regulatory"
    }
)

result = response.json()
print(f"Risk Score: {result['report']['overall_risk_score']}")
print(f"Status: {result['report']['overall_status']}")
```

### Available Frameworks

The service comes with pre-configured regulatory frameworks:

1. **USA SEC Framework** (`usa_sec_v1`)
   - SEC KYC/AML requirements
   - Security token classification
   - Accredited investor requirements

2. **EU MiFID II Framework** (`eu_mifid_v1`)
   - Enhanced KYC/AML requirements
   - Investor protection rules
   - MiFID II compliance

3. **Global Basic Framework** (`global_basic_v1`)
   - Basic KYC/AML requirements
   - Global compliance standards

## Integration with Cat3na Platform

The Intelligence Core integrates with the main Cat3na Node.js backend:

1. **Data Ingestion**: Pulls product data from the main API
2. **Simulation Requests**: Receives simulation requests from the Enterprise Dashboard
3. **Results**: Returns compliance reports for display in the dashboard

### Environment Variables

```bash
# Database Configuration
DATABASE_URL=postgresql://user:pass@localhost:5432/intelligence_core
MONGODB_URL=mongodb://localhost:27017/intelligence_core

# External API
NODE_API_URL=http://localhost:3000

# Security
SECRET_KEY=your-secret-key-here

# Logging
LOG_LEVEL=INFO
```

## Development

### Project Structure

```
intelligence-core/
├── app/
│   ├── api/              # API routes
│   ├── core/             # Core simulation engine
│   ├── models/           # Pydantic data models
│   ├── services/         # Business logic services
│   └── utils/            # Utilities and logging
├── tests/                # Test files
├── requirements.txt      # Python dependencies
├── Dockerfile           # Docker configuration
├── docker-compose.yml   # Development environment
└── README.md           # This file
```

### Running Tests

```bash
pytest tests/
```

### Code Quality

```bash
# Format code
black app/

# Lint code
flake8 app/

# Type checking
mypy app/
```

## Deployment

### Production Deployment

1. **Build Docker image**:
   ```bash
   docker build -t cat3na-intelligence-core .
   ```

2. **Run with environment variables**:
   ```bash
   docker run -p 8000:8000 \
     -e DATABASE_URL=your_db_url \
     -e NODE_API_URL=your_node_api_url \
     cat3na-intelligence-core
   ```

### Kubernetes Deployment

See `k8s/` directory for Kubernetes manifests.

## Contributing

1. Fork the repository
2. Create a feature branch
3. Make your changes
4. Add tests
5. Submit a pull request

## License

Proprietary - Cat3na Platform

## Support

For support and questions, contact the Cat3na development team. 