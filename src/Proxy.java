import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;

public class Proxy {
    int port;
    ConcurrentHashMap<ServerInfo, ConcurrentHashMap<String, Integer>> proxiesNames; //list of other proxies with their info and names of all the keys they have and the keys their friends have
    ConcurrentHashMap<String, ServerInfo> serverInfos;
    volatile ConcurrentHashMap<String, ServerInfo> routingTable = new ConcurrentHashMap<>();
    Server server;
    AtomicBoolean quitting = new AtomicBoolean(false);
    public static void main(String[] args) {
        if (args.length < 5) {
            System.out.println("Usage: java Proxy -port <port> -server <address> <port>");
            return;
        }
        HashSet<ServerInfo> servers = new HashSet<>();
        int port = 8080;
        try {
            for (int i = 0; i < args.length; i++) {
                switch (args[i]) {
                    case "-port":
                        port = Integer.parseInt(args[++i]);
                        break;
                    case "-server":

                        String server =InetAddress.getByName(args[++i]).getHostAddress();
                        int serverPort = Integer.parseInt(args[++i]);
                        servers.add(new ServerInfo(server,serverPort,"PLACEHOLDER"));
                        break;
                }
            }
        } catch (Exception e) {
            System.out.println("Usage: java Proxy -port <port> -server <address> <port>");
            System.exit(2);
        }

        System.out.println("servers passe from arguments: " + servers.toString());
        Proxy p = new Proxy(port, servers);


    }

    Proxy(int port, HashSet<ServerInfo> servers) {
        this.port = port;
        this.serverInfos = new ConcurrentHashMap<>();
        this.proxiesNames = new ConcurrentHashMap<>();
        server = new Server(port, this);
        Thread t = new Thread(server);
        t.start();

        for (ServerInfo si : servers) {
            String ip =si.getIp();
            int sport = si.getPort();
            String lang = serverRecognition(ip, sport);
            ServerInfo serverInfo = new ServerInfo(ip, sport, lang);
            String response = request("ID", serverInfo);
            if (response.trim().equals("NA")) {
                String name = "PLACEHOLDER";
                response = request("GET NAMES", serverInfo); //response = OK 1 NAME
                String[] words = response.split("\\s+");
                if (words[0].equals("OK") && words.length >2) {
                    for (int k = 2; k < words.length; k++) serverInfos.put(words[k], new ServerInfo(ip, sport, lang));
                }
                else{
                    System.out.println("COULDNT GET NAME FROM SERVER AT IP: "+ip+" PORT: "+sport);
                }
            } else if (response.trim().equals("PROXY")) {
                ServerInfo proxyinfo = new ServerInfo(ip, sport, "TCP");
                proxiesNames.put(proxyinfo, new ConcurrentHashMap<>());
                response = request("GET DISTANCES NAMES", serverInfo); // OK n dist:name dist:name dist:name ... dist:name
                String[] words = response.split("\\s+");
                int n = 0;
                if (words[0].equals("OK")) {
                    try {
                        n = Integer.parseInt(words[1]);
                    } catch (NumberFormatException e) {
                        System.out.println("Malfunctioning Proxy Server at ip: " + ip + " port: " + sport);
                    }
                    for (int j = 0; j < n; j++) {
                        System.out.println(Arrays.toString(words));
                        System.out.println(words[j+2]);
                        proxiesNames.get(proxyinfo).put(words[j + 2].split(":")[1], Integer.parseInt(words[j+2].split(":")[0]) + 1);
                    }

                }
            }


        }

        constructRoutingTable();
        for (ServerInfo serverInfo : proxiesNames.keySet()) {
            request("NEW "+ port, serverInfo);
        }
        {
            Random rand = new Random();
            Map<StringBuilder,Integer> m=ClientHandler.getProxiesNames(this);
            StringBuilder sb=m.keySet().iterator().next();
            int count =m.get(sb);
            for (ServerInfo serverInfo : proxiesNames.keySet()) {
                request("UPDATE " + rand.nextInt()+" 0 " + port + " NAMES " +
                        count+" "+ sb, serverInfo);
            }
        }
    }

