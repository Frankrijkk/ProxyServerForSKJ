Port for client proxy 
Protocol for Proxy to Proxy communication - extension of the existing protocol:
GET NAMES, SET, GET VALUE,QUIT work as described
GET DISTANCES NAMES- returns all of the names that the other proxy stores address of along with the distance in proxy hops to it. Response Format:
OK <number> <distance:name>+ where number is the number of distance:name sent, and <distance:name> is a distance and name pair separated by a colon.
NEW - is sent when new proxy server is created. it adds the proxy to the proxiesNames Hashmap of the "first in line proxies". The proxies respond with OK when they succesfully added the address
UPDATE <number> <counter> - asks the proxies to Recalculate Their routing tables. it propagates the message further after updating keeping the same randomly generated number to identify the update sequence and counter to prevent circular updates. if the proxy receives an update flag with a sequence number that it already received it will only recalculate the routing table and propagate the requent if the counter is smaller than the last counter it received for this sequence
ID - a simple command to identify whether the server is a proxy server. It takes adventage of the fact that non proxy servers respond NA to unknown commands. if server is a proxy then it responds with PROXY