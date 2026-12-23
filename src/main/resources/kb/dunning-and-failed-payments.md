# Dunning and failed payments

When a payment fails, the subscription status becomes `past_due`.

## Retry schedule

Ledgerly retries a failed payment on **day 1, day 3, and day 7** after the original due date.

## Customer emails

Dunning emails go out on each retry day. The day-7 email warns that the workspace will be locked.

## Lock and cancellation

If payment is still outstanding on **day 10**, the workspace is locked: invoice sending is disabled, but historical invoices remain readable.

If payment is still outstanding on **day 21**, the subscription is canceled. Data is retained for 90 days.

## Restoring access

Paying the open invoice restores access immediately. Support should not manually unlock a workspace unless finance confirms the payment.