        private String serverRecognition (String ip,int port){
            String language;
            System.out.println("Checking language of server at ip: "+ ip+"and port: "+ port);
            try(
                    Socket socket = new Socket();

                    ) {
                socket.connect(new InetSocketAddress(ip,port),1000);
                socket.setSoTimeout(1000);
                PrintWriter out = new PrintWriter(socket.getOutputStream());
                BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                out.println("ID");
                out.flush();
                String response = in.readLine();
                if ("NA".equals(response)||"PROXY".equals(response))  language = "TCP";
                else language = "UDP";
                System.out.println("Server at ip: "+ ip+" and port: "+ port+"is a tcp server");
            } catch (IOException e) {
                language = "UDP";
                System.out.println("Server at ip: "+ ip+" and port: "+ port+"is a udp server");
            }
            return language;

        }

        public String request (String request, ServerInfo info){
            System.out.println("trying to send a "+ request+" request to "+ info);

            if (info.getLanguage().equals("TCP")) {
                try (
                    Socket socket = new Socket();

                ){
                    socket.connect(new InetSocketAddress(info.getIp(),info.getPort()),1000);
                    socket.setSoTimeout(1000);
                    BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                    BufferedWriter out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream()));
                    out.write(request);
                    out.newLine();
                    out.flush();
                    if (Pattern.matches("^QUIT.*",request)) return "";
                    String response = in.readLine();
                    System.out.println("Got response from "+ info + ": "+response);
                    socket.close();
                    return response == null ? "NA":response;
                } catch (IOException e) {
                    if (!Pattern.matches("^QUIT.*",request))
                        e.printStackTrace();
                }
            } else if (info.getLanguage().equals("UDP")) {
                try (
                        DatagramSocket socket = new DatagramSocket();
                        ){

                    byte[] sendData = (request+" ").getBytes();
                    System.out.println("Sending: "+request+" to "+info);
                    DatagramPacket sendpacket = new DatagramPacket(sendData, sendData.length, InetAddress.getByName(info.getIp()), info.getPort());
                    socket.setSoTimeout(1000);
                    socket.send(sendpacket);
                    if (Pattern.matches("^QUIT.*",request)) return "";
                    byte[] receiveBuffer = new byte[1024];
                    DatagramPacket receivepacket = new DatagramPacket(receiveBuffer, receiveBuffer.length);
                    socket.receive(receivepacket);
                    String response = new String(receivepacket.getData(), 0, receivepacket.getLength()).trim();
                    System.out.println("received: "+ response +" from " + info);
                    socket.close();
                    return response;
                } catch (Exception e) {
                    System.out.println(e.getMessage());
                }
                ;

            }


            return "NA";
        }
        public synchronized void  constructRoutingTable () {
            System.out.println("constructing Routing Table");
            ConcurrentHashMap<String,ServerInfo> newRoutingTable = new ConcurrentHashMap<>();
            newRoutingTable.putAll(serverInfos);
            HashMap<String, HashMap<ServerInfo, Integer>> nameToServers = new HashMap<>();
            for (ServerInfo server : proxiesNames.keySet()) {
                for (String name : proxiesNames.get(server).keySet()) {
                    nameToServers.putIfAbsent(name, new HashMap<>());
                    nameToServers.get(name).put(server, proxiesNames.get(server).get(name));
                }
            }
            for (String name : nameToServers.keySet()) {
                if (serverInfos.containsKey(name)) {
                    continue;
                }
                ServerInfo min = nameToServers.get(name).keySet().iterator().next();
                for (ServerInfo server : nameToServers.get(name).keySet()) {
                    if (nameToServers.get(name).get(server) < nameToServers.get(name).get(min)) {
                        min = server;
                    }
                }
                newRoutingTable.put(name, min);
            }
            routingTable = newRoutingTable;
            System.out.println("Routing Table:");
            System.out.println(routingTable.toString());
        }


        public void quit () {
            System.out.println("quit requested...");
            server.quit();
            System.out.println("Shutdown completed");
            System.exit(0);
        }


}