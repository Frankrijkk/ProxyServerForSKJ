import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.ConnectException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Socket;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.regex.Pattern;

public class ClientHandler implements Runnable {
    DatagramPacket udprequest;
    private Socket tcpClient;
    private DatagramSocket udpClient;
    Proxy owner;
    ExecutorService pool;
    boolean tcp = false;
    boolean udp = false;
    static ConcurrentHashMap<Integer, Integer> updateSequences = new ConcurrentHashMap<>();

    ClientHandler(Socket client, ExecutorService workerPool, Proxy owner) {
        this.tcpClient = client;
        this.pool = workerPool;
        this.owner = owner;
        tcp = true;
    }

    ClientHandler(DatagramSocket client, ExecutorService workerPool, Proxy owner, DatagramPacket request) {
        udpClient = client;
        this.pool = workerPool;
        this.owner = owner;
        this.udprequest = request;
        udp = true;
    }
    private String senderIp(){
        return tcp ? tcpClient.getInetAddress().getHostAddress() : udprequest.getAddress().getHostAddress();
    }

    @Override
    public void run() {
        if (tcp) {
            try (
                    BufferedReader in = new BufferedReader(new InputStreamReader(tcpClient.getInputStream()));
                    PrintWriter out = new PrintWriter(tcpClient.getOutputStream())
            ) {
                String request = in.readLine();
                System.out.println("Handling request: " + request);
                Future<String> future = pool.submit(() -> {
                    try { return processRequest(request); }
                    catch (RuntimeException e) { e.printStackTrace(); return "NA"; }
                });
                String response = future.get();
                System.out.println("Handled request: " + request + ". Response : " + response);
                out.println(response);
            } catch (Exception e) {
                e.printStackTrace();
            }
        } else if (udp) {
            try {
                String request = new String(udprequest.getData(), 0, udprequest.getLength());
                System.out.println("Handling requenst " + request);
                Future<String> future = pool.submit(() -> {
                    try { return processRequest(request); }
                    catch (RuntimeException e) { e.printStackTrace(); return "NA"; }
                });
                String response = future.get();
                System.out.println("Handled request: " + request + ". Response: " + response);
                byte[] replyBytes = (response + " ").getBytes();
                DatagramPacket udpResponse = new DatagramPacket(
                        replyBytes,
                        replyBytes.length,
                        udprequest.getAddress(),
                        udprequest.getPort()
                );
                udpClient.send(udpResponse);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }


    }

    private String processRequest(String request) {
        if (request == null) return "NA";
        request = request.trim();
        if (Pattern.matches("^GET NAMES.*", request)) {
            System.out.println("processing a GET NAMES request");
            StringBuilder sb = new StringBuilder("OK");
            Map<String, ServerInfo> rt = owner.routingTable;
            int l = rt.size();
            sb.append(" " + l);
            for (String name : rt.keySet()) {
                sb.append(" " + name);
            }
            return sb.toString();
        } else if (Pattern.matches("^GET VALUE .*", request)) {
            System.out.println("processing a GET VALUE request");
            String[] words = request.split(" ");
            ServerInfo destination = owner.routingTable.get(words[2]);
            if(destination == null)return "NA";
            String response = owner.request(request, destination);
            return response;
        } else if (Pattern.matches("^SET .*", request)) {
            System.out.println("processing a SET request");
            String[] parts = request.split(" ");
            if (parts.length != 3 || !parts[2].matches("-?\\d+")) return "NA";
            ServerInfo destination = owner.routingTable.get(request.split(" ")[1]);
            if(destination == null) return "NA";
            String response = owner.request(request, destination);
            return response;
        } else if (Pattern.matches("^QUIT.*", request)) {
            System.out.println("processing a QUIT request");
            if (!owner.quitting.compareAndSet(false, true)) return "";
            owner.server.stopListening();
            for (ServerInfo destination : new HashSet<>(owner.proxiesNames.keySet())) {
                owner.request(request, destination);
            }
            for (ServerInfo destination : new HashSet<>(owner.serverInfos.values()))
                owner.request(request, destination);
            owner.quit();
            return "";
        } else if (Pattern.matches("^GET DISTANCES NAMES.*", request)) {
            System.out.println("processing a GET DISTANCES NAMES request");
            StringBuilder sb;
            int counter = 0;
            {
                Map<StringBuilder,Integer> m = ClientHandler.getProxiesNames(owner);
                sb=m.keySet().iterator().next();
                counter=m.get(sb);
            }
            String response = "OK " + counter + " " + sb;
            return response;
        } else if (Pattern.matches("^ID.*", request)) {
            System.out.println("processing an ID request");
            return "PROXY";
        } else if (Pattern.matches("^NEW.*", request)) {
            System.out.println("processing a NEW request");
            String ip = senderIp();
            int port = Integer.parseInt(request.split(" ")[1]);
            owner.proxiesNames.putIfAbsent(new ServerInfo(ip, port, "TCP"), new ConcurrentHashMap<>());
            return "OK";
        } else if (Pattern.matches("^UPDATE .*", request)) {

            System.out.println("processing an UPDATE request");
            String ip = senderIp();
            String[] words1 = request.split(" ");
            if (words1.length<6)return "NA";
            int sequenceNumber = Integer.parseInt(words1[1]);
            int counter = Integer.parseInt(words1[2]);
            int port = Integer.parseInt(words1[3]);
            System.out.println("UPDATE request with sequence number = " + sequenceNumber + " and counter = " + counter+"from server at "+ip+":"+port);
            final int c = counter;
            boolean[] fresh = {false};
            updateSequences.compute(sequenceNumber,(k,old)->{
                if (old==null || old>c){ fresh[0]=true;return c;}
                return old;
            });
            if (fresh[0]) {
                System.out.println("request will be proccessed");
                ServerInfo updater = new ServerInfo(ip, port, "TCP");
                StringBuilder sb = new StringBuilder();
                for (int i=4;i<words1.length;i++){
                    sb.append(words1[i]).append(" ");
                }
                String response = sb.toString();
                System.out.println(sb);
                String[] words = response.split("\\s+");
                int n = 0;
                if (words[0].equals("NAMES")) {
                    try {
                        n = Integer.parseInt(words[1]);
                    } catch (NumberFormatException e) {
                        System.out.println("Malfunctioning Proxy Server at ip: " + ip + " port: " + port);
                    }
                    for (int j = 0; j < n; j++) {
                        owner.proxiesNames.get(updater).put(words[j + 2].split(":")[1], Integer.parseInt(words[j+2].split(":")[0]) + 1);
                    }
                    owner.constructRoutingTable();
                    ++counter;
                    Map<StringBuilder,Integer> m=ClientHandler.getProxiesNames(owner);
                    StringBuilder sb2=m.keySet().iterator().next();
                    int count =m.get(sb2);

                    String propagation = "UPDATE " + sequenceNumber + " " + counter+" " +owner.port+" NAMES "+count +" "+sb2;
                    for (ServerInfo destination : owner.proxiesNames.keySet()) {
                        if (!destination.equals(updater)) {
                            owner.request(propagation, destination);
                        }
                    }
                } else {
                    System.out.print("Server ERROR WHILE UPDATING");
                    return "NA";
                }


            }
            return "OK";
        }
        return "NA";
    }

    public static Map<StringBuilder, Integer> getProxiesNames(Proxy p){
        Map<StringBuilder,Integer> m = new HashMap<>();
        int counter=0;
        Map<String,ServerInfo> rt = p.routingTable;
        StringBuilder sb = new StringBuilder("");
        for (String name : rt.keySet()) {
            int d = 0;
            counter++;
            if (p.serverInfos.containsKey(name))
                d = 1;
            else {
                ServerInfo server = rt.get(name);
                d = p.proxiesNames.get(server).get(name);
            }
            sb.append(d + ":" + name + " ");
        }
        m.put(sb,counter);
        return m;
    }

}