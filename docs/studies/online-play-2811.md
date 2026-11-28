# Online play between two instances of the port (2026-11-28)

**Question:** can two instances of the recompiled game find each other over our own network (no Steam, no Valve
servers), go through the game's own online menus into a match, and fight without desyncing?

**Answer (verified on this PC, Linux, 2026-11-28):** yes, for a Ranked Match between two instances on one machine
(localhost UDP): Create Match on one, Quick Match on the other, both READY, character select, VS screen, intros and
the fight, with the game's own netcode exchanging ~122 packets per second each way on channel 1001 and the two
screens drawing the same fight frames to the end of every run (10-19 s of fight per 58 s run). Not verified: two
machines, a full match to its result screen, Android.

Plan this followed: [achievements-steam-online.md](achievements-steam-online.md), part 3 (option (c): LAN / direct IP
over our own UDP transport). Ground rules kept: each instance runs from the user's own Steam install, nothing
connects to Steam or Valve, no protection is touched, no game content in git.

![Both instances: lobby, VS screen, fight](../media/m18-online-two-instances.jpg)

## 1. What was built

| File | What it does |
|---|---|
| `runtime/src/net_udp.c`, `net.h` | One UDP socket (port 47610..47625, the first free one, or `USF_NET_PORT`), a receive thread, a small reliable layer (per-peer sequence numbers, in-order delivery, cumulative acks, resend every 40 ms, give-up after 10 s with a new stream), the address book (account id -> address), searches sent to `USF_NET_PEER` addresses, the other local ports and the LAN broadcast. Player id `USF_NET_ID` (else a random id kept in `<data>/net_id.txt`), name `USF_NET_NAME`. |
| `runtime/src/steam_matchmaking.c` | `ISteamMatchmaking009`: all the methods the game calls, exact argument counts. |
| `runtime/src/steam_lobbies.c`, `steam_lobby.h` | The lobby tables and their wire form; the owner's process is the authority and sends the whole state to every member after each change; callbacks 505 / 506 / 507 from the differences; searches with the game's filters. |
| `runtime/src/steam_networking.c` | `ISteamNetworking005`: P2P packets per channel over the transport (send types 2/3 reliable, 0/1 datagrams), `P2PSessionRequest_t`, a per-channel packets/s log line. |
| `runtime/src/steam_user.c` | `ISteamUser017`, `ISteamFriends014`, `ISteamUtils006` (moved out of `hle_steam.c`): the network's CSteamID and name, other players' names from the lobbies, `IsUserInSource`, voice "no data", polled call results. |
| `runtime/src/steam_leaderboards.c` | Leaderboards (ranked matches look them up before the character select): found, empty, uploads succeed. |
| `runtime/src/hle_steam.c` | **Call results**: `SteamAPI_RegisterCallResult`, a handle per async call, delivery through `CCallResult::Run(p, bIOFailure, hCall)` (vtable slot 0); the queue is thread-safe. Interfaces are built with exact argument counts per method (`SteamMethod.nargs`). |
| `runtime/src/hle_xinput.c` | Test scripts: `USF_INPUT` ranges can repeat (`1000-1600/40:A`) and count from runtime events (`joined+90-96:A`): `lobby`, `joined`, `entered`, `battle`. |
| `runtime/src/hle_k32_misc.c` | Test switch `USF_TIMESCALE=k` (`USF_TIMESCALE_UNTIL=event`): the game's clocks run k times faster until the event, then at normal speed. |
| `runtime/src/d3d9/dxvk_present.c` | `USF_SCENE_HASH=frames`: a hash of the screen's middle band per listed frame; `USF_SHOT` accepts event-relative frames. |
| `tools/net_pair_test.sh`, `tools/net_sync_check.py` | The test below, and the comparison of the two instances' scene hashes. |

Online play is off unless `USF_NET=1`, `USF_NET_ID` or `USF_NET_PEER` is set: then the offline layer behaves as
before (only leaderboards and call results are new for everybody).

## 2. What the game does online (read from its calls)

The path tested: Main menu -> Multiplayer Battle (the game first asks for its benchmark result, `SystemRank` in
`config.ini`, and shows a network notice) -> Ranked Match -> Create Match / Quick Match.

