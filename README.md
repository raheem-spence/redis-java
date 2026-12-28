# Mini Redis
A miniature in-memory key-value data store built in Java that works with the real `redis-cli`.

## Features
Supports the following:
- Many clients connecting at once
- PING
- ECHO
- SET and GET with expiry

## How to run
```
# terminal 1
$ ./your_program.sh

# terminal 2
$ redis-cli PING
PONG
$ redis-cli SET chocolate milkshake PX 5000
OK
$ redis-cli GET chocolate
"milkshake"
# wait 5 seconds
$ redis-cli GET chocolate
(nil)
```

## How it works
- Connections:
  - ServerSocket acts as the front door listening for client connection requests with accept() and hands each client connection a Socket and their own thread to handle requests
    
- Parsing:
  - The RESP (Redis Serialization Protocol) array is split into parts on the `\r\n` (CRLF) delimiter
  - The command sits at parts[2] and the arguments sit every 2 indices away
      ```
      RESP:  *3\r\n$3\r\nSET\r\n$3\r\nfoo\r\n$3\r\nbar\r\n
      parts: ["*3", "$3", "SET", "$3", "foo", "$3", "bar"]
      ```
      
- Storage:
  - ConcurrentHashMap is used because it's thread-safe meaning it allows multiple threads to read and write simultaneously without corrupting any data.
    
- Expiry:
  - The ConcurrentHashMap stores strings as keys and Java records as values which contain two fields: the value as string, and the expires-at which is the current time in milliseconds + PX (or EX for seconds which is converted into milliseconds).
  - Keys with no expiry store `-1`
  - The expiry is checked when fetching a value using GET.
  - If an object in the ConcurrentHashMap has expired, it is removed using remove(Object key, Object value) instead of remove(Object key) so it only removes the exact entry that was checked so a new SET from another client at the same moment isn't wiped out.

## What I'd add next
- an event loop instead of thread-per-client
- a real RESP parser for partial reads
- persistence

## Built with
Java, CodeCrafters "Build Your Own Redis" challenge
