# Invoices and the billing cycle

Ledgerly generates invoices on the **subscription anniversary date**, not on the first of the calendar month.

## Invoice numbers

Invoice numbers follow the pattern `INV-YYYY-NNNNNN`, for example `INV-2026-000184`. Support agents should ask for this number before discussing a charge.

## Payment terms

Self-serve invoices are due **on receipt**. Scale customers on invoicing terms have **Net 15** by default. Net 30 is available only after finance approval.

## Failed invoice delivery

If the billing contact email bounces, Ledgerly retries delivery for 72 hours and then flags the account in the admin console. The invoice itself remains payable.

## Credit notes

A credit note is issued when a charge is reversed after the invoice has been finalized. Credit notes use the prefix `CN-` and always reference the original invoice number.