1. **Create Match** (host): `CreateLobby(3 = invisible, 2)`; on `LobbyCreated_t` it checks `GetLobbyOwner` against
   `GetSteamID`, then `SetLobbyData` `SlotPublicMax/Open`, `SlotPrivateMax/Open`, `Name`, `OwnerId` (the 64-bit
   CSteamID in hex) and about 25 numeric `SearchKey<n>` values (mode, rounds, region, version...).
2. **Quick Match** (joiner): numerical filters (`SlotPublicOpen >= 1`, `SearchKey0/1/2/8/13/14/15/22/24 == ...`),
   `RequestLobbyList`, up to 6 tries. Invisible lobbies (type 3) **are** returned by searches, as in Steam ("returned
   by search, but not visible to friends"). For each lobby found it measures the ping with the QoS messages on channel
   1003 (`SteamQosReq` / `SteamQosAns`, 2-3 packets each way), then `JoinLobby`.
3. **In the lobby:** `IsUserInSource(user, lobby)`, `RequestUserInformation`, `SetPlayedWith`, the host rewrites the
   slot counts; the Comsys handshake on channel 1001 (reliable, 4-214 bytes) and a keep-alive on channel 1002
   (22 bytes, 1 per second each way). **Both** players must select READY; ~250 frames later the character select
   loads.
4. **Character select -> VS -> fight:** `FindOrCreateLeaderboard("LEADER_BOARD_SWAN_PLAYER_POINT_ALL")`, then one per
   character (`..._BATTLE_POINT_JURI_ALL`), `GetLeaderboardName`. In the fight the input stream on channel 1001 runs
   at 117-125 packets/s each way (~2.1 KB/s), reliable (type 2), 4-26 bytes each; delay-based lockstep as expected.

### Findings that cost time

- **The call-site table is wrong for Steam calls that pass a CSteamID by value.** The game copies the 8 bytes with
  `sub esp, 8; mov [esp], ...`, which `tools/funcs/callsites.py` does not count (e.g. 0x4f45b4: table 0, real 16;
  0x4f5736: table 8, real 16). The method then popped too little, the caller's `pop esi` read a stack slot, and the
  game crashed later on a garbage `this` (a lobby id made of text). Fix: every Steam method now has its exact
  argument count from the SDK header (`steam.h`, `ARGS_SITE` only where unsure).
- `ISteamFriends014` slot 20 is `IsUserInSource` (4 dwords at both call sites), confirming the one-slot shift from
  slot ~10 noted in the earlier study; `SetPlayedWith` 26, `RequestUserInformation` 31, `SetRichPresence` 37.
- `ISteamUserStats011` leaderboards are two slots later than the public header (22 `FindOrCreateLeaderboard`,
  24 `GetLeaderboardName`, ...). Without a call result the game waits; `GetLeaderboardName` returning NULL crashed
  both instances (it compares the name).
- Call results were never delivered before (`RegisterCallResult` was a no-op): the online menus depend on them
  (`LobbyCreated_t`, `LobbyMatchList_t`, `LobbyEnter_t`, `LeaderboardFindResult_t`).

## 3. The wire protocol (ours, between builds of the port)

Every datagram: 20-byte header (`"U4NT"`, version 1, type, reliable flag, sequence, sender account, stream nonce),
then the body. Types: `ACK`, `QUERY` (search), `INFO` (one lobby's state), `JOIN`, `JOIN_FAIL`, `STATE` (the whole
lobby: id, owner, type, limit, joinable, data, members with name, address and member data), `LEAVE`, `MEMBER_DATA`,
`CHAT`, `P2P` (channel, send type, bytes). The owner answers searches only for joinable lobbies of type 2 or 3.
Members learn each other's addresses from the owner's member list (the address the owner saw).

## 4. The test

`sh tools/net_pair_test.sh <work dir> [binary]`: two instances at once, headless and muted, `nice -n 19`, 58 s,
each with its own copy of the data folder and its own script (`USF_INPUT`), ids 1 / 2, names Ryu-PC1 / Ken-PC2.
The menus run at twice the speed until the match's input stream starts (`USF_TIMESCALE=2`,
`USF_TIMESCALE_UNTIL=battle`), otherwise the fight does not fit in 58 s (the boot and menus alone take ~45 s at
normal speed); the fight itself runs at normal speed. Earlier runs without the time scale (t5-t9) went through the
lobby, READY, character select, VS screen and intros at normal speed.

