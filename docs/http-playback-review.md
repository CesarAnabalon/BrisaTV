# Playing unencrypted (HTTP) streams: options

Status: **decided**. Since 0.2.3 BrisaTV plays HTTP streams from any host (option B, without a switch), at the owner's
request and against the recommendation below. Playlists, guides and artwork still require HTTPS, except for the home
server playlist. The rest of this document is the analysis written for 0.2.1, when only HTTPS streams were played.

## What plain HTTP exposes

- **Privacy:** the internet provider, the owner of the Wi-Fi and every network in between see which channel is watched,
  when and for how long. With HTTPS they only see the host.
- **Integrity:** any of them can replace the video or its playlist. A forged playlist makes the TV request other
  addresses, including ones inside the home network, and feeds crafted data to the media decoders, which have a history
  of memory-safety bugs. TV boxes often stop receiving security updates.
- **Credentials:** tokens in the address travel in the clear.

Watching a public channel is low in sensitivity; the integrity risk is the one that matters.

## Two layers have to agree

1. **Platform:** `network_security_config.xml` decides per host. Hosts are fixed when the app is built, so it cannot
   express "the hosts of this playlist" or "the channels the viewer approved".
2. **App:** `NetworkPolicy.allowsStream`, checked when tuning and again by the player's data source for every playlist,
   segment and key it requests.

## Options

| | A. Opt-in per channel | B. Global switch | C. HTTPS proxy on the HomeLab |
|---|---|---|---|
| Viewer | Confirms a warning once per channel | One switch in Sources | Nothing to decide |
| Platform layer | Cleartext must be allowed for **all** hosts | Same as A | Stays closed |
| App layer | Allow only the approved channel, and only the hosts its playlist refers to | Allow every stream | Unchanged: HTTPS only |
| Path left unencrypted | TV to broadcaster | TV to broadcaster | Server to broadcaster |
| Tampering reaches the TV | Yes, for approved channels | Yes, for all of them | Yes, but the server can validate it and only it talks to unknown hosts |
| Cost | Medium: approvals, host tracking, warnings | Low | High: certificate the TV trusts, rewriting of HLS playlists, bandwidth, upkeep |
| Main risk | The platform no longer backs up the app's check | Habitual exposure nobody remembers enabling | An open relay if it accepts arbitrary addresses |

Notes on C: the proxy must accept only channel ids from the master playlist, never addresses, and refuse private ranges
after resolving names. The certificate should come from a public authority for a domain name that resolves to the server;
installing a private authority on each TV is fragile. It relays every viewer's video through the home connection. Whether
a stream may be relayed also depends on the rights of its broadcaster.

## Recommendation

1. First, look for HTTPS addresses for the HTTP channels that are really wanted. Many broadcasters offer both, and it
   needs no change in the app.
2. If some remain, choose **C** limited to a short, reviewed list of channels. It keeps both layers of the app closed.
3. If a proxy is not wanted, choose **A**, accepting that the platform layer opens for all hosts and the app's check
   becomes the only barrier. It needs tests for redirects and for HTTPS playlists that refer to HTTP segments.
4. Do not choose **B**.
