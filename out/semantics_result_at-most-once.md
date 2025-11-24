# Semantics: at-most-once

## BOOK

- slot: (6, 14, 0, 14, 30)
- results: success=3, error=0, timeout=0
- unique_booking_ids: [1]

| # | type | text |
|---|---|---|
| 1 | success | Booking ID: 1 |
| 2 | success | Booking ID: 1 |
| 3 | success | Booking ID: 1 |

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

- results: success=3, error=0, timeout=0

| # | type | text |
|---|---|---|
| 1 | success | Canceled Booking ID: 1 |
| 2 | success | Canceled Booking ID: 1 |
| 3 | success | Canceled Booking ID: 1 |
