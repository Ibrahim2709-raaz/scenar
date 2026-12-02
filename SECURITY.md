# Security policy

## Supported versions

SCENAR is a hackathon prototype and is not approved for production emergency-service or medical use. Security fixes are applied to the latest code on `main`.

## Reporting a vulnerability

Please do not open a public issue for a vulnerability that could expose personal information, bypass consent controls, reveal backend credentials, or misuse the experimental Bluetooth beacon.

Report the issue privately through GitHub's **Report a vulnerability** feature when available, or contact the repository owner through the public contact method on their GitHub profile. Include:

- the affected component and version or commit;
- clear reproduction steps;
- the potential impact; and
- any suggested mitigation.

Do not include real emergency, medical, location, or identity data in a report. Use synthetic test data only.

## Scope reminder

SCENAR does not contact emergency services. Dispatch, contact notifications, facilities, and responder states are simulations. The BLE rescue mode is experimental and should not be relied on for safety-critical communication.
