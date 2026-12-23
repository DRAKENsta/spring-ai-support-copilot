# Payment methods

Ledgerly accepts Visa, Mastercard, American Express, and ACH debit for US customers. SEPA Direct Debit is available for EUR billing.

## Card declines

If a card is declined, Ledgerly retries according to the dunning schedule. Customers should update the card in Settings → Billing → Payment methods. Support cannot collect full card numbers over email or chat.

## Updating a card

A newly added card becomes the default immediately. The previous card is retained for 30 days in case the new card fails, then removed.

## 3-D Secure

European cards may require 3-D Secure. If authentication is abandoned, the invoice stays **open** and the subscription enters `past_due` after the first failed attempt.

## Currency

Each workspace bills in a single currency chosen at signup: USD, EUR, or GBP. Currency cannot be changed after the first paid invoice without creating a new workspace.
