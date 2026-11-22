# 0007 Testing stack

Status: Accepted (2026-11-22)

## Context
Google's `testing-setup` skill recommends JUnit4, Robolectric, fakes over mocks, and the Compose
Preview Screenshot Testing tool, whose test-suite setup needs AGP 9.5.0-alpha03 or later. We pin
AGP 9.4.1 to match the forked playback modules.

## Decision
JUnit4; fakes first, MockK only where a fake is impossible; Turbine for flows; Robolectric for
Room and UI tests; Roborazzi on Robolectric for screenshots (TV qualifier and phone sizes);
Compose UI tests with key events for D-pad journeys; Macrobenchmark and baseline profiles on a
Fire TV Stick; Kover for coverage reports.

## Consequences
Revisit Compose Preview Screenshot Testing once AGP 9.5 is stable and the fork has moved.

## Update (2026-11-22, ADR 0011)
AGP is no longer pinned and 9.5 is stable, so Google's tool is now available. We keep Roborazzi:
TV focus states must be captured after D-pad key events, which preview-based screenshot tests can't
do.
