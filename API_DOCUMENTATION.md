# Cat3na Backend API Documentation

## Overview

The Cat3na Backend API provides a comprehensive Web3 banking platform with support for user management, bank creation, tokenization, wallet management, and secure transactions. All endpoints return JSON responses and use standard HTTP status codes.

**Base URL:** `https://api.cat3na.com/api/v1`

## Authentication

Most endpoints require authentication using JWT tokens. Include the token in the Authorization header:

```
Authorization: Bearer <your-jwt-token>
```

## Response Format

All API responses follow this standard format:

```json
{
  "success": true|false,
  "message": "Optional message",
  "data": {
    // Response data
  },
  "error": "Error message (if success is false)"
}
```

## Endpoints

### Authentication

#### POST `/auth/register`

Register a new user account.

**Request Body:**
```json
{
  "fullName": "John Doe",
  "email": "john@example.com",
  "password": "securepassword123"
}
```

**Response (201):**
```json
{
  "success": true,
  "message": "User registered successfully",
  "data": {
    "user": {
      "id": 1,
      "fullName": "John Doe",
      "email": "john@example.com"
    },
    "token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..."
  }
}
```

**Validation Errors (400):**
```json
{
  "success": false,
  "errors": [
    {
      "field": "email",
      "message": "Must be a valid email address"
    }
  ]
}
```

#### POST `/auth/login`

Authenticate user and receive JWT token.

**Request Body:**
```json
{
  "email": "john@example.com",
  "password": "securepassword123"
}
```

**Response (200):**
```json
{
  "success": true,
  "message": "Login successful",
  "data": {
    "user": {
      "id": 1,
      "fullName": "John Doe",
      "email": "john@example.com"
    },
    "token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..."
  }
}
```

### Bank Management

#### POST `/banks`

Create a new digital bank.

**Headers:** `Authorization: Bearer <token>`

**Request Body:**
```json
{
  "bankName": "My Digital Bank",
  "iso20022Compliant": true
}
```

**Response (201):**
```json
{
  "success": true,
  "message": "Bank created successfully",
  "data": {
    "bank": {
      "id": 1,
      "bankName": "My Digital Bank",
      "status": "pending",
      "iso20022Compliant": true,
      "ownerId": 1
    }
  }
}
```

#### GET `/banks`

Get all banks for the authenticated user.

**Headers:** `Authorization: Bearer <token>`

**Response (200):**
```json
{
  "success": true,
  "data": {
    "banks": [
      {
        "id": 1,
        "bankName": "My Digital Bank",
        "status": "active",
        "iso20022Compliant": true,
        "createdAt": "2024-01-15T10:30:00Z"
      }
    ]
  }
}
```

#### GET `/banks/:bankId`

Get specific bank details.

**Headers:** `Authorization: Bearer <token>`

**Response (200):**
```json
{
  "success": true,
  "data": {
    "bank": {
      "id": 1,
      "bankName": "My Digital Bank",
      "status": "active",
      "iso20022Compliant": true,
      "createdAt": "2024-01-15T10:30:00Z",
      "owner": {
        "name": "John Doe",
        "email": "john@example.com"
      }
    }
  }
}
```

#### PUT `/banks/:bankId`

Update bank settings.

**Headers:** `Authorization: Bearer <token>`

**Request Body:**
```json
{
  "bankName": "Updated Bank Name",
  "status": "active",
  "iso20022Compliant": false
}
```

**Response (200):**
```json
{
  "success": true,
  "message": "Bank updated successfully"
}
```

### Token Management

#### POST `/tokens/banks/:bankId/tokens`

Create a new token for a bank.

**Headers:** `Authorization: Bearer <token>`

**Request Body:**
```json
{
  "name": "My Token",
  "symbol": "MTK",
  "totalSupply": "1000000",
  "decimals": 18
}
```

**Response (201):**
```json
{
  "success": true,
  "message": "Token created successfully",
  "data": {
    "token": {
      "id": 1,
      "name": "My Token",
      "symbol": "MTK",
      "totalSupply": "1000000",
      "contractAddress": "0x1234567890abcdef...",
      "decimals": 18,
      "bankId": 1
    }
  }
}
```

#### GET `/tokens/:tokenId`

Get token details.

**Headers:** `Authorization: Bearer <token>`

**Response (200):**
```json
{
  "success": true,
  "data": {
    "token": {
      "id": 1,
      "name": "My Token",
      "symbol": "MTK",
      "totalSupply": "1000000",
      "contractAddress": "0x1234567890abcdef...",
      "decimals": 18,
      "createdAt": "2024-01-15T10:30:00Z",
      "bank": {
        "name": "My Digital Bank",
        "status": "active"
      }
    }
  }
}
```

#### GET `/tokens/banks/:bankId/tokens`

Get all tokens for a bank.

**Headers:** `Authorization: Bearer <token>`

**Response (200):**
```json
{
  "success": true,
  "data": {
    "tokens": [
      {
        "id": 1,
        "name": "My Token",
        "symbol": "MTK",
        "totalSupply": "1000000",
        "contractAddress": "0x1234567890abcdef...",
        "decimals": 18,
        "createdAt": "2024-01-15T10:30:00Z"
      }
    ]
  }
}
```

### Wallet Management

#### POST `/wallets/banks/:bankId/wallets`

