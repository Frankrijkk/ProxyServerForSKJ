#!/bin/bash
num="$1"
str="davnsvurbaoerubvodcjvnaerfwehobaudlvjrguwbefafdsafewafvdsdsafndsajfbljasdbfljhdsabflhjsdbfuivcbvueruhjnwakdlxcvjuirehooywfbdhjadljfdnsklfdaskfnjksda"
for (( i=0; i<$num; i++ )); do
TP=$(( $i + 30000 ))
UP=$(( $i + 40000 ))
char="t$i"
uchar="u$i"
java ProvidedServersAndClients/TCPServer -port "$TP" -key "$char" -value $(( $i + 1000 )) &
java ProvidedServersAndClients/UDPServer -port "$UP" -key "$uchar" -value $(( $i + 100 )) &

done
