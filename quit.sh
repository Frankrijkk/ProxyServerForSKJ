#!/bin/bash
num=$1

for (( i=0; i<$num; i++ )); do
TA=$(( $i + 30000 ))
UA=$(( $i + 40000 ))
java src/ProvidedServersAndClients/TCPClient -address 127.0.0.1 -port "$TA" -command QUIT
java src/ProvidedServersAndClients/UDPClient -address 127.0.0.1 -port "$UA" -command QUIT
done

