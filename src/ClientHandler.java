import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Socket;
import java.util.HashMap;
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
    boolean tcp=false;
    boolean udp=false;
    static ConcurrentHashMap<Integer, Integer> updateSequences = new ConcurrentHashMap<>();

    ClientHandler(Socket client, ExecutorService workerPool, Proxy owner) {
        this.tcpClient = client;
        this.pool = workerPool;
        this.owner = owner;
        tcp=true;
    }
    ClientHandler(DatagramSocket client, ExecutorService workerPool, Proxy owner, DatagramPacket request) {
        udpClient = client;
        this.pool = workerPool;
        this.owner = owner;
        this.udprequest = request;
        udp=true;
    }

    @Override
    public void run() {
        if(tcp) {
            try (
                    BufferedReader in = new BufferedReader(new InputStreamReader(tcpClient.getInputStream()));
                    PrintWriter out = new PrintWriter(tcpClient.getOutputStream())
            ) {
                String request = in.readLine();
                System.out.println("Handling request: "+ request);
                Future<String> future = pool.submit(() -> processRequest(request));;
                String response = future.get();
                System.out.println("Handled request: "+ request+". Response : "+ response);
                out.println(response);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }else if(udp) {
            try {
                String request=new String(udprequest.getData(),0,udprequest.getLength());
                System.out.println("Handling requenst "+ request);
                Future<String> future = pool.submit(() -> processRequest(request));
                String response= future.get();
                System.out.println("Handled request: "+ request+". Response: "+ response);
                byte[] replyBytes = (response+" ").getBytes();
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
        if (Pattern.matches("^GET NAMES.*", request)) {
            System.out.println("processing a GET NAMES request");
            StringBuilder sb = new StringBuilder("OK");
            int l = owner.routingTable.size();
            sb.append(" " + l);
            for (String name : owner.routingTable.keySet()) {
                sb.append(" " + name);
            }
            return sb.toString();
        } else if (Pattern.matches("^GET VALUE .*", request)) {
            System.out.println("processing a GET VALUE request");
            String[] words = request.split(" ");
            ServerInfo destination = owner.routingTable.get(words[2]);
            String response = owner.request(request, destination);
            return response;
        } else if (Pattern.matches("^SET .*", request)) {
            System.out.println("processing a SET request");
            ServerInfo destination = owner.routingTable.get(request.split(" ")[1]);
            String response = owner.request(request, destination);
            return response;
        } else if (Pattern.matches("^QUIT.*", request)) {
            System.out.println("processing a QUIT request");
            for (ServerInfo destination : owner.proxiesNames.keySet()) {
                owner.request(request, destination);
            }
            owner.quit();
            return "";
        } else if (Pattern.matches("^GET DISTANCES NAMES.*", request)) {
            System.out.println("processing a GET DISTANCES NAMES request");
            StringBuilder sb = new StringBuilder("OK ");
            for (String name : owner.routingTable.keySet()) {
                ServerInfo server = owner.routingTable.get(name);
                int d = owner.proxiesNames.get(name).get(server);
                sb.append(d + ":" + name + " ");
            }
            return sb.toString();
        } else if (Pattern.matches("^ID.*", request)) {
            System.out.println("processing an ID request");
            return "PROXY";
        } else if (Pattern.matches("^NEW.*", request)) {
            System.out.println("processing a NEW request");
            String ip = tcpClient.getInetAddress().getHostAddress();
            int port = tcpClient.getPort();
            owner.proxiesNames.put(new ServerInfo(ip, port, "TCP"), new HashMap<>());
            return "OK";
        } else if (Pattern.matches("^UPDATE .*", request)) {
            System.out.println("processing an UPDATE request");
            String ip = tcpClient.getInetAddress().getHostAddress();
            int port = tcpClient.getPort();
            String[] words1 = request.split(" ");
            int sequenceNumber = Integer.parseInt(words1[1]);
            int counter = Integer.parseInt(words1[2]);
            if (!updateSequences.containsKey(sequenceNumber) || updateSequences.get(sequenceNumber) > counter) {
                updateSequences.put(sequenceNumber, counter);
                ServerInfo updater = new ServerInfo(ip, port, "TCP");
                String response = owner.request("GET DISTANCES NAMES", updater);
                String[] words = response.split("\\s+");
                int n = 0;
                if (words[0].equals("OK")) {
                    try {
                        n = Integer.parseInt(words[1]);
                    } catch (NumberFormatException e) {
                        System.out.println("Malfunctioning Proxy Server at ip: " + ip + " port: " + port);
                    }
                    for (int j = 0; j < n; j++) {
                        owner.proxiesNames.get(updater).put(words[j + 2].split(":")[1], Integer.parseInt(words[j].split(":")[0]) + 1);
                    }
                    owner.constructRoutingTable();
                    ++counter;
                    String propagation = "UPDATE " + sequenceNumber + " " + counter;
                    for (ServerInfo destination : owner.proxiesNames.keySet()) {
                        if (!destination.equals(updater)) {
                            owner.request(propagation, destination);
                        }
                    }
                }else System.out.print("Server ERROR WHILE UPDATING");


            }
            return "OK";
        }
        return "NA";
    }
}
