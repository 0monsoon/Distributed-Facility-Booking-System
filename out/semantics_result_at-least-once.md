# Semantics: at-least-once

## BOOK

- slot: (2, 17, 0, 17, 30)
- results: success=1, error=2, timeout=0
- unique_booking_ids: [1]

| # | type | text |
|---|---|---|
| 1 | success | Booking ID: 1 |
| 2 | error | Booking failed: facility not found or time conflict |
| 3 | error | Booking failed: facility not found or time conflict |

## EXTEND

- booking_id: 1
- extend_minutes: 30
- results: success=3, error=0, timeout=0

| # | type | text |
|---|---|---|
| 1 | success | Extended Booking ID: 1 by 30 minutes |
| 2 | success | Extended Booking ID: 1 by 30 minutes |
| 3 | success | Extended Booking ID: 1 by 30 minutes |

## CANCEL

- results: success=1, error=2, timeout=0

| # | type | text |
|---|---|---|
| 1 | success | Canceled Booking ID: 1 |
| 2 | error | Booking not found: 1 |
| 3 | error | Booking not found: 1 |
