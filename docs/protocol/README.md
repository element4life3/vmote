# AWOL Link protocol source

These two CSVs are the authoritative source for every command string in
`net/AwolCommand.kt` and every response mapping in `net/AwolResponse.kt` and
`ui/LensStatusScreen.kt`. They were exported from the spreadsheet Valerion links
from [What is AWOL Link?](https://support.valerion.com/hc/en-us/articles/17088458288143-What-is-AWOL-Link),
and every code in the app was verified against them character by character.

- `awol-link-command-set.csv` — outbound commands (102 rows)
- `awol-link-response-data.csv` — replies and error codes (226 rows)

Transport: UDP, port 4352, plain ASCII, sent to the projector's LAN IP. The
projector must have AWOL Link enabled (All Settings → Inputs → External Inputs →
AWOL Link) and firmware `V0000.01.00E.Q0718` or newer.

One known contradiction in the source: the Command Set tab labels `%3MOTN` values
3/4/5 as Standard/Smooth/Smooth, while the Response Data tab labels them
Clear/Standard/Smooth. The app follows Response Data, since that is what the
projector reports back on query — see the comment in `AwolCommand.kt`.
