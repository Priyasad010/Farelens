import type { ErrorRequestHandler, RequestHandler } from 'express';
import { Prisma } from '@prisma/client';
import { ZodError } from 'zod';
import { HttpError } from '../lib/httpError';

/** Error body shape for every non-2xx response: { error: { code, message, details? } }. */
function errorBody(code: string, message: string, details?: unknown) {
  return { error: { code, message, ...(details === undefined ? {} : { details }) } };
}

export const notFoundHandler: RequestHandler = (req, _res, next) => {
  next(new HttpError(404, `No route for ${req.method} ${req.path}`, 'not_found'));
};

/**
 * Last middleware. Express 5 forwards rejected promises from async handlers
 * here, so route handlers can simply throw.
 */
export const errorHandler: ErrorRequestHandler = (err, req, res, _next) => {
  if (err instanceof ZodError) {
    res.status(400).json(errorBody('validation_error', 'Invalid request', err.flatten()));
    return;
  }
  if (err instanceof HttpError) {
    res.status(err.status).json(errorBody(err.code, err.message));
    return;
  }
  // Malformed JSON or oversized body from express.json().
  if (typeof err === 'object' && err !== null && 'type' in err) {
    const type = (err as { type: unknown }).type;
    if (type === 'entity.parse.failed') {
      res.status(400).json(errorBody('invalid_json', 'Request body is not valid JSON'));
      return;
    }
    if (type === 'entity.too.large') {
      res.status(413).json(errorBody('payload_too_large', 'Request body is too large'));
      return;
    }
  }
  if (err instanceof Prisma.PrismaClientKnownRequestError && err.code === 'P2025') {
    res.status(404).json(errorBody('not_found', 'Record not found'));
    return;
  }

  console.error(`[${req.method} ${req.originalUrl}]`, err);
  res.status(500).json(errorBody('internal_error', 'Internal server error'));
};
