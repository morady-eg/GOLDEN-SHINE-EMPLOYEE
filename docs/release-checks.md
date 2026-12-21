# Pre-release render checks

Every defect below was found by looking at a render, not by reading code. Each one is written as
something you can see in an image and fail. Run the whole list against the renders of the commit you
are about to publish, before the APK leaves the machine. A row is either **pass** (you looked and the
image is right) or **fail** (the image shows the defect) — there is no "probably fine".

The renders come from `:app:recordPaparazziDebug`. The gate is a person looking at every image and
answering each row. If a screen has no render in this batch, the row it belongs to is **fail**, not
"not applicable".

| # | Check | What you look at | How it fails |
|---|-------|------------------|--------------|
| R1 | No label clipped inside a tile | Every counter tile, chip and badge: the label's bottom edge and the tile's bottom edge | A letter or the last word is cut by the tile's edge (found on «غياب» in the attendance summary) |
| R2 | No label cut by a field border | The expenses amount field, and any outlined field with a label | The label sits on the border line and the border crosses the letters (found on «المبلغ (جنيه)») |
| R3 | Every caption says what it counts | Any small grey line next to a number: month summary, list headers, tiles | The line names a number without saying what it is («10 يوم»، «3 يوم») |
| R4 | No two columns collide | Any two-column block: the payslip statement, the drawer sections | A value from one column overlaps the label of the other (found on the payslip statement variant B) |
| R5 | A proportion bar divides the right total | Any bar that splits an amount: the payslip split, attendance rate | The segments do not add up to the figure named above them (found: the payslip bar split the base instead of the gross) |
| R6 | No foreign glyph inside an Arabic sentence | Every sentence that contains a number, a currency, a date | A Latin letter appears inside the Arabic («1,150g»), or a letter is doubled or dropped at the number boundary |
| R7 | Nothing looks disabled unless it is | Arrows, buttons, switches, chips | A control that works is drawn pale, grey or inside a grey pill (found on the month arrows, twice) |
| R8 | No value appears twice on one screen | The header, the hero, the footer | The same month, name or amount is printed in two places (found: the month in the card header and in the hero chip) |
| R9 | Signs sit on the correct side for the reading direction | Every signed amount: deductions, additions | The sign trails the digits on a right-to-left screen («600−» instead of «−600») |
| R10 | Nothing silently disappears after an edit | Compare this render with the previous one, block by block | A block that was there is gone and nobody asked for it (found: the net band dropped out of the payslip) |
| R11 | Every action's label describes what the tap does | Every button and dialog action | «إلغاء» closes a window in one place and deletes a request in another (found in the expenses dialog) |
| R12 | A destructive action asks first | Cancel, delete, sign out | The action fires on the first tap with nothing in front of it |
| R13 | Money that comes off the salary is in the red family | Payslip rows, account tiles, expense amounts | A deduction is printed in navy, green or grey, or a red is used for something that is not a deduction |
| R14 | The screen does not invent a figure | Any tile whose read failed | A zero or a plausible number is printed where the read did not come back; it must be «—» or a stated reason |
| R15 | The build matches the render | The DEX of the APK being published | A string from the screens in this batch is missing from the APK, so the artifact is older than the images that were approved |
| R18 | The session survives leaving the app | Cold start after the process is killed: phone closed, phone reopened | The sign-in screen appears, or the manager is asked to approve the same phone twice (found on build 6, 11 December 2026: the session was written from a background coroutine and the device id was wiped with it) |
| R19 | A read notice leaves the list an hour after it was read, and nothing unread ever disappears | الإشعارات: one unread and one read an hour ago | An unread notice is gone, or a read one is still there after the hour |
| R17 | No control the server would refuse | Every button, action and dialog confirm, read against the rule the server enforces for that row | The screen offers a tap the server will reject at that moment — the edit and cancel buttons stayed on an approved request and the RPC answered 'already decided' (found on the expenses card) |
| R16 | The version and footer match the build | The footer line at the bottom of home | The footer names a version that is not the one in the APK |

| R20 | A signed figure keeps its sign on the left inside a card, not only in a bubble | Gold's answer card, the payslip rows | The row prints «600-» instead of «-600» (found on the first Gold card render, 11 December 2026: the bubble had the mark, the card row did not) |
| R21 | A count and its noun agree in Arabic | Any sentence with a number of days, shifts or penalties | «3 يوم» or «7 يوم» instead of «3 أيام» / «يومين» / «يوم واحد» (found on the first Gold data render, 11 December 2026) |
| R23 | Text keeps its contrast in the dark render | Every card title, icon and note line in a dark image, read against the card behind it | A title or a note is drawn in a colour hardcoded for the light theme, so it is near-invisible on the dark surface (found on the attendance day cards, 11 December 2026: the day name was printed in near-black `0xFF101B26` on the dark card, and the time and place icons in `0xFFA6B2BE`) |
| R22 | Every help line Gold says is true of this build | Gold's how-to answers, read back against the screen each one names | A line teaches a rule the build does not have, or quotes a button label that is not on the screen (found on the first Gold how-to render: «مفيش شروط على شكل كلمة السر» while the server refuses under 6 characters) |

| R24 | The APK cannot install anything by itself | The APK about to be published: `aapt2 dump badging` and the manifest/DEX | REQUEST_INSTALL_PACKAGES, a boot receiver, a FileProvider, or an APK file name in the DEX means the build is a dropper again — Play Protect blocked build 91 as harmful on the owner's phone (12 December 2026) for exactly that shape. The update must open the published file inside the app and let Android's download manager and installer finish |

| R25 | A network wait never sits in front of the first screen | The load path in `GsRepository.loadLive`: every call that can wait on Google or the network | The push-token fetch waits up to 6 seconds before the first read, so a device with no Play services or a slow token answer delays the whole load (found by reading build 94 after publishing it, 12 December 2026). The fix belongs in build 95: fire the token registration in its own coroutine so the load never waits on it |

| R26 | The side menu's branding is fully visible without a swipe | Compact 20:9 drawer, with the app navigation behind it | Social badges are cut off and the Stark footer is missing because the fixed menu content overruns the drawer (owner's 2.27.13 screenshot) |
| R27 | Local refusal notices group by display text, and acknowledging one group stays local | Five same-text refusals from the current account, then acknowledge and reopen | Five lines instead of one card with count and newest time, stale acknowledgment after restart, loss of rejection history, or an empty placeholder shown alongside a notice |

## How to run it

For every source review cut after 2.27.14 review r3, follow the mandatory [source review cut checklist](review-cut-checklist.md) before packing or handing off evidence.

1. `:app:recordPaparazziDebug --offline` on the commit to publish.
2. Open every image in `app/src/test/snapshots/images/`. Every screen, every dialog, every state.
3. Walk every R-number against those images. R17 needs the server rule next to the image, not just the image. Note the image and the row for anything that fails.
4. Fix, re-render, and re-run the whole list: a fix for one row has broken another row before (R10
   came out of a fix for R3).
5. Only then build, and check R15 and R24 against the APK's own DEX and manifest before publishing.
