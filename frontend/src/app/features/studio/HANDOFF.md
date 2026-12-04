# Persistent Morality Studio handoff

Production [STUDIO_DATA](./services/studio-data.ts) now selects [HttpStudioDataService](./services/http-studio-data.ts), using authenticated `/api/experiences` endpoints. The proposed `/api/studio/experiences` routes are obsolete. Demo persistence exists only in [services/testing/](./services/testing/), explicitly provided by tests.

See the [verification and integration report](../../../../../docs/reports/PERSISTENT_STUDIO_REPORT.md).

## Dependencies

1. Agent 1's canonical auth commit `5f235ea344a54c4f2acbf31dbeb8c8c81d5b3a06` is an ancestor of this branch. There is no duplicate authentication implementation or additional route/provider wiring in the Studio commit.
2. Deploy Agent 2's API alignment commit `38733d33579fa1e58e0de59fd8956605c0f6ea79` and its additive migration before using this frontend against the shared server. Backend source remains owned by that branch; the baseline backend here cannot supply metadata/counts/reorder.
3. Keep null scene counts unavailable until the coordinator wires real Scene repository counts. Do not fabricate zero. Publishing, media uploads and playback are outside this CRUD feature.

All work remained on `feature/persistent-studio`. Global styling, dependency versions and persistent volumes were preserved. Public demonstration experiences are outside private Studio persistence.
