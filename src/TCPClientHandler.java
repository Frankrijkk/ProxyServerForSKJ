import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.HashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.regex.Pattern;

public class TCPClientHandler implements Runnable {
    private Socket client;
    Proxy owner;
    ExecutorService pool;
    static ConcurrentHashMap<Integer, Integer> updateSequences = new ConcurrentHashMap<>();

    TCPClientHandler(Socket client, ExecutorService workerPool, Proxy owner) {
        this.client = client;
        this.pool = workerPool;
        this.owner = owner;
    }

    @Override
    public void run() {
        try (
                BufferedReader in = new BufferedReader(new InputStreamReader(client.getInputStream()));
                PrintWriter out = new PrintWriter(client.getOutputStream())
        ) {
            String request = in.readLine();
            Future<String> future = pool.submit(() -> processRequest(request));

            String response = future.get();
            out.println(response);
        } catch (Exception e) {
            e.printStackTrace();
        }


    }

    private String processRequest(String request) {
        if (Pattern.matches("^GET NAMES", request)) {
            StringBuilder sb = new StringBuilder("OK");
            int l = owner.routingTable.size();
            sb.append(" " + l);
            for (String name : owner.routingTable.keySet()) {
                sb.append(" " + name);
            }
            return sb.toString();
        } else if (Pattern.matches("^GET VALUE ", request)) {
            String[] words = request.split(" ");
            ServerInfo destination = owner.routingTable.get(words[2]);
            String response = owner.request(request, destination);
            return response;
        } else if (Pattern.matches("^SET ", request)) {
            ServerInfo destination = owner.routingTable.get(request.split(" ")[1]);
            String response = owner.request(request, destination);
            return response;
        } else if (Pattern.matches("^QUIT", request)) {
            for (ServerInfo destination : owner.proxiesNames.keySet()) {
                owner.request(request, destination);
            }
            owner.quit();
            return "";
        } else if (Pattern.matches("^GET DISTANCES NAMES", request)) {
            StringBuilder sb = new StringBuilder("OK ");
            for (String name : owner.routingTable.keySet()) {
                ServerInfo server = owner.routingTable.get(name);
                int d = owner.proxiesNames.get(name).get(server);
                sb.append(d + ":" + name + " ");
            }
            return sb.toString();
        } else if (Pattern.matches("^ID", request)) {
            return "PROXY";
        } else if (Pattern.matches("^NEW", request)) {
            String ip = client.getInetAddress().getHostAddress();
            int port = client.getPort();
            owner.proxiesNames.put(new ServerInfo(ip, port, "TCP"), new HashMap<>());
            return "OK";
        } else if (Pattern.matches("^UPDATE", request)) {
            String ip = client.getInetAddress().getHostAddress();
            int port = client.getPort();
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
