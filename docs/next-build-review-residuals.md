# Next Kotlin employee build: open r3 review items

These items are accepted for the next build, not implemented in 2.27.14. The r3 review did not authorize a build or server cleanup.

1. Remove the inert private-messages client route: `DmScreen`, `dmPeers`, `dmLoad`, `sendDm`, and models, route, imports and plumbing only used by that route. Check for references before removal. Keep shared team-chat refusal handling and the team-chat route. Update `docs/parity-checklist.md` row 17 (line 45 in 2.27.14) after the code change to describe team chat only. Do not remove server objects as part of this client task.
2. Group local refusals using the stored reason code, not the rendered sentence. Distinct known codes that render the same text must stay separate. Check a deliberate fallback for old rows without a code so it cannot silently combine unknown causes. Keep newest timestamp, per-group acknowledgment and local persistence. Add a regression test for two reason codes with identical displayed text.
3. Narrow the 409/23505 outbox duplicate shortcut in `GsRepository.kt` (line 1345 in 2.27.14).
   - **Advance:** Never take the silent-drop shortcut. Identify an advance from the queued operation (`chain_new` with an advance payload, including its existing default). Record every duplicate-key refusal and show it to the employee. Use the existing same-day sentence only when the existing same-day check matches; a bare `23505` can come from another constraint. Any other advance duplicate-key refusal gets a generic visible refusal, including renamed, generic, and unknown messages.
   - **Attendance:** Leave the existing 409/23505 handling unchanged. A second tap for an already-stored check-in remains idempotent and creates no refusal-history entry.
   - **Local retention (main agent decision):** Do not store raw server response bodies. Keep the processed sentence and reason name, as in 103. An HTTP status or machine error code may be recorded if it helps diagnosis. Changing raw-body retention requires Mohammed's decision.
   - Cover the existing same-day matches, an advance `23505` from another or unknown constraint, and an attendance duplicate that creates no history entry.

For the next independently cleared review cut, include the corrected `supabase/advance-once-per-day.sql` as a reference for the reviewer. Review only; inclusion does not authorize execution. Do not change r3 or the withdrawn archives.