| Run | Lobby created / joined (frame) | Match stream from | Fight frames hashed | Instance-1 frames with a twin on instance 2 | Last twin |
|---|---|---|---|---|---|
| t12 | 1900 / 2078 | frame 3978, 38.6 s | 1150 / 1167 | 307 (26.7%), offsets -10 / -9 | 2 frames before the end |
| t13 | 1900 / 2113 | frame 4083, 39.9 s | 1059 / 1057 | 239 (22.6%) | 2 frames before the end |
| t14 | 1900 / 2078 | frame 4080, 41.4 s | 909 / 909 | 237 (26.1%) | 3 frames before the end |
| final1 (`tools/net_pair_test.sh`, the committed network code) | 1900 / 2125 | frame 4029 | 624 / 620 | 128 (20.5%), offset +72 | the last frame (the run ended with the GPU, see 6) |

How to read it: a "twin" is a frame whose middle band (fighters and stage) hashes the same on both instances. A
desync cannot heal, and the twins keep coming to the very end of every run (100-118 in the last 300 frames), so
the two simulations agreed for the whole fight. The pixel diff of one twin pair shows only the "YOU" markers
differing (below). Not every frame has a twin (20-27%): long stretches without one fall in the intros' cinematic
camera, and in the fight a side that waits for the other's input presents frames the other side never draws, and
some stage animation follows the presented frames. A tighter check (a hash of the game's battle state per
simulation frame) needs the fighters' structures located first.

![The same fight frame on both instances; right: the difference x8 (only the "YOU" markers)](../media/m18-online-same-frame-diff.jpg)

Packets per second per channel, from the logs (`usf: p2p` lines): lobby phase ch1003 2-3 each way once (QoS),
ch1001 6-12/s for 2 s (handshake), ch1002 1/s (keep-alive); fight ch1001 117-125/s each way, 2.0-2.3 KB/s.

## 5. Limits

- **NAT:** none crossed. Works on one machine and on a LAN (broadcast to ports 47610..47625, or `USF_NET_PEER`); over
  the Internet only with a forwarded UDP port or a VPN (Tailscale / ZeroTier). A rendezvous / relay server is the
  next step for that (study 3.3).
- **Windows players / real Steam:** never. Our lobbies are not Steam's; a Windows copy of the game cannot see them.
- **Android:** the code builds for Android (libmain.so linked, 2026-11-28) but was not run there; PC <-> phone needs
  the determinism work of the earlier study (3.6: libm-backed x87 operations), and phone frame pacing.
- **Host migration, invites, voice:** not done (the lobby has no owner after the host leaves; voice answers "no
  data").
- **One address per member:** when the host and a member run on one machine and a third player is on another, the
  third gets the member's loopback address. Two players work in every case.
- Tested: Ranked Match only. Endless Battle, Team Battle, Tournament and Online Training use the same calls, not run.
  The end of a match (result screen, points upload, replay upload) was not reached in a 58 s run.

## 6. An incident during the last runs

At 00:36:36 (2026-11-28), during the final run, the laptop's NVIDIA GPU dropped off the PCI bus (kernel: `NVRM: Xid 79,
GPU has fallen off the bus`); instance 1 got `VK_ERROR_DEVICE_LOST` 10 s into the fight and the run after it found
no GPU. Xid 79 is a hardware / power event (the two instances with per-frame read-backs were the GPU's load at the
time, and other projects were compiling); the GPU comes back after a reboot. No more runs were made after it.

## 7. Next

1. Locate the fighters' structures and hash the battle state per simulation frame (a strict desync check, also for
   PC <-> Android).
2. A full match to the result screen (to see the post-match Steam calls: stats, points, replay upload).
3. Two machines on the LAN, then the launcher fields (name, host address) on PC and Android.
4. Rendezvous + relay server for the Internet (study 3.3).
