# Proxy Server

A network of proxies that sit in front of simple key-value servers. Each server holds one key with an integer value. A client can connect to **any** proxy (over TCP or UDP) and read or change **any** key in the network. The proxies forward each request to the server that holds the key.

## How it works

1. A proxy listens on one port for both TCP and UDP.
2. On startup it contacts every address given with `-server`:
   - It works out whether the address uses TCP or UDP.
   - It sends `ID`. A plain server replies `NA`, so the proxy asks it for its key with `GET NAMES`. Another proxy replies `PROXY`, so the proxy asks it for all the keys it can reach with `GET DISTANCES NAMES`.
3. It builds a **routing table**: for each key, where to forward requests. Keys on servers it is connected to go straight to that server. Every other key goes to the neighbouring proxy with the shortest distance (fewest hops) to it.
4. It sends `NEW` to its neighbouring proxies so they add it as a neighbour, then sends `UPDATE` so every proxy in the network updates its routing table.

All proxy-to-proxy messages use TCP. A request times out after 1 second.

## Client protocol

Every request is one line of text. Clients may use TCP or UDP.

| Request | Response | Meaning |
|---|---|---|
| `GET NAMES` | `OK <n> <key>...` | All keys reachable in the network |
| `GET VALUE <key>` | `OK <value>` or `NA` | Read a key |
| `SET <key> <int>` | `OK` or `NA` | Change a key (value must be an integer) |
| `QUIT` | *(none)* | Shut down the **whole** network: every proxy and every server |

Any unknown or invalid request gets `NA`.

## Proxy-to-proxy protocol

These extend the client protocol. Proxies use them to find each other and share routes.

| Request | Response | Meaning |
|---|---|---|
| `ID` | `PROXY` | "Are you a proxy?" (Plain servers reply `NA`.) |
| `GET DISTANCES NAMES` | `OK <n> <dist>:<key>...` | Every key this proxy can reach, with its distance in hops (`1` = on a server connected to this proxy) |
| `NEW <port>` | `OK` | "Add me as a neighbour": the sender's IP plus `<port>` |
| `UPDATE <seq> <counter> <port> NAMES <n> <dist>:<key>...` | `OK` | "Here are my keys now." See below. |

**How `UPDATE` works:** the receiver stores the sender's key list (adding 1 to each distance) and rebuilds its routing table. Then it sends its own `UPDATE` to all its other neighbours, keeping `<seq>` and adding 1 to `<counter>`.
- `<seq>` is a random number that identifies one round of updates.
- `<counter>` counts how many hops the update has travelled. A proxy ignores an update if it has already seen the same `<seq>` with an equal or smaller counter. This stops updates from going round in circles.

## Running

```bash
cd src
javac *.java ProvidedServersAndClients/*.java

# Start test servers: TCP on ports 30000+ (keys t0, t1, ...) and UDP on 40000+ (keys u0, u1, ...)
./launch.sh 3

# Start proxies. Each new proxy names existing proxies and/or servers with -server.
java Proxy -port 20000 -server localhost 30000 -server localhost 40000
java Proxy -port 20001 -server localhost 20000 -server localhost 30001

# Query any proxy (TCP or UDP)
java ProvidedServersAndClients.TCPClient -address 127.0.0.1 -port 20001 -command GET VALUE u0
java ProvidedServersAndClients.UDPClient -address 127.0.0.1 -port 20000 -command SET t1 5
java ProvidedServersAndClients.TCPClient -address 127.0.0.1 -port 20000 -command QUIT
```

`quit.sh <n>` sends `QUIT` straight to the `n` TCP and `n` UDP servers that `launch.sh` started, for servers that are not connected to any proxy.
