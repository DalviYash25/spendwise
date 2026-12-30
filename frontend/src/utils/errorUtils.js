/**
 * Extracts a safe user-facing error message and field-level error map from an
 * Axios error matching SpendWise's standardized ApiError JSON shape.
 */
export function extractApiError(error, fallbackMessage = 'Something went wrong. Please try again.') {
  const response = error?.response;
  if (!response) {
    if (error?.code === 'ERR_CANCELED' || error?.name === 'CanceledError') {
      return { canceled: true, status: 0, code: 'CANCELED', message: '', fieldErrors: {} };
    }
    return {
      canceled: false,
      status: 0,
      code: 'NETWORK_ERROR',
      message: 'Unable to reach the SpendWise server. Please check your connection and try again.',
      fieldErrors: {},
    };
  }

  const data = response.data || {};
  const status = response.status;
  const code = data.code || '';
  const fieldErrors = {};

  if (Array.isArray(data.fieldErrors)) {
    for (const fe of data.fieldErrors) {
      if (fe?.field && fe?.message) {
        fieldErrors[fe.field] = fe.message;
      }
    }
  }

  let message = data.message || fallbackMessage;
  if (status === 429) {
    const retryAfter = response.headers?.['retry-after'];
    message = retryAfter
      ? `${data.message || 'Too many requests.'} Please wait ${retryAfter}s before retrying.`
      : data.message || 'Too many requests. Please wait briefly before trying again.';
  } else if (status === 403 && !data.message) {
    message = 'Your request could not be authorized. Refresh the page and try again.';
  } else if (status === 500) {
    message = data.traceId
      ? `An unexpected server error occurred (ref: ${data.traceId}). Please try again.`
      : 'An unexpected server error occurred. Please try again.';
  }

  return {
    canceled: false,
    status,
    code,
    message,
    traceId: data.traceId || null,
    fieldErrors,
  };
}

export function isCanceledError(error) {
  return error?.name === 'CanceledError' || error?.code === 'ERR_CANCELED';
}
