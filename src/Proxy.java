import java.io.*;
import java.net.*;
import java.util.*;

public class Proxy {
    int port;
    HashMap<ServerInfo, HashMap<String, Integer>> proxiesNames; //list of other proxies with their info and names of all the keys they have and the keys their friends have
    HashMap<String, ServerInfo> serverInfos;
    HashMap<String,ServerInfo> routingTable;

    public static void main(String[] args) {
        if (args.length < 5) {
            System.out.println("Usage: java Proxy -port <port> -server <address> <port>");
        }
        HashMap<String, Integer> servers = new HashMap<>();
        int port = 8080;
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("-port")) {
                try {
                    port = Integer.parseInt(args[i + 1]);
                } catch (NumberFormatException e) {
                    System.out.println("Usage: java Proxy -port <port> -server <address> <port>");
                    System.exit(2);
                }
            }
            if (args[i].equals("-server")) {
                String server;
                int serverPort;
                try {
                    server = args[i + 1];
                    serverPort = Integer.parseInt(args[i + 2]);
                    servers.put(server, serverPort);
                } catch (NumberFormatException | IndexOutOfBoundsException e) {
                    System.out.println("Usage: java Proxy -port <port> -server <address> <port>");
                    System.exit(2);
                }
            }
        }
        Proxy p = new Proxy(port, servers);


    }

    Proxy(int port, HashMap<String, Integer> servers) {
        this.port = port;
        this.serverInfos = new HashMap<>();
        this.proxiesNames = new HashMap<>();
        Server server = new Server(port,this);
        Thread t = new Thread(server);
        t.start();
        for (String ip : servers.keySet()) {
            int sport = servers.get(ip);
            String lang = serverRecognition(ip, sport);
            ServerInfo serverInfo = new ServerInfo(ip, sport, lang);
            String response = request("ID", serverInfo);
            if (response.trim().equals("NA")) {
                String name = "PLACEHOLDER";
                response = request("GET NAMES", serverInfo); //response = OK 1 NAME
                String[] words = response.split("\\s+");
                if (words[0].equals("OK")) name = words[2];
                serverInfos.put(name, new ServerInfo(ip, sport, lang));
            } else if (response.trim().equals("PROXY")) {
                ServerInfo proxyinfo = new ServerInfo(ip, sport, "TCP");
                proxiesNames.put(proxyinfo, new HashMap<>());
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
                        proxiesNames.get(proxyinfo).put(words[j+2].split(":")[1], Integer.parseInt(words[j].split(":")[0]) + 1);
                    }

                }
            }


        }

        constructRoutingTable();
        for (ServerInfo serverInfo : proxiesNames.keySet()) {
            request("NEW", serverInfo);
        }
        {
            Random rand = new Random();
        for (ServerInfo serverInfo : proxiesNames.keySet()) {
            request("UPDATE -R " + rand.nextInt(), serverInfo);
        }
    }
    }




private String serverRecognition(String ip, int port) {
    String language;
    try {
        Socket socket = new Socket();
        socket.connect(new InetSocketAddress(ip, port), 200);
        socket.setSoTimeout(300);
        socket.close();
        language = "TCP";

    } catch (IOException e) {
        language = "UDP";
    }
    return language;

}

public String request(String request, ServerInfo info) {
    if (info.getLanguage().equals("TCP")) {
        try {
            Socket socket = new Socket(info.getIp(), info.getPort());
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            BufferedWriter out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream()));
            out.write(request);
            out.newLine();
            out.flush();
            String response = in.readLine();
            socket.close();
            return response;
        } catch (IOException e) {
            e.printStackTrace();
        }
    } else if (info.getLanguage().equals("UDP")) {
        try{
        DatagramSocket socket = new DatagramSocket();
        byte[] sendData = request.getBytes();
        DatagramPacket sendpacket = new DatagramPacket(sendData, sendData.length, InetAddress.getByName(info.getIp()), info.getPort());
        socket.send(sendpacket);
        byte[] receiveBuffer = new byte[1024];
        DatagramPacket receivepacket = new DatagramPacket(receiveBuffer, receiveBuffer.length);
        socket.receive(receivepacket);
        String response = new String(receivepacket.getData(), 0, receivepacket.getLength());
        socket.close();
        return response;
    }catch (Exception e){
            System.out.println(e.getMessage());
        };

        }


    return "";
    }
    public void constructRoutingTable() {
        routingTable = new HashMap<>();
        routingTable.putAll(serverInfos);
        HashMap<String,HashMap<ServerInfo,Integer>> nameToServers = new HashMap<>();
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
            for(ServerInfo server : nameToServers.get(name).keySet()) {
                if (nameToServers.get(name).get(server)<nameToServers.get(name).get(min)) {
                    min = server;
                }
            }
            routingTable.put(name, min);
        }
    }

    public void quit(){
        System.out.println("quit requested...");
        System.exit(0);
    }

}