Create a new wallet for a bank.

**Headers:** `Authorization: Bearer <token>`

**Response (201):**
```json
{
  "success": true,
  "message": "Wallet created successfully",
  "data": {
    "wallet": {
      "id": 1,
      "walletAddress": "0xabcdef1234567890...",
      "bankId": 1
    }
  }
}
```

#### GET `/wallets/:walletId/balance`

Get wallet balance for all tokens.

**Headers:** `Authorization: Bearer <token>`

**Response (200):**
```json
{
  "success": true,
  "data": {
    "wallet": {
      "id": 1,
      "walletAddress": "0xabcdef1234567890...",
      "bankName": "My Digital Bank"
    },
    "balances": [
      {
        "tokenId": 1,
        "tokenName": "My Token",
        "tokenSymbol": "MTK",
        "contractAddress": "0x1234567890abcdef...",
        "balance": "1000.50",
        "totalSupply": "1000000"
      }
    ]
  }
}
```

#### GET `/wallets/banks/:bankId/wallets`

Get all wallets for a bank.

**Headers:** `Authorization: Bearer <token>`

**Response (200):**
```json
{
  "success": true,
  "data": {
    "wallets": [
      {
        "id": 1,
        "walletAddress": "0xabcdef1234567890...",
        "createdAt": "2024-01-15T10:30:00Z"
      }
    ]
  }
}
```

### Transaction Management

#### POST `/transactions/transfer`

Transfer tokens between wallets.

**Headers:** `Authorization: Bearer <token>`

**Request Body:**
```json
{
  "fromWalletId": 1,
  "toWalletId": 2,
  "tokenId": 1,
  "amount": "100.50",
  "type": "transfer"
}
```

**Response (201):**
```json
{
  "success": true,
  "message": "Transaction completed successfully",
  "data": {
    "transaction": {
      "id": 1,
      "fromWalletId": 1,
      "toWalletId": 2,
      "tokenId": 1,
      "amount": "100.50",
      "type": "transfer",
      "status": "completed",
      "transactionHash": "0xabcdef1234567890...",
      "executedAt": "2024-01-15T10:30:00Z"
    }
  }
}
```

#### GET `/transactions/wallet/:walletId/history`

Get transaction history for a wallet.

**Headers:** `Authorization: Bearer <token>`

**Response (200):**
```json
{
  "success": true,
  "data": {
    "transactions": [
      {
        "id": 1,
        "fromWalletId": 1,
        "toWalletId": 2,
        "fromAddress": "0xabcdef1234567890...",
        "toAddress": "0x1234567890abcdef...",
        "tokenId": 1,
        "tokenName": "My Token",
        "tokenSymbol": "MTK",
        "amount": "100.50",
        "type": "transfer",
        "status": "completed",
        "transactionHash": "0xabcdef1234567890...",
        "executedAt": "2024-01-15T10:30:00Z"
      }
    ]
  }
}
```

#### GET `/transactions/:transactionId`

Get specific transaction details.

**Headers:** `Authorization: Bearer <token>`

**Response (200):**
```json
{
  "success": true,
  "data": {
    "transaction": {
      "id": 1,
      "fromWalletId": 1,
      "toWalletId": 2,
      "fromAddress": "0xabcdef1234567890...",
      "toAddress": "0x1234567890abcdef...",
      "tokenId": 1,
      "tokenName": "My Token",
      "tokenSymbol": "MTK",
      "amount": "100.50",
      "type": "transfer",
      "status": "completed",
      "transactionHash": "0xabcdef1234567890...",
      "executedAt": "2024-01-15T10:30:00Z"
    }
  }
}
```

## Error Responses

### 400 Bad Request
```json
{
  "success": false,
  "error": "Validation failed",
  "errors": [
    {
      "field": "email",
      "message": "Must be a valid email address"
    }
  ]
}
```

### 401 Unauthorized
```json
{
  "success": false,
  "error": "Access denied. No token provided."
}
```

### 404 Not Found
```json
{
  "success": false,
  "error": "Resource not found"
}
```

### 429 Too Many Requests
```json
{
  "success": false,
  "error": "Rate limit exceeded"
}
```

### 500 Internal Server Error
```json
{
  "success": false,
  "error": "Internal server error"
}
```

## Rate Limiting

The API implements rate limiting to prevent abuse:

- **Limit:** 100 requests per 15 minutes per IP address
- **Headers:** Rate limit information is included in response headers
- **Response:** 429 status code when limit is exceeded

## Security Features

- **JWT Authentication:** Secure token-based authentication
- **Password Hashing:** bcrypt with configurable rounds
- **Input Validation:** Comprehensive request validation
- **CORS Protection:** Configurable CORS policies
- **Rate Limiting:** API rate limiting to prevent abuse
- **Audit Logging:** All actions logged for compliance

## Web3 Integration

The platform supports Web3 integration for:

- **Smart Contract Deployment:** Automatic token contract deployment
- **Blockchain Transactions:** Real blockchain transaction processing
- **Wallet Management:** Secure wallet creation and management
- **ISO 20022 Compliance:** Financial messaging standards support

## Support

For API support and questions:

- **Email:** api-support@cat3na.com
- **Documentation:** https://docs.cat3na.com
- **Status Page:** https://status.cat3na.com 