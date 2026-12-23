# Billing webhooks

Ledgerly sends HTTPS webhooks for billing events. Each payload is signed with HMAC-SHA256 using the workspace webhook secret.

## Signature header

Verify the `Ledgerly-Signature` header. The signed payload is `timestamp.body`. Reject events older than **5 minutes**.

## Important events

- `invoice.finalized`
- `invoice.paid`
- `invoice.payment_failed`
- `subscription.updated`
- `subscription.canceled`
- `refund.succeeded`

## Retries

Failed webhook deliveries retry for **24 hours** with exponential backoff. After that the event is marked `exhausted` and can be replayed from the developer console.

## Idempotency

Consumers must treat `event.id` as an idempotency key. Ledgerly may deliver the same event more than once.
