# The AWOL Link protocol

AWOL Link is how apps talk to a Valerion projector over the home network. It's a PJLink-style
text protocol: a TCP session on port 4352, with a UDP broadcast search on the same port. The
projector needs AWOL Link turned on (All Settings → Inputs → External Inputs → AWOL Link) and
firmware `V0000.01.00E.Q0718` or newer.

## What's in this folder

| File | What it is |
|---|---|
| [`field-notes.md`](field-notes.md) | **Start here.** What real projectors do, measured while building VMote: sign-in, standby and waking, locked settings, volume, and the places the official tables are wrong or silent |
| [`compatibility.md`](compatibility.md) | What works on each VisionMaster model, and where each fact comes from |
| [`awol-link-command-set.csv`](awol-link-command-set.csv) | AWOL's official command list (102 rows) |
| [`awol-link-response-data.csv`](awol-link-response-data.csv) | AWOL's official replies and error codes (226 rows) |
| [`awol-link-sinf-codes.csv`](awol-link-sinf-codes.csv) | AWOL's official codes for the `%3SINF` signal reading, received from AWOL support |

## Where the tables come from

The two main CSV files were exported from the spreadsheet Valerion links from
[What is AWOL Link?](https://support.valerion.com/hc/en-us/articles/17088458288143-What-is-AWOL-Link).
Every command VMote sends (`net/AwolCommand.kt`) and every reply it decodes
(`net/AwolResponse.kt`, `net/StatusFormatting.kt`) was checked against them character by
character.

## Known problems in the official tables

- **`%3MOTN` labels.** The Command Set tab labels values 3, 4 and 5 as Standard, Smooth and
  Smooth. The Response Data tab says Clear, Standard and Smooth. Response Data is correct; it
  matches the projector's own menu.
- **`%3ASPR` is listed as read-only.** Setting it works. The values are in the
  [field notes](field-notes.md#aspect-ratio).
- **The security code sign-in** isn't the standard PJLink one. See the
  [field notes](field-notes.md#the-security-code).

Nothing here is official AWOL or Valerion documentation beyond the three CSV files.
