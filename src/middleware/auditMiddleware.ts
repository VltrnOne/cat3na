import { Request, Response, NextFunction } from 'express';
import { logger } from '../utils/logger';
import { AuthRequest } from './authMiddleware';

export const auditMiddleware = (
  req: AuthRequest,
  res: Response,
  next: NextFunction
): void => {
  const startTime = Date.now();

  // Override res.end to capture response data
  const originalEnd = res.end;
  res.end = function(chunk?: any, encoding?: any) {
    const duration = Date.now() - startTime;
    // Log audit information
    logger.info({
      type: 'audit',
      method: req.method,
      url: req.originalUrl,
      statusCode: res.statusCode,
      duration,
      userId: req.user?.id,
      userEmail: req.user?.email,
      ipAddress: req.ip,
      userAgent: req.get('User-Agent'),
      timestamp: new Date().toISOString(),
    });
    // Call the original end and return its result
    // @ts-ignore
    return originalEnd.apply(this, [chunk, encoding]);
  };

  next();
}; 