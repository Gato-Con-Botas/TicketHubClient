import http from 'node:http';
import { randomUUID } from 'node:crypto';

const PORT = Number(process.env.PORT ?? 4242);
const intents = new Map();

function send(res, status, body) {
  res.writeHead(status, { 'content-type': 'application/json' });
  res.end(JSON.stringify(body));
}

async function readBody(req) {
  const chunks = [];
  for await (const chunk of req) chunks.push(chunk);
  return Buffer.concat(chunks).toString('utf8');
}

const server = http.createServer(async (req, res) => {
  const url = new URL(req.url, `http://127.0.0.1:${PORT}`);
  const path = url.pathname;

  if (req.method === 'GET' && path === '/health') {
    return send(res, 200, { status: 'UP' });
  }

  if (req.method === 'POST' && path === '/v1/payment_intents') {
    const raw = await readBody(req);
    const params = new URLSearchParams(raw);
    const paymentMethod = params.get('payment_method') ?? '';
    const amount = Number(params.get('amount') ?? 0);
    const currency = params.get('currency') ?? 'mxn';
    const manual = params.get('capture_method') === 'manual';

    if (paymentMethod === 'pm_card_chargeDeclined') {
      return send(res, 402, {
        error: {
          type: 'card_error',
          code: 'card_declined',
          decline_code: 'generic_decline',
          message: 'Your card was declined.',
          payment_intent: {
            id: `pi_declined_${randomUUID().replaceAll('-', '').slice(0, 16)}`,
          },
        },
      });
    }

    if (paymentMethod === 'pm_card_insufficientFunds') {
      return send(res, 402, {
        error: {
          type: 'card_error',
          code: 'card_declined',
          decline_code: 'insufficient_funds',
          message: 'Your card has insufficient funds.',
          payment_intent: {
            id: `pi_declined_${randomUUID().replaceAll('-', '').slice(0, 16)}`,
          },
        },
      });
    }

    const id = `pi_mock_${randomUUID().replaceAll('-', '').slice(0, 20)}`;
    const metadata = {};
    for (const [k, v] of params.entries()) {
      if (k.startsWith('metadata[') && k.endsWith(']')) {
        metadata[k.slice(9, -1)] = v;
      }
    }

    const intent = {
      id,
      object: 'payment_intent',
      amount,
      currency,
      payment_method: paymentMethod,
      status: manual ? 'requires_capture' : 'succeeded',
      metadata,
    };
    intents.set(id, intent);
    return send(res, 200, intent);
  }

  const captureMatch = path.match(/^\/v1\/payment_intents\/([^/]+)\/capture$/);
  if (req.method === 'POST' && captureMatch) {
    const intent = intents.get(captureMatch[1]);
    if (!intent) {
      return send(res, 404, { error: { type: 'invalid_request_error', code: 'resource_missing' } });
    }
    intent.status = 'succeeded';
    return send(res, 200, intent);
  }

  const cancelMatch = path.match(/^\/v1\/payment_intents\/([^/]+)\/cancel$/);
  if (req.method === 'POST' && cancelMatch) {
    const intent = intents.get(cancelMatch[1]);
    if (!intent) {
      return send(res, 404, { error: { type: 'invalid_request_error', code: 'resource_missing' } });
    }
    intent.status = 'canceled';
    return send(res, 200, intent);
  }

  if (req.method === 'GET' && path === '/v1/payment_intents/search') {
    return send(res, 200, { object: 'search_result', data: [] });
  }

  return send(res, 404, { error: { type: 'invalid_request_error', message: `Not found: ${req.method} ${path}` } });
});

server.listen(PORT, '0.0.0.0', () => {
  console.log(`stripe-mock escuchando en puerto ${PORT}`);
});
