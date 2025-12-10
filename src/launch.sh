#!/bin/bash
num="$1"
str="davnsvurbaoerubvodcjvnaerfwehobaudlvjrguwbefafdsafewafvdsdsafndsajfbljasdbfljhdsabflhjsdbfuivcbvueruhjnwakdlxcvjuirehooywfbdhjadljfdnsklfdaskfnjksda"
for (( i=0; i<$num; i++ )); do
TP=$(( $i + 30000 ))
UP=$(( $i + 40000 ))
char="${str:$i:2}"
uchar="${str:$i:3}"
java Servers/RootTCPServer -port "$TP" -key "$char" -value $(( $i + 1000 )) & 
java Servers/RootUDPServer -port "$UP" -key "$uchar" -value $(( $i + 100 )) &

done
